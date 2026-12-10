package com.example.academix

import android.graphics.Typeface
import android.os.Bundle
import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import java.util.Date

class MessagesFragment : Fragment() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth
    private lateinit var tvSectionLabel: TextView
    private lateinit var tvSectionChat: TextView
    private lateinit var tvSectionChatSubtitle: TextView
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
        tvSectionLabel = view.findViewById(R.id.tvSectionLabel)
        tvSectionChat = view.findViewById(R.id.tvSectionChat)
        tvSectionChatSubtitle = view.findViewById(R.id.tvSectionChatSubtitle)
        tvEmpty = view.findViewById(R.id.tvEmpty)
        directChatsContainer = view.findViewById(R.id.directChatsContainer)
        membersContainer = view.findViewById(R.id.membersContainer)

        view.findViewById<View>(R.id.tvBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        view.findViewById<View>(R.id.cardSectionGroup).setOnClickListener {
            val id = sectionId ?: return@setOnClickListener
            (activity as? MainActivity)?.showChat(
                "$sectionTitle group",
                id,
                isSectionChat = true
            )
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

                tvSectionLabel.text = sectionTitle
                tvSectionChat.text = "Section group chat"
                tvSectionChatSubtitle.text = "Everyone in your section"

                val memberRef = db.collection("sections").document(id)
                    .collection("members").document(currentUid)
                memberRef.get()
                    .addOnSuccessListener { membership ->
                        if (!isAdded) return@addOnSuccessListener
                        if (!membership.exists()) {
                            if (!BuildConfig.DEBUG) {
                                showError("You are not an approved member of this section yet.")
                                return@addOnSuccessListener
                            }

                            val memberData = mapOf(
                                "fullName" to (profile.getString("fullName") ?: "Member"),
                                "role" to (profile.getString("role") ?: "Student")
                            )
                            memberRef.set(memberData)
                                .addOnSuccessListener {
                                    if (isAdded) openSectionMessaging(id)
                                }
                                .addOnFailureListener { error ->
                                    if (isAdded) {
                                        showError("Could not join test section: ${error.message}")
                                    }
                                }
                            return@addOnSuccessListener
                        }
                        openSectionMessaging(id)
                    }
                    .addOnFailureListener { error ->
                        if (isAdded) showError("Could not verify section access: ${error.message}")
                    }
            }
            .addOnFailureListener { error ->
                if (isAdded) showError("Could not load your profile: ${error.message}")
            }
    }

    private fun openSectionMessaging(id: String) {
        loadSectionMembers(id)
        listenForDirectChats()
    }

    private fun loadSectionMembers(id: String) {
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
            addChatRow(
                container = membersContainer,
                avatarKey = member.id,
                title = name,
                subtitle = if (role.isBlank()) "Tap to start chatting" else role,
                badge = role,
                time = null,
                tintBadge = false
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
                .ifBlank { "Say hello 👋" }
            val lastAt = chat.getTimestamp("lastMessageAt")?.toDate()
            addChatRow(
                container = directChatsContainer,
                avatarKey = otherUid,
                title = name,
                subtitle = preview,
                badge = null,
                time = relativeTime(lastAt),
                tintBadge = true
            ) {
                (activity as? MainActivity)?.showChat(
                    name,
                    sectionId.orEmpty(),
                    isSectionChat = false,
                    conversationId = chat.id
                )
            }
        }
    }

    private fun relativeTime(date: Date?): String? {
        if (date == null) return null
        return DateUtils.getRelativeTimeSpanString(
            date.time,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS
        ).toString()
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

    /**
     * A messenger-style list row: colored avatar with the person's initial,
     * bold name, one-line preview or role, optional time / role badge and a chevron.
     */
    private fun addChatRow(
        container: LinearLayout,
        avatarKey: String,
        title: String,
        subtitle: String,
        badge: String?,
        time: String?,
        tintBadge: Boolean,
        onClick: () -> Unit
    ) {
        val context = requireContext()
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setBackgroundResource(R.drawable.bg_list_row)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

        val avatar = TextView(context).apply {
            text = AvatarPalette.initial(title)
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, android.R.color.white))
            gravity = android.view.Gravity.CENTER
            setBackgroundResource(R.drawable.bg_icon_circle)
            backgroundTintList = android.content.res.ColorStateList.valueOf(
                AvatarPalette.colorFor(context, avatarKey)
            )
        }
        row.addView(avatar, LinearLayout.LayoutParams(dp(46), dp(46)))

        val textColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        val titleView = TextView(context).apply {
            text = title
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
        }
        val subtitleView = TextView(context).apply {
            text = subtitle
            textSize = 13f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
        }
        textColumn.addView(titleView)
        textColumn.addView(subtitleView)

        row.addView(textColumn, LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ).apply { marginStart = dp(12); marginEnd = dp(8) })

        val rightColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.END
        }
        time?.let {
            rightColumn.addView(TextView(context).apply {
                text = it
                textSize = 11f
                setTextColor(ContextCompat.getColor(context, R.color.text_muted))
            })
        }
        badge?.takeIf { it.isNotBlank() }?.let { role ->
            val timeParams = rightColumn.getChildAt(0)?.layoutParams as? LinearLayout.LayoutParams
            if (timeParams != null) timeParams.bottomMargin = dp(4)
            rightColumn.addView(TextView(context).apply {
                text = role
                textSize = 10f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(context, R.color.brand_purple))
                setBackgroundResource(R.drawable.bg_chip)
                if (!tintBadge) {
                    backgroundTintList = android.content.res.ColorStateList.valueOf(
                        AvatarPalette.softColorFor(context, avatarKey)
                    )
                } else {
                    backgroundTintList = android.content.res.ColorStateList.valueOf(
                        ContextCompat.getColor(context, R.color.accent_notice_soft)
                    )
                }
                setPadding(dp(10), dp(3), dp(10), dp(3))
            })
        }
        rightColumn.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_chevron_right)
            imageTintList = android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(context, R.color.text_muted)
            )
            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply {
                topMargin = dp(4)
            }
        })
        row.addView(rightColumn, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        container.addView(row, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) })
    }

    private fun addLabel(container: LinearLayout, text: String) {
        container.addView(TextView(requireContext()).apply {
            this.text = text
            textSize = 13f
            setTextColor(ContextCompat.getColor(requireContext(), R.color.text_muted))
            setPadding(dp(8), dp(12), dp(8), dp(12))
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
