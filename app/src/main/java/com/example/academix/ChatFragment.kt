package com.example.academix

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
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
    private lateinit var btnSend: ImageView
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
        view.findViewById<TextView>(R.id.tvChatSubtitle).text =
            if (isSectionChat) "Section group chat" else "Direct message"
        view.findViewById<View>(R.id.tvBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        btnSend.setOnClickListener { sendMessage() }
        etMessage.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEND) {
                sendMessage()
                true
            } else {
                false
            }
        }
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
        var previousDay: String? = null

        if (messageDocuments.isEmpty()) {
            addEmptyState()
            return
        }

        messageDocuments.forEach { document ->
            val senderId = document.getString("senderId").orEmpty()
            val sentAt = document.getTimestamp("sentAt")?.toDate()
            val dayKey = sentAt?.let { dayFormat.format(it) }

            if (dayKey != null && dayKey != previousDay) {
                previousDay = dayKey
                addDaySeparator(dayKey)
            }

            val senderName = if (senderId == currentUid) {
                "You"
            } else {
                memberNames[senderId] ?: "Section member"
            }
            val isMine = senderId == currentUid
            addMessage(
                isMine = isMine,
                showName = !isMine && isSectionChat,
                senderName = senderName,
                senderId = senderId,
                text = document.getString("text").orEmpty(),
                timestamp = sentAt
            )
        }
        messagesScroll.post { messagesScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun addEmptyState() {
        messagesContainer.addView(TextView(requireContext()).apply {
            text = if (isSectionChat) {
                "No messages yet. Be the first to say something to your section."
            } else {
                "No messages yet. Say hello to start the conversation."
            }
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(32), dp(24), dp(32))
            setTextColor(ContextCompat.getColor(requireContext(), R.color.text_muted))
        })
    }

    private fun addDaySeparator(day: String) {
        messagesContainer.addView(TextView(requireContext()).apply {
            text = day
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
            setBackgroundResource(R.drawable.bg_date_badge)
            setPadding(dp(12), dp(4), dp(12), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(16)
                bottomMargin = dp(8)
            }
        })
    }

    private fun addMessage(
        isMine: Boolean,
        showName: Boolean,
        senderName: String,
        senderId: String,
        text: String,
        timestamp: Date?
    ) {
        val context = requireContext()

        // Full-width row. A zero-height spacer with weight 1 pushes the
        // bubble to the opposite edge: my messages sit on the right,
        // everyone else's on the left.
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        if (isMine) {
            row.addView(View(context), LinearLayout.LayoutParams(0, 1).apply { weight = 1f })
        }

        // Bubble with sender name, text and timestamp stacked inside.
        val bubble = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(if (isMine) R.drawable.bg_bubble_sent else R.drawable.bg_bubble_received)
            setPadding(dp(12), dp(8), dp(12), dp(6))
        }

        if (showName) {
            bubble.addView(TextView(context).apply {
                this.text = senderName
                textSize = 11f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(AvatarPalette.colorFor(context, senderId))
            })
        }

        bubble.addView(TextView(context).apply {
            this.text = text
            textSize = 15f
            setTextColor(
                ContextCompat.getColor(
                    context,
                    if (isMine) R.color.white else R.color.text_primary
                )
            )
            maxWidth = dp(244)
        })

        bubble.addView(TextView(context).apply {
            this.text = timestamp?.let {
                timeFormat.format(it)
            } ?: "Sending…"
            textSize = 10f
            gravity = Gravity.END
            setTextColor(
                ContextCompat.getColor(
                    context,
                    if (isMine) R.color.brand_purple_light else R.color.text_muted
                )
            )
        })

        row.addView(bubble, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        if (!isMine) {
            row.addView(View(context), LinearLayout.LayoutParams(0, 1).apply { weight = 1f })
        }

        messagesContainer.addView(row, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(6)
            bottomMargin = dp(2)
        })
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
        btnSend.alpha = 0.5f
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
                btnSend.alpha = 1f
            }
            .addOnFailureListener { error ->
                if (!isAdded) return@addOnFailureListener
                btnSend.isEnabled = true
                btnSend.alpha = 1f
                Toast.makeText(
                    requireContext(),
                    "Message could not be sent: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private val dayFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    private val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())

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
