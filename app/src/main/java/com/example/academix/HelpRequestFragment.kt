package com.example.academix

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class HelpRequestFragment : Fragment() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private lateinit var tvTitle: TextView
    private lateinit var contentContainer: LinearLayout
    private lateinit var tvEmpty: TextView
    private lateinit var fabNew: FloatingActionButton

    private var listener: ListenerRegistration? = null
    private var currentRole: String = "Student"

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_help_request, container, false)

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        tvTitle = view.findViewById(R.id.tvTitle)
        contentContainer = view.findViewById(R.id.contentContainer)
        tvEmpty = view.findViewById(R.id.tvEmpty)
        fabNew = view.findViewById(R.id.fabNew)

        view.findViewById<TextView>(R.id.tvBack).setOnClickListener {
            (activity as? MainActivity)?.selectTab(R.id.nav_home)
        }

        fabNew.setOnClickListener {
            (activity as? MainActivity)?.showNewHelpRequest()
        }

        loadRole()
        return view
    }

    private fun loadRole() {
        val uid = auth.currentUser?.uid ?: return

        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                currentRole = doc.getString("role") ?: "Student"
                if (currentRole == "Teacher") showTeacherView() else showStudentView()
            }
    }

    private fun showTeacherView() {
        tvTitle.text = "Help Requests"
        fabNew.visibility = View.GONE

        val uid = auth.currentUser?.uid ?: return

        listener?.remove()
        listener = db.collection("help_requests")
            .whereEqualTo("teacherUid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val tickets = snapshot.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    HelpRequest.fromDocument(doc.id, data)
                }.sortedByDescending { it.createdAtMillis }

                renderTickets(tickets, isTeacher = true)
            }
    }

    private fun showStudentView() {
        tvTitle.text = "My Help Requests"
        fabNew.visibility = View.VISIBLE

        val uid = auth.currentUser?.uid ?: return

        listener?.remove()
        listener = db.collection("help_requests")
            .whereEqualTo("studentUid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val tickets = snapshot.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    HelpRequest.fromDocument(doc.id, data)
                }.sortedByDescending { it.createdAtMillis }

                renderTickets(tickets, isTeacher = false)
            }
    }

    private fun renderTickets(tickets: List<HelpRequest>, isTeacher: Boolean) {
        contentContainer.removeAllViews()

        if (tickets.isEmpty()) {
            tvEmpty.visibility = View.VISIBLE
            tvEmpty.text = "No help requests"
            return
        }

        tvEmpty.visibility = View.GONE

        for (ticket in tickets) {
            val item = layoutInflater.inflate(R.layout.item_ticket, contentContainer, false)

            item.findViewById<TextView>(R.id.tvStatus).apply {
                text = HelpStatus.label(ticket.status)
                backgroundTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(
                        requireContext(),
                        HelpStatus.softColorOf(ticket.status)
                    )
                )
                setTextColor(
                    ContextCompat.getColor(requireContext(), HelpStatus.colorOf(ticket.status))
                )
            }
            item.findViewById<TextView>(R.id.tvTime).text =
                formatDueDate(ticket.createdAtMillis)
            item.findViewById<TextView>(R.id.tvTopic).text = ticket.topic
            item.findViewById<TextView>(R.id.tvDescription).text = ticket.description
            item.findViewById<TextView>(R.id.tvWith).text =
                if (isTeacher) "From: ${ticket.studentName}" else "To: ${ticket.teacherName}"

            item.setOnClickListener {
                (activity as? MainActivity)?.showTicketDetail(ticket)
            }

            contentContainer.addView(item)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        listener?.remove()
        listener = null
    }
}
