package com.example.academix

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class TicketDetailFragment : Fragment() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private lateinit var scrollTicket: ScrollView
    private lateinit var tvStatus: TextView
    private lateinit var tvTime: TextView
    private lateinit var tvTopic: TextView
    private lateinit var tvDescription: TextView
    private lateinit var tvWith: TextView

    private lateinit var actionButtons: LinearLayout
    private lateinit var btnReject: MaterialButton
    private lateinit var btnAccept: MaterialButton
    private lateinit var btnResolve: MaterialButton

    private lateinit var tvConversation: TextView
    private lateinit var messagesContainer: LinearLayout
    private lateinit var inputRow: LinearLayout
    private lateinit var etMessage: TextInputEditText
    private lateinit var btnSend: MaterialButton

    private var ticketId: String = ""
    private var ticket: HelpRequest? = null
    private var currentRole: String = "Student"
    private var currentUid: String = ""
    private var currentName: String = ""

    private var ticketListener: ListenerRegistration? = null
    private var messagesListener: ListenerRegistration? = null

    companion object {
        private const val ARG_ID = "ticket_id"

        fun newInstance(ticket: HelpRequest): TicketDetailFragment =
            TicketDetailFragment().apply {
                arguments = Bundle().apply { putString(ARG_ID, ticket.id) }
            }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_ticket_detail, container, false)

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        ticketId = arguments?.getString(ARG_ID) ?: ""

        scrollTicket = view.findViewById(R.id.scrollTicket)
        tvStatus = view.findViewById(R.id.tvStatus)
        tvTime = view.findViewById(R.id.tvTime)
        tvTopic = view.findViewById(R.id.tvTopic)
        tvDescription = view.findViewById(R.id.tvDescription)
        tvWith = view.findViewById(R.id.tvWith)

        actionButtons = view.findViewById(R.id.actionButtons)
        btnReject = view.findViewById(R.id.btnReject)
        btnAccept = view.findViewById(R.id.btnAccept)
        btnResolve = view.findViewById(R.id.btnResolve)

        tvConversation = view.findViewById(R.id.tvConversation)
        messagesContainer = view.findViewById(R.id.messagesContainer)
        inputRow = view.findViewById(R.id.inputRow)
        etMessage = view.findViewById(R.id.etMessage)
        btnSend = view.findViewById(R.id.btnSend)

        view.findViewById<TextView>(R.id.tvBack).setOnClickListener {
            (activity as? MainActivity)?.selectTab(R.id.nav_home)
        }

        btnAccept.setOnClickListener { updateStatus(HelpStatus.ACCEPTED) }
        btnReject.setOnClickListener { updateStatus(HelpStatus.REJECTED) }
        btnResolve.setOnClickListener { updateStatus(HelpStatus.RESOLVED) }
        btnSend.setOnClickListener { sendMessage() }

        loadCurrentUser()
        loadTicket()

        return view
    }

    private fun loadCurrentUser() {
        val uid = auth.currentUser?.uid ?: return
        currentUid = uid

        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                currentRole = doc.getString("role") ?: "Student"
                currentName = doc.getString("fullName") ?: "Student"
                updateActionVisibility()
            }
    }

    private fun loadTicket() {
        ticketListener = db.collection("help_requests").document(ticketId)
            .addSnapshotListener { doc, error ->
                if (error != null || doc == null || !doc.exists()) return@addSnapshotListener

                val data = doc.data ?: return@addSnapshotListener
                ticket = HelpRequest.fromDocument(doc.id, data)

                renderTicket()
                updateActionVisibility()
            }
    }

    private fun renderTicket() {
        val t = ticket ?: return

        tvStatus.text = HelpStatus.label(t.status)
        tvStatus.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(requireContext(), HelpStatus.softColorOf(t.status))
        )
        tvStatus.setTextColor(
            ContextCompat.getColor(requireContext(), HelpStatus.colorOf(t.status))
        )
        tvTime.text = formatDueDate(t.createdAtMillis)
        tvTopic.text = t.topic
        tvDescription.text = t.description

        val isTeacher = currentRole == "Teacher"
        tvWith.text = if (isTeacher) "From: ${t.studentName}" else "To: ${t.teacherName}"
    }

    private fun updateActionVisibility() {
        val t = ticket ?: return
        val isTeacher = currentRole == "Teacher"
        val isInvolved = t.teacherUid == currentUid || t.studentUid == currentUid

        when (t.status) {
            HelpStatus.PENDING -> {
                val canDecide = isTeacher && t.teacherUid == currentUid
                actionButtons.visibility = if (canDecide) View.VISIBLE else View.GONE
                btnResolve.visibility = View.GONE
                tvConversation.visibility = View.GONE
                messagesContainer.visibility = View.GONE
                inputRow.visibility = View.GONE
                removeMessagesListener()
            }
            HelpStatus.ACCEPTED -> {
                actionButtons.visibility = View.GONE
                btnResolve.visibility = if (isInvolved) View.VISIBLE else View.GONE
                tvConversation.visibility = View.VISIBLE
                messagesContainer.visibility = View.VISIBLE
                inputRow.visibility = if (isInvolved) View.VISIBLE else View.GONE
                setupMessagesListener()
            }
            HelpStatus.RESOLVED -> {
                actionButtons.visibility = View.GONE
                btnResolve.visibility = View.GONE
                tvConversation.visibility = View.VISIBLE
                messagesContainer.visibility = View.VISIBLE
                inputRow.visibility = View.GONE
                setupMessagesListener()
            }
            else -> { // REJECTED
                actionButtons.visibility = View.GONE
                btnResolve.visibility = View.GONE
                tvConversation.visibility = View.GONE
                messagesContainer.visibility = View.GONE
                inputRow.visibility = View.GONE
                removeMessagesListener()
            }
        }
    }

    private fun updateStatus(status: String) {
        db.collection("help_requests").document(ticketId)
            .update("status", status)
            .addOnSuccessListener {
                Toast.makeText(
                    requireContext(),
                    "Status updated to ${HelpStatus.label(status)}",
                    Toast.LENGTH_SHORT
                ).show()
                notifyStudentOnStatus(status)
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    requireContext(),
                    "Failed: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun setupMessagesListener() {
        if (messagesListener != null) return

        messagesListener = db.collection("help_requests").document(ticketId)
            .collection("messages")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val messages = snapshot.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    HelpMessage.fromDocument(doc.id, data)
                }.sortedBy { it.sentAtMillis }

                renderMessages(messages)
            }
    }

    private fun removeMessagesListener() {
        messagesListener?.remove()
        messagesListener = null
    }

    private fun renderMessages(messages: List<HelpMessage>) {
        messagesContainer.removeAllViews()

        for (message in messages) {
            val item = layoutInflater.inflate(R.layout.item_chat_message, messagesContainer, false)

            val tvSenderName = item.findViewById<TextView>(R.id.tvSenderName)
            val tvMessageText = item.findViewById<TextView>(R.id.tvMessageText)

            tvSenderName.text = message.senderName
            tvMessageText.text = message.text

            val isSelf = message.senderUid == currentUid
            val lp = tvMessageText.layoutParams as LinearLayout.LayoutParams

            if (isSelf) {
                tvSenderName.gravity = Gravity.END
                lp.gravity = Gravity.END
                tvMessageText.backgroundTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.brand_purple)
                )
                tvMessageText.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            } else {
                tvSenderName.gravity = Gravity.START
                lp.gravity = Gravity.START
                tvMessageText.backgroundTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.white)
                )
                tvMessageText.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.text_primary)
                )
            }

            messagesContainer.addView(item)
        }

        scrollTicket.post { scrollTicket.fullScroll(View.FOCUS_DOWN) }
    }

    private fun sendMessage() {
        val text = etMessage.text.toString().trim()
        if (text.isEmpty()) return

        val message = hashMapOf<String, Any>(
            "senderUid" to currentUid,
            "senderName" to currentName.ifBlank { "User" },
            "text" to text,
            "sentAtMillis" to System.currentTimeMillis()
        )

        db.collection("help_requests").document(ticketId)
            .collection("messages")
            .add(message)
            .addOnSuccessListener {
                etMessage.text?.clear()
                notifyHelpMessage(text)
            }
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), "Failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun notifyStudentOnStatus(status: String) {
        val t = ticket ?: return
        if (t.studentUid.isBlank() || t.studentUid == currentUid) return
        val label = HelpStatus.label(status).lowercase()
        NotificationCenter.notifyUser(
            t.studentUid,
            AppNotification.TYPE_HELP,
            "Help request $label",
            "Your request \"${t.topic}\" was $label.",
            t.id
        )
    }

    private fun notifyHelpMessage(text: String) {
        val t = ticket ?: return
        val recipient = if (currentUid == t.studentUid) t.teacherUid else t.studentUid
        NotificationCenter.notifyUser(
            recipient,
            AppNotification.TYPE_HELP,
            "New message",
            text,
            t.id
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        ticketListener?.remove()
        ticketListener = null
        removeMessagesListener()
    }
}
