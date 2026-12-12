package com.example.academix

import android.content.res.ColorStateList
import android.app.AlertDialog
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions

class ChatFragment : Fragment() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private lateinit var tvTitle: TextView
    private lateinit var scrollChat: ScrollView
    private lateinit var messagesContainer: LinearLayout
    private lateinit var etMessage: TextInputEditText
    private lateinit var btnSend: MaterialButton
    private lateinit var btnAttachImage: MaterialButton

    private var conversationId: String = ""
    private var isSectionChat: Boolean = false
    private var peerUid: String = ""
    private var peerName: String = ""
    private var sectionId: String = ""
    private var sectionTitle: String = ""

    private var currentUid: String = ""
    private var currentName: String = ""
    private var currentIntake: String = ""
    private var currentSection: String = ""
    private var isMuted: Boolean = false
    private var pendingImage: String? = null

    private var messagesListener: ListenerRegistration? = null

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) attachImage(uri)
    }

    companion object {
        private const val ARG_CONVERSATION_ID = "conversation_id"
        private const val ARG_TITLE = "title"
        private const val ARG_IS_SECTION = "is_section"
        private const val ARG_PEER_UID = "peer_uid"
        private const val ARG_PEER_NAME = "peer_name"
        private const val ARG_SECTION_ID = "section_id"
        private const val ARG_SECTION_TITLE = "section_title"

        fun newInstance(
            conversationId: String,
            title: String,
            isSectionChat: Boolean,
            peerUid: String = "",
            peerName: String = "",
            sectionId: String = "",
            sectionTitle: String = ""
        ): ChatFragment =
            ChatFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_CONVERSATION_ID, conversationId)
                    putString(ARG_TITLE, title)
                    putBoolean(ARG_IS_SECTION, isSectionChat)
                    putString(ARG_PEER_UID, peerUid)
                    putString(ARG_PEER_NAME, peerName)
                    putString(ARG_SECTION_ID, sectionId)
                    putString(ARG_SECTION_TITLE, sectionTitle)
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

        conversationId = arguments?.getString(ARG_CONVERSATION_ID) ?: ""
        isSectionChat = arguments?.getBoolean(ARG_IS_SECTION) ?: false
        peerUid = arguments?.getString(ARG_PEER_UID) ?: ""
        peerName = arguments?.getString(ARG_PEER_NAME) ?: ""
        sectionId = arguments?.getString(ARG_SECTION_ID) ?: ""
        sectionTitle = arguments?.getString(ARG_SECTION_TITLE) ?: ""

        tvTitle = view.findViewById(R.id.tvTitle)
        scrollChat = view.findViewById(R.id.scrollChat)
        messagesContainer = view.findViewById(R.id.messagesContainer)
        etMessage = view.findViewById(R.id.etMessage)
        btnSend = view.findViewById(R.id.btnSend)
        btnAttachImage = view.findViewById(R.id.btnAttachImage)

        tvTitle.text = arguments?.getString(ARG_TITLE) ?: "Chat"

        view.findViewById<TextView>(R.id.tvBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        view.findViewById<View>(R.id.btnChatSettings).setOnClickListener { anchor ->
            showChatSettings(anchor)
        }

        btnSend.setOnClickListener { sendMessage() }
        btnAttachImage.setOnClickListener { pickImageLauncher.launch("image/*") }

        loadCurrentUser()

        return view
    }

    private fun loadCurrentUser() {
        val uid = auth.currentUser?.uid ?: return
        currentUid = uid

        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                currentName = doc.getString("fullName") ?: "Student"
                currentIntake = doc.getString("intake") ?: ""
                currentSection = doc.getString("section") ?: ""
                loadMuteSetting()
                setupMessagesListener()
            }
    }

    private fun settingsDocument() = db.collection("users").document(currentUid)
        .collection("chatSettings").document(conversationId)

    private fun loadMuteSetting() {
        if (conversationId.isBlank()) return
        settingsDocument().get().addOnSuccessListener { doc ->
            isMuted = doc.getBoolean("muted") == true
        }
    }

    private fun showChatSettings(anchor: View) {
        if (currentUid.isBlank() || conversationId.isBlank()) return
        val popup = PopupMenu(requireContext(), anchor)
        popup.menu.add(if (isMuted) "Unmute notifications" else "Mute notifications")
        popup.menu.add(if (isSectionChat) "See group members" else "View profile")
        popup.setOnMenuItemClickListener { item ->
            when (item.title.toString()) {
                "Mute notifications", "Unmute notifications" -> updateMuteSetting(!isMuted)
                "See group members" -> showGroupMembers()
                "View profile" -> showPeerProfile()
            }
            true
        }
        popup.show()
    }

    private fun updateMuteSetting(muted: Boolean) {
        settingsDocument().set(mapOf("muted" to muted))
            .addOnSuccessListener {
                isMuted = muted
                if (isAdded) Toast.makeText(
                    requireContext(),
                    if (muted) "Chat notifications muted" else "Chat notifications unmuted",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .addOnFailureListener { error ->
                if (isAdded) Toast.makeText(
                    requireContext(), "Could not update setting: ${error.message}", Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun showGroupMembers() {
        if (currentIntake.isBlank() || currentSection.isBlank()) return
        db.collection("users").whereEqualTo("section", currentSection).get()
            .addOnSuccessListener { snapshot ->
                if (!isAdded) return@addOnSuccessListener
                val names = snapshot.documents.filter { doc ->
                    doc.getString("role") == "Student" &&
                        doc.getString("intake") == currentIntake
                }.map { doc -> doc.getString("fullName") ?: "Student" }
                    .sortedBy { it.lowercase() }
                AlertDialog.Builder(requireContext())
                    .setTitle("Group members (${names.size})")
                    .setItems(names.toTypedArray(), null)
                    .setPositiveButton("Close", null)
                    .show()
            }
            .addOnFailureListener { error ->
                if (isAdded) Toast.makeText(
                    requireContext(), "Could not load members: ${error.message}", Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun showPeerProfile() {
        if (peerUid.isBlank()) return
        db.collection("users").document(peerUid).get()
            .addOnSuccessListener { doc ->
                if (!isAdded) return@addOnSuccessListener
                val name = doc.getString("fullName") ?: peerName.ifBlank { "Student" }
                val intake = doc.getString("intake").orEmpty()
                val section = doc.getString("section").orEmpty()
                AlertDialog.Builder(requireContext())
                    .setTitle(name)
                    .setMessage("Intake: $intake\nSection: $section")
                    .setPositiveButton("Close", null)
                    .show()
            }
            .addOnFailureListener { error ->
                if (isAdded) Toast.makeText(
                    requireContext(), "Could not load profile: ${error.message}", Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun attachImage(uri: Uri) {
        val encoded = AttachmentHelper.encodeImageBase64(requireContext(), uri)
        if (encoded == null) {
            Toast.makeText(requireContext(), "Could not load image", Toast.LENGTH_SHORT).show()
            return
        }
        pendingImage = encoded
        Toast.makeText(requireContext(), "Image attached, tap Send", Toast.LENGTH_SHORT).show()
    }

    private fun setupMessagesListener() {
        messagesListener = db.collection("conversations").document(conversationId)
            .collection("messages")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val messages = snapshot.documents.mapNotNull { doc ->
                    doc.data?.let { ChatMessage.fromDocument(doc.id, it) }
                }.sortedBy { it.sentAtMillis }

                renderMessages(messages)
            }
    }

    private fun renderMessages(messages: List<ChatMessage>) {
        messagesContainer.removeAllViews()

        for (message in messages) {
            val item = layoutInflater.inflate(R.layout.item_messaging_message, messagesContainer, false)

            val tvSenderName = item.findViewById<TextView>(R.id.tvSenderName)
            val tvMessageText = item.findViewById<TextView>(R.id.tvMessageText)
            val ivImage = item.findViewById<ImageView>(R.id.ivImage)

            val isSelf = message.senderUid == currentUid
            val gravity = if (isSelf) Gravity.END else Gravity.START

            tvSenderName.text = message.senderName
            tvSenderName.visibility =
                if (isSectionChat && !isSelf) View.VISIBLE else View.GONE

            val nameLp = tvSenderName.layoutParams as LinearLayout.LayoutParams
            val textLp = tvMessageText.layoutParams as LinearLayout.LayoutParams
            val imageLp = ivImage.layoutParams as LinearLayout.LayoutParams
            nameLp.gravity = gravity
            textLp.gravity = gravity
            imageLp.gravity = gravity

            if (message.imageBase64.isNotBlank()) {
                val bitmap = AttachmentHelper.decodeBase64(message.imageBase64)
                if (bitmap != null) {
                    ivImage.visibility = View.VISIBLE
                    ivImage.setImageBitmap(bitmap)
                    ivImage.setOnClickListener {
                        AttachmentHelper.showImageFullScreen(requireContext(), message.imageBase64)
                    }
                } else {
                    ivImage.visibility = View.GONE
                }
            } else {
                ivImage.visibility = View.GONE
            }

            if (message.text.isNotBlank()) {
                tvMessageText.visibility = View.VISIBLE
                tvMessageText.text = message.text
            } else {
                tvMessageText.visibility = View.GONE
            }

            if (isSelf) {
                tvMessageText.backgroundTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.brand_purple)
                )
                tvMessageText.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            } else {
                tvMessageText.backgroundTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.white)
                )
                tvMessageText.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.text_primary)
                )
            }

            messagesContainer.addView(item)
        }

        scrollChat.post { scrollChat.fullScroll(View.FOCUS_DOWN) }
    }

    private fun sendMessage() {
        val text = etMessage.text?.toString()?.trim().orEmpty()
        val imageBase64 = pendingImage ?: ""
        if (text.isEmpty() && imageBase64.isEmpty()) return

        val now = System.currentTimeMillis()
        val preview = when {
            imageBase64.isNotEmpty() && text.isNotEmpty() -> "$text 📷"
            imageBase64.isNotEmpty() -> "📷 Photo"
            else -> text
        }

        val conversationData = if (isSectionChat) {
            hashMapOf<String, Any>(
                "type" to Conversation.TYPE_SECTION,
                "sectionId" to sectionId,
                "sectionTitle" to sectionTitle,
                "lastMessage" to preview,
                "lastMessageAt" to now,
                "lastSenderId" to currentUid
            )
        } else {
            hashMapOf<String, Any>(
                "type" to Conversation.TYPE_DIRECT,
                "participantIds" to listOf(currentUid, peerUid).sorted(),
                "participantNames" to mapOf(currentUid to currentName, peerUid to peerName),
                "lastMessage" to preview,
                "lastMessageAt" to now,
                "lastSenderId" to currentUid
            )
        }

        val messageData = hashMapOf<String, Any>(
            "senderUid" to currentUid,
            "senderName" to currentName.ifBlank { "Student" },
            "text" to text,
            "imageBase64" to imageBase64,
            "sentAtMillis" to now
        )

        db.collection("conversations").document(conversationId)
            .set(conversationData, SetOptions.merge())
            .addOnSuccessListener {
                db.collection("conversations").document(conversationId)
                    .collection("messages")
                    .add(messageData)
                    .addOnSuccessListener {
                        etMessage.text?.clear()
                        pendingImage = null
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(
                            requireContext(),
                            "Failed: ${e.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), "Failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        messagesListener?.remove()
        messagesListener = null
    }
}
