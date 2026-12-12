package com.example.academix

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MessagesFragment : Fragment() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private lateinit var sectionGroupCard: View
    private lateinit var tvSectionSubtitle: TextView
    private lateinit var directContainer: LinearLayout
    private lateinit var tvEmpty: TextView

    private var currentUid: String = ""
    private var currentName: String = ""
    private var intake: String = ""
    private var section: String = ""
    private var sectionGroupId: String = ""

    private var directListener: ListenerRegistration? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_messages, container, false)

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        sectionGroupCard = view.findViewById(R.id.sectionGroupCard)
        tvSectionSubtitle = view.findViewById(R.id.tvSectionSubtitle)
        directContainer = view.findViewById(R.id.directContainer)
        tvEmpty = view.findViewById(R.id.tvEmpty)

        view.findViewById<TextView>(R.id.tvBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        view.findViewById<View>(R.id.fabNew).setOnClickListener {
            (activity as? MainActivity)?.showNewConversation()
        }

        sectionGroupCard.setOnClickListener {
            if (sectionGroupId.isNotBlank()) {
                (activity as? MainActivity)?.showChat(
                    conversationId = sectionGroupId,
                    title = "Section Group",
                    isSectionChat = true,
                    sectionId = sectionGroupId,
                    sectionTitle = "Intake $intake · Section $section"
                )
            }
        }

        loadCurrentUser()

        return view
    }

    private fun loadCurrentUser() {
        val uid = auth.currentUser?.uid ?: return
        currentUid = uid

        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                currentName = doc.getString("fullName") ?: "Student"
                intake = doc.getString("intake") ?: ""
                section = doc.getString("section") ?: ""
                setupSectionGroup()
                setupDirectListener()
            }
    }

    private fun setupSectionGroup() {
        if (intake.isBlank() || section.isBlank()) {
            sectionGroupCard.visibility = View.GONE
            return
        }
        sectionGroupId = Conversation.sectionId(intake, section)
        sectionGroupCard.visibility = View.VISIBLE
        tvSectionSubtitle.text = "Intake $intake · Section $section"
    }

    private fun setupDirectListener() {
        directListener = db.collection("conversations")
            .whereArrayContains("participantIds", currentUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val conversations = snapshot.documents.mapNotNull { doc ->
                    doc.data?.let { Conversation.fromDocument(doc.id, it) }
                }
                    .filter { it.type == Conversation.TYPE_DIRECT }
                    .sortedByDescending { it.lastMessageAt }

                renderDirect(conversations)
            }
    }

    private fun renderDirect(conversations: List<Conversation>) {
        directContainer.removeAllViews()

        if (conversations.isEmpty()) {
            tvEmpty.visibility = View.VISIBLE
            return
        }
        tvEmpty.visibility = View.GONE

        for (conv in conversations) {
            val item = layoutInflater.inflate(R.layout.item_conversation, directContainer, false)

            val otherUid = conv.participantIds.firstOrNull { it != currentUid } ?: ""
            val otherName = conv.participantNames[otherUid] ?: "Student"

            item.findViewById<TextView>(R.id.tvName).text = otherName
            item.findViewById<TextView>(R.id.tvPreview).text =
                conv.lastMessage.ifBlank { "Start chatting" }
            item.findViewById<TextView>(R.id.tvTime).text = formatTime(conv.lastMessageAt)
            item.findViewById<TextView>(R.id.tvAvatar).text =
                otherName.firstOrNull()?.toString()?.uppercase() ?: "S"

            item.setOnClickListener {
                (activity as? MainActivity)?.showChat(
                    conversationId = conv.id,
                    title = otherName,
                    isSectionChat = false,
                    peerUid = otherUid,
                    peerName = otherName
                )
            }

            directContainer.addView(item)
        }
    }

    private fun formatTime(millis: Long): String {
        if (millis <= 0L) return ""
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        directListener?.remove()
        directListener = null
    }
}
