package com.example.academix

import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ChatFragment : Fragment() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var messagesContainer: LinearLayout
    private lateinit var messagesScroll: ScrollView
    private lateinit var etMessage: EditText
    private lateinit var btnSend: View
    private var listener: ListenerRegistration? = null
    private var membersListener: ListenerRegistration? = null
    private var memberNames: Map<String, String> = emptyMap()
    private var messageDocuments: List<DocumentSnapshot> = emptyList()

    private val isSectionChat: Boolean
        get() = arguments?.getBoolean(ARG_IS_SECTION_CHAT) ?: false
    private val sectionId: String
        get() = arguments?.getString(ARG_SECTION_ID).orEmpty()
    private val conversationId: String
        get() = arguments?.getString(ARG_CONVERSATION_ID).orEmpty()

    companion object {
        private const val ARG_TITLE = "title"
        private const val ARG_SECTION_ID = "section_id"
        private const val ARG_IS_SECTION_CHAT = "is_section_chat"
        private const val ARG_CONVERSATION_ID = "conversation_id"
        private const val MAX_MESSAGE_LENGTH = 2000

        fun newInstance(
            title: String,
            sectionId: String,
            isSectionChat: Boolean,
            conversationId: String
        ) = ChatFragment().apply {
            arguments = Bundle().apply {
                putString(ARG_TITLE, title)
                putString(ARG_SECTION_ID, sectionId)
                putBoolean(ARG_IS_SECTION_CHAT, isSectionChat)
                putString(ARG_CONVERSATION_ID, conversationId)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_chat, container, false)
        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()
        messagesContainer = view.findViewById(R.id.messagesContainer)
        messagesScroll = view.findViewById(R.id.messagesScroll)
        etMessage = view.findViewById(R.id.etMessage)
        btnSend = view.findViewById(R.id.btnSend)

        view.findViewById<TextView>(R.id.tvTitle).text =
            arguments?.getString(ARG_TITLE).orEmpty()
        view.findViewById<View>(R.id.tvBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        btnSend.setOnClickListener { sendMessage() }
        listenForMembers()
        listenForMessages()
        return view
    }

    private fun listenForMembers() {
        membersListener = db.collection("sections").document(sectionId)
            .collection("members")
            .addSnapshotListener { snapshot, error ->
                if (!isAdded) return@addSnapshotListener
                if (error != null) {
                    Toast.makeText(
                        requireContext(),
                        "Could not load section members: ${error.message}",
                        Toast.LENGTH_LONG
                    ).show()
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                memberNames = snapshot.documents.associate { member ->
                    member.id to (member.getString("fullName") ?: "Member")
                }
                renderMessages()
            }
    }

    private fun messageCollection() =
        if (isSectionChat) {
            db.collection("sections").document(sectionId).collection("messages")
        } else {
            db.collection("conversations").document(conversationId).collection("messages")
        }

    private fun listenForMessages() {
        listener = messageCollection()
            .orderBy("sentAt")
            .limitToLast(100)
            .addSnapshotListener { snapshot, error ->
                if (!isAdded) return@addSnapshotListener
                if (error != null) {
                    Toast.makeText(
                        requireContext(),
                        "Could not load messages: ${error.message}",
                        Toast.LENGTH_LONG
                    ).show()
                    return@addSnapshotListener
                }
                if (snapshot == null) {
                    Toast.makeText(requireContext(), "Could not load messages.", Toast.LENGTH_LONG)
                        .show()
                    return@addSnapshotListener
                }

                messageDocuments = snapshot.documents
                renderMessages()
            }
    }

    private fun renderMessages() {
        messagesContainer.removeAllViews()
        val currentUid = auth.currentUser?.uid
        messageDocuments.forEach { document ->
            val senderId = document.getString("senderId").orEmpty()
            val senderName = if (senderId == currentUid) {
                "You"
            } else {
                memberNames[senderId] ?: "Section member"
            }
            addMessage(
                senderName = senderName,
                text = document.getString("text").orEmpty(),
                timestamp = document.getTimestamp("sentAt")?.toDate()
            )
        }
        messagesScroll.post { messagesScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun addMessage(senderName: String, text: String, timestamp: Date?) {
        val row = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(9), dp(12), dp(9))
            setBackgroundResource(R.drawable.bg_card)
        }
        row.addView(TextView(requireContext()).apply {
            this.text = senderName
            textSize = 12f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(resources.getColor(R.color.brand_purple, null))
        })
        row.addView(TextView(requireContext()).apply {
            this.text = text
            textSize = 15f
            setTextColor(resources.getColor(R.color.text_primary, null))
        })
        row.addView(TextView(requireContext()).apply {
            this.text = timestamp?.let {
                SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(it)
            } ?: "Sending…"
            textSize = 11f
            setTextColor(resources.getColor(R.color.text_muted, null))
        })
        messagesContainer.addView(row, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) })
    }

    private fun sendMessage() {
        val text = etMessage.text.toString().trim()
        if (text.isEmpty()) return
        if (text.length > MAX_MESSAGE_LENGTH) {
            etMessage.error = "Messages must be $MAX_MESSAGE_LENGTH characters or fewer"
            return
        }

        val user = auth.currentUser
        val uid = user?.uid
        if (uid.isNullOrBlank()) {
            Toast.makeText(requireContext(), "Please sign in again.", Toast.LENGTH_LONG).show()
            return
        }

        btnSend.isEnabled = false
        val message = hashMapOf<String, Any>(
            "senderId" to uid,
            "text" to text,
            "sentAt" to FieldValue.serverTimestamp()
        )
        val batch = db.batch()
        val messageRef = messageCollection().document()
        batch.set(messageRef, message)
        if (!isSectionChat) {
            val conversationRef =
                db.collection("conversations").document(conversationId)
            batch.update(
                conversationRef,
                mapOf(
                    "lastMessage" to text,
                    "lastMessageAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit()
            .addOnSuccessListener {
                if (!isAdded) return@addOnSuccessListener
                etMessage.text?.clear()
                btnSend.isEnabled = true
            }
            .addOnFailureListener { error ->
                if (!isAdded) return@addOnFailureListener
                btnSend.isEnabled = true
                Toast.makeText(
                    requireContext(),
                    "Message could not be sent: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onDestroyView() {
        listener?.remove()
        membersListener?.remove()
        listener = null
        membersListener = null
        super.onDestroyView()
    }

}
