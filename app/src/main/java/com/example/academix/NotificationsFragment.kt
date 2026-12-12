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

class NotificationsFragment : Fragment() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private lateinit var notificationsContainer: LinearLayout
    private lateinit var tvEmpty: TextView

    private var currentUid: String = ""

    private var listener: ListenerRegistration? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_notifications, container, false)

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        notificationsContainer = view.findViewById(R.id.notificationsContainer)
        tvEmpty = view.findViewById(R.id.tvEmpty)

        view.findViewById<TextView>(R.id.tvBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        currentUid = auth.currentUser?.uid ?: ""
        setupListener()

        return view
    }

    private fun setupListener() {
        if (currentUid.isBlank()) return

        listener = db.collection("notifications")
            .whereEqualTo("recipientUid", currentUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val notifications = snapshot.documents.mapNotNull { doc ->
                    doc.data?.let { AppNotification.fromDocument(doc.id, it) }
                }.sortedByDescending { it.createdAtMillis }

                render(notifications)
            }
    }

    private fun render(notifications: List<AppNotification>) {
        notificationsContainer.removeAllViews()

        if (notifications.isEmpty()) {
            tvEmpty.visibility = View.VISIBLE
            return
        }
        tvEmpty.visibility = View.GONE

        for (notification in notifications) {
            val item = layoutInflater.inflate(R.layout.item_notification, notificationsContainer, false)

            item.findViewById<TextView>(R.id.tvNotifTitle).text = notification.title
            item.findViewById<TextView>(R.id.tvNotifBody).text = notification.body
            item.findViewById<TextView>(R.id.tvNotifTime).text =
                formatTimestamp(notification.createdAtMillis)
            item.findViewById<TextView>(R.id.tvNotifType).text = typeLabel(notification.type)
            item.findViewById<View>(R.id.vUnreadDot).visibility =
                if (notification.read) View.GONE else View.VISIBLE

            item.setOnClickListener {
                markRead(notification)
                navigate(notification)
            }

            notificationsContainer.addView(item)
        }
    }

    private fun markRead(notification: AppNotification) {
        if (notification.read) return
        db.collection("notifications").document(notification.id).update("read", true)
    }

    private fun navigate(notification: AppNotification) {
        when (notification.type) {
            AppNotification.TYPE_NOTICE ->
                (activity as? MainActivity)?.selectTab(R.id.nav_notice)
            AppNotification.TYPE_ASSIGNMENT -> fetchAssignment(notification.sourceId)
            AppNotification.TYPE_HELP -> fetchTicket(notification.sourceId)
            AppNotification.TYPE_CHAT -> fetchConversation(notification.sourceId)
        }
    }

    private fun fetchAssignment(id: String) {
        db.collection("assignments").document(id).get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) return@addOnSuccessListener
                val data = doc.data ?: return@addOnSuccessListener
                (activity as? MainActivity)?.showAssignmentDetail(
                    Assignment.fromDocument(doc.id, data)
                )
            }
    }

    private fun fetchTicket(id: String) {
        db.collection("help_requests").document(id).get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) return@addOnSuccessListener
                val data = doc.data ?: return@addOnSuccessListener
                (activity as? MainActivity)?.showTicketDetail(
                    HelpRequest.fromDocument(doc.id, data)
                )
            }
    }

    private fun fetchConversation(id: String) {
        db.collection("conversations").document(id).get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) return@addOnSuccessListener
                val data = doc.data ?: return@addOnSuccessListener
                val conv = Conversation.fromDocument(doc.id, data)
                val activity = activity as? MainActivity ?: return@addOnSuccessListener

                if (conv.type == Conversation.TYPE_SECTION) {
                    activity.showChat(
                        conversationId = conv.id,
                        title = conv.sectionTitle.ifBlank { "Section Group" },
                        isSectionChat = true,
                        sectionId = conv.sectionId,
                        sectionTitle = conv.sectionTitle
                    )
                } else {
                    val otherUid = conv.participantIds.firstOrNull { it != currentUid } ?: ""
                    val otherName = conv.participantNames[otherUid] ?: "Student"
                    activity.showChat(
                        conversationId = conv.id,
                        title = otherName,
                        isSectionChat = false,
                        peerUid = otherUid,
                        peerName = otherName
                    )
                }
            }
    }

    private fun typeLabel(type: String): String = when (type) {
        AppNotification.TYPE_NOTICE -> "Notice"
        AppNotification.TYPE_ASSIGNMENT -> "Assignment"
        AppNotification.TYPE_HELP -> "Help Request"
        AppNotification.TYPE_CHAT -> "Message"
        else -> "Update"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listener?.remove()
        listener = null
    }
}
