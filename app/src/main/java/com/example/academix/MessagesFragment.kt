package com.example.academix

import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions

class MessagesFragment : Fragment() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var tvSectionChat: TextView
    private lateinit var tvEmpty: TextView
    private lateinit var directChatsContainer: LinearLayout
    private lateinit var membersContainer: LinearLayout

    private var sectionId: String? = null
    private var sectionTitle: String = ""
    private var currentUid: String = ""
    private var memberNames: Map<String, String> = emptyMap()
    private var directChatDocuments: List<DocumentSnapshot> = emptyList()
    private var chatsListener: ListenerRegistration? = null
    private var membersListener: ListenerRegistration? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_messages, container, false)
        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()
        tvSectionChat = view.findViewById(R.id.tvSectionChat)
        tvEmpty = view.findViewById(R.id.tvEmpty)
        directChatsContainer = view.findViewById(R.id.directChatsContainer)
        membersContainer = view.findViewById(R.id.membersContainer)

        view.findViewById<View>(R.id.tvBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        loadMembership()
        return view
    }

    private fun loadMembership() {
        currentUid = auth.currentUser?.uid.orEmpty()
        if (currentUid.isBlank()) {
            showError("Please sign in again to use messages.")
            return
        }

        db.collection("users").document(currentUid).get()
            .addOnSuccessListener { profile ->
                if (!isAdded) return@addOnSuccessListener
                sectionId = SectionChatIds.fromProfile(
                    profile.getString("department").orEmpty(),
                    profile.getString("intake").orEmpty(),
                    profile.getString("section").orEmpty()
                )
                val id = sectionId
                if (id == null) {
                    showError("Your profile does not have a complete section assigned.")
                    return@addOnSuccessListener
                }

                sectionTitle = listOf(
                    profile.getString("department").orEmpty(),
                    "Intake ${profile.getString("intake").orEmpty()}",
                    "Section ${profile.getString("section").orEmpty()}"
                ).joinToString(" · ")

                db.collection("sections").document(id)
                    .collection("members").document(currentUid)
                    .get()
                    .addOnSuccessListener { membership ->
                        if (!isAdded) return@addOnSuccessListener
                        if (!membership.exists()) {
                            showError("You are not an approved member of this section yet.")
                            return@addOnSuccessListener
                        }
                        loadSectionMembers(id)
                        listenForDirectChats()
                    }
                    .addOnFailureListener { error ->
                        if (isAdded) showError("Could not verify section access: ${error.message}")
                    }
            }
            .addOnFailureListener { error ->
                if (isAdded) showError("Could not load your profile: ${error.message}")
            }
    }

    private fun loadSectionMembers(id: String) {
        tvSectionChat.text = "Open $sectionTitle group chat"
        tvSectionChat.setOnClickListener {
            (activity as? MainActivity)?.showChat(
                "$sectionTitle group",
                id,
                isSectionChat = true
            )
        }

        membersListener?.remove()
        membersListener = db.collection("sections").document(id)
            .collection("members")
            .addSnapshotListener { snapshot, error ->
                if (!isAdded) return@addSnapshotListener
                if (error != null) {
                    showError("Could not load section members: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null) {
                    showError("Could not load section members.")
                    return@addSnapshotListener
                }

                val members = snapshot.documents
                memberNames = members.associate { member ->
                    member.id to (member.getString("fullName") ?: "Member")
                }
                renderMembers(members)
                renderDirectChats(directChatDocuments)
            }
    }

    private fun renderMembers(members: List<DocumentSnapshot>) {
        membersContainer.removeAllViews()
        val otherMembers = members.filter { it.id != currentUid }
        if (otherMembers.isEmpty()) {
            addLabel(membersContainer, "No other section members are available yet.")
            return
        }

        otherMembers.sortedBy { memberNames[it.id]?.lowercase().orEmpty() }.forEach { member ->
            val name = memberNames[member.id] ?: "Member"
            val role = member.getString("role").orEmpty()
            addRow(
                membersContainer,
                name,
                role.ifBlank { "Send a direct message" }
            ) {
                openDirectChat(member.id, name)
            }
        }
    }

    private fun listenForDirectChats() {
        chatsListener?.remove()
        chatsListener = db.collection("conversations")
            .whereArrayContains("participantIds", currentUid)
            .whereEqualTo("sectionId", sectionId)
            .addSnapshotListener { snapshot, error ->
                if (!isAdded) return@addSnapshotListener
                if (error != null) {
                    showError("Could not load direct messages: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null) {
                    showError("Could not load direct messages.")
                    return@addSnapshotListener
                }
                directChatDocuments = snapshot.documents
                renderDirectChats(directChatDocuments)
            }
    }

    private fun renderDirectChats(chats: List<DocumentSnapshot>) {
        directChatsContainer.removeAllViews()
        val directChats = chats.filter {
            it.getString("type") == "direct" && it.getString("sectionId") == sectionId
        }.sortedByDescending {
            it.getTimestamp("lastMessageAt")?.toDate()?.time ?: 0L
        }

        if (directChats.isEmpty()) {
            tvEmpty.visibility = View.VISIBLE
            return
        }

        tvEmpty.visibility = View.GONE
        directChats.forEach { chat ->
            val otherUid = (chat.get("participantIds") as? List<*>)
                ?.filterIsInstance<String>()
                ?.firstOrNull { it != currentUid }
                ?: return@forEach
            val name = memberNames[otherUid] ?: "Section member"
            val preview = chat.getString("lastMessage").orEmpty()
                .ifBlank { "Start your conversation" }
            addRow(directChatsContainer, name, preview) {
                (activity as? MainActivity)?.showChat(
                    name,
                    sectionId.orEmpty(),
                    isSectionChat = false,
                    conversationId = chat.id
                )
            }
        }
    }

    private fun openDirectChat(otherUid: String, otherName: String) {
        val id = sectionId ?: return
        val conversationId = SectionChatIds.directConversationId(currentUid, otherUid)
        val conversation = db.collection("conversations").document(conversationId)
        val data = mapOf(
            "type" to "direct",
            "sectionId" to id,
            "participantIds" to listOf(currentUid, otherUid).sorted()
        )
        conversation.set(data, SetOptions.merge())
            .addOnSuccessListener {
                if (isAdded) {
                    (activity as? MainActivity)?.showChat(
                        otherName, id, isSectionChat = false,
                        conversationId = conversationId
                    )
                }
            }
            .addOnFailureListener { error ->
                if (isAdded) showError("Could not start conversation: ${error.message}")
            }
    }

    private fun addRow(
        container: LinearLayout,
        title: String,
        subtitle: String,
        onClick: () -> Unit
    ) {
        val row = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setBackgroundResource(R.drawable.bg_card)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        val titleView = TextView(requireContext()).apply {
            text = title
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(resources.getColor(R.color.text_primary, null))
        }
        val subtitleView = TextView(requireContext()).apply {
            text = subtitle
            textSize = 13f
            setTextColor(resources.getColor(R.color.text_secondary, null))
            maxLines = 2
        }
        row.addView(titleView)
        row.addView(subtitleView)
        container.addView(row, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(10) })
    }

    private fun addLabel(container: LinearLayout, text: String) {
        container.addView(TextView(requireContext()).apply {
            this.text = text
            textSize = 13f
            setTextColor(resources.getColor(R.color.text_muted, null))
            setPadding(dp(4), dp(8), dp(4), dp(8))
        })
    }

    private fun showError(message: String) {
        tvEmpty.visibility = View.VISIBLE
        tvEmpty.text = message
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onDestroyView() {
        chatsListener?.remove()
        membersListener?.remove()
        chatsListener = null
        membersListener = null
        super.onDestroyView()
    }
}
