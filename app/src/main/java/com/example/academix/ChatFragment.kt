package com.example.academix

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.app.AlertDialog
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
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
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ChatFragment : Fragment() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private lateinit var tvTitle: TextView
    private lateinit var scrollChat: ScrollView
    private lateinit var messagesContainer: LinearLayout
    private lateinit var etMessage: TextInputEditText
    private lateinit var btnSend: MaterialButton
    private lateinit var btnAttachImage: MaterialButton
    private lateinit var imagePreviewBar: LinearLayout
    private lateinit var ivImagePreview: ImageView
    private lateinit var btnCancelImage: MaterialButton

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
        imagePreviewBar = view.findViewById(R.id.imagePreviewBar)
        ivImagePreview = view.findViewById(R.id.ivImagePreview)
        btnCancelImage = view.findViewById(R.id.btnCancelImage)

        tvTitle.text = arguments?.getString(ARG_TITLE) ?: "Chat"

        view.findViewById<TextView>(R.id.tvBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        view.findViewById<View>(R.id.btnChatSettings).setOnClickListener { anchor ->
            showChatSettings(anchor)
        }

        btnSend.setOnClickListener { sendMessage() }
        btnAttachImage.setOnClickListener { pickImageLauncher.launch("image/*") }
        btnCancelImage.setOnClickListener { clearPendingImage() }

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
        AttachmentHelper.decodeBase64(encoded)?.let { ivImagePreview.setImageBitmap(it) }
        imagePreviewBar.visibility = View.VISIBLE
    }

    private fun clearPendingImage() {
        pendingImage = null
        imagePreviewBar.visibility = View.GONE
    }

    private fun setupMessagesListener() {
        messagesListener = db.collection("conversations").document(conversationId)
            .collection("messages")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val messages = snapshot.documents.mapNotNull { doc ->
                    doc.data?.let { ChatMessage.fromDocument(doc.id, it) }
                }.sortedBy { it.sentAtMillis }

                markIncomingDelivered(messages)
                renderMessages(messages)
            }
    }

    private fun markIncomingDelivered(messages: List<ChatMessage>) {
        for (message in messages) {
            if (message.senderUid != currentUid && message.status == ChatMessage.STATUS_SENT) {
                db.collection("conversations").document(conversationId)
                    .collection("messages").document(message.id)
                    .update("status", ChatMessage.STATUS_DELIVERED)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        markIncomingAsRead()
    }

    private fun markIncomingAsRead() {
        if (conversationId.isBlank()) return
        db.collection("conversations").document(conversationId)
            .collection("messages")
            .get()
            .addOnSuccessListener { snapshot ->
                for (doc in snapshot.documents) {
                    val data = doc.data ?: continue
                    val senderUid = data["senderUid"] as? String ?: continue
                    val status = data["status"] as? String ?: ""
                    if (senderUid != currentUid && status != ChatMessage.STATUS_READ) {
                        doc.reference.update("status", ChatMessage.STATUS_READ)
                    }
                }
            }
    }

    private fun renderMessages(messages: List<ChatMessage>) {
        messagesContainer.removeAllViews()

        for (message in messages) {
            val item = layoutInflater.inflate(R.layout.item_messaging_message, messagesContainer, false)

            val tvSenderName = item.findViewById<TextView>(R.id.tvSenderName)
            val tvMessageText = item.findViewById<TextView>(R.id.tvMessageText)
            val ivImage = item.findViewById<ImageView>(R.id.ivImage)
            val metaRow = item.findViewById<LinearLayout>(R.id.metaRow)
            val tvTime = item.findViewById<TextView>(R.id.tvTime)
            val tvTick = item.findViewById<TextView>(R.id.tvTick)

            val isSelf = message.senderUid == currentUid
            val gravity = if (isSelf) Gravity.END else Gravity.START

            tvSenderName.text = message.senderName
            tvSenderName.visibility =
                if (isSectionChat && !isSelf) View.VISIBLE else View.GONE

            val nameLp = tvSenderName.layoutParams as LinearLayout.LayoutParams
            val textLp = tvMessageText.layoutParams as LinearLayout.LayoutParams
            val imageLp = ivImage.layoutParams as LinearLayout.LayoutParams
            val metaLp = metaRow.layoutParams as LinearLayout.LayoutParams
            nameLp.gravity = gravity
            textLp.gravity = gravity
            imageLp.gravity = gravity
            metaLp.gravity = gravity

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

            // Time + tick (WhatsApp-style)
            tvTime.text = formatTime(message.sentAtMillis)

            if (isSelf) {
                tvTick.visibility = View.VISIBLE
                when (message.status) {
                    ChatMessage.STATUS_READ -> {
                        tvTick.text = "✓✓"
                        tvTick.setTextColor(
                            ContextCompat.getColor(requireContext(), R.color.accent_assignment)
                        )
                    }
                    ChatMessage.STATUS_DELIVERED -> {
                        tvTick.text = "✓✓"
                        tvTick.setTextColor(
                            ContextCompat.getColor(requireContext(), R.color.text_muted)
                        )
                    }
                    else -> {
                        tvTick.text = "✓"
                        tvTick.setTextColor(
                            ContextCompat.getColor(requireContext(), R.color.text_muted)
                        )
                    }
                }
            } else {
                tvTick.visibility = View.GONE
            }

            tvMessageText.setOnLongClickListener {
                showMessageOptions(message, tvMessageText)
                true
            }
            ivImage.setOnLongClickListener {
                showMessageOptions(message, ivImage)
                true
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
            "sentAtMillis" to now,
            "status" to ChatMessage.STATUS_SENT
        )

        db.collection("conversations").document(conversationId)
            .set(conversationData, SetOptions.merge())
            .addOnSuccessListener {
                db.collection("conversations").document(conversationId)
                    .collection("messages")
                    .add(messageData)
                    .addOnSuccessListener {
                        etMessage.text?.clear()
                        clearPendingImage()
                        notifyChatMessage(text, imageBase64)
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

    private fun showMessageOptions(message: ChatMessage, anchor: View) {
        val isSelf = message.senderUid == currentUid
        val popup = PopupMenu(requireContext(), anchor)

        if (message.text.isNotBlank()) popup.menu.add("Copy")
        if (isSelf && message.text.isNotBlank()) popup.menu.add("Edit")
        if (isSelf) popup.menu.add("Delete")

        popup.setOnMenuItemClickListener { item ->
            when (item.title.toString()) {
                "Copy" -> copyMessage(message.text)
                "Edit" -> showEditDialog(message)
                "Delete" -> showDeleteConfirm(message)
            }
            true
        }
        popup.show()
    }

    private fun copyMessage(text: String) {
        val clipboard = requireContext()
            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Message", text))
        Toast.makeText(requireContext(), "Copied", Toast.LENGTH_SHORT).show()
    }

    private fun showEditDialog(message: ChatMessage) {
        val container = FrameLayout(requireContext())
        val padding = (20 * resources.displayMetrics.density).toInt()
        container.setPadding(padding, padding / 2, padding, 0)

        val input = EditText(requireContext()).apply {
            setText(message.text)
            setSelection(message.text.length)
        }
        container.addView(input)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Edit message")
            .setView(container)
            .setPositiveButton("Save") { _, _ ->
                val newText = input.text.toString().trim()
                if (newText.isEmpty() || newText == message.text) return@setPositiveButton
                db.collection("conversations").document(conversationId)
                    .collection("messages").document(message.id)
                    .update("text", newText)
                    .addOnFailureListener { e ->
                        Toast.makeText(
                            requireContext(),
                            "Failed: ${e.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showDeleteConfirm(message: ChatMessage) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Delete message?")
            .setMessage("This message will be permanently deleted.")
            .setPositiveButton("Delete") { _, _ ->
                db.collection("conversations").document(conversationId)
                    .collection("messages").document(message.id)
                    .delete()
                    .addOnFailureListener { e ->
                        Toast.makeText(
                            requireContext(),
                            "Failed: ${e.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun formatTime(millis: Long): String {
        if (millis <= 0L) return ""
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))
    }

    private fun notifyChatMessage(text: String, imageBase64: String) {
        val body = when {
            imageBase64.isNotEmpty() && text.isNotEmpty() -> "$text 📷"
            imageBase64.isNotEmpty() -> "📷 Photo"
            else -> text
        }
        if (isSectionChat) {
            val sectionName = sectionTitle.ifBlank { "Section group" }
            NotificationCenter.notifySectionChat(
                sectionId,
                sectionName,
                "$currentName: $body",
                conversationId,
                currentUid
            )
        } else {
            NotificationCenter.notifyUser(
                peerUid,
                AppNotification.TYPE_CHAT,
                currentName.ifBlank { "Student" },
                body,
                conversationId
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        messagesListener?.remove()
        messagesListener = null
    }
}
