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

class NewConversationFragment : Fragment() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private lateinit var classmatesContainer: LinearLayout
    private lateinit var tvEmpty: TextView

    private var currentUid: String = ""
    private var intake: String = ""
    private var section: String = ""

    private var classmatesListener: ListenerRegistration? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_new_conversation, container, false)

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        classmatesContainer = view.findViewById(R.id.classmatesContainer)
        tvEmpty = view.findViewById(R.id.tvEmpty)

        view.findViewById<TextView>(R.id.tvBack).setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        loadCurrentUser()

        return view
    }

    private fun loadCurrentUser() {
        val uid = auth.currentUser?.uid ?: return
        currentUid = uid

        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                intake = doc.getString("intake") ?: ""
                section = doc.getString("section") ?: ""
                setupClassmatesListener()
            }
    }

    private fun setupClassmatesListener() {
        if (section.isBlank()) {
            showEmpty()
            return
        }

        classmatesListener = db.collection("users")
            .whereEqualTo("section", section)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val classmates = snapshot.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    val id = doc.id
                    val role = data["role"] as? String ?: ""
                    val intakeVal = data["intake"] as? String ?: ""
                    if (id == currentUid || role != "Student" || intakeVal != intake) return@mapNotNull null
                    Triple(id, data["fullName"] as? String ?: "Student", intakeVal)
                }.sortedBy { it.second.lowercase() }

                renderClassmates(classmates)
            }
    }

    private fun renderClassmates(classmates: List<Triple<String, String, String>>) {
        classmatesContainer.removeAllViews()

        if (classmates.isEmpty()) {
            showEmpty()
            return
        }
        tvEmpty.visibility = View.GONE

        for ((uid, name, intakeVal) in classmates) {
            val item = layoutInflater.inflate(R.layout.item_classmate, classmatesContainer, false)

            item.findViewById<TextView>(R.id.tvName).text = name
            item.findViewById<TextView>(R.id.tvSubtitle).text =
                "Intake $intakeVal · Section $section"
            item.findViewById<TextView>(R.id.tvAvatar).text =
                name.firstOrNull()?.toString()?.uppercase() ?: "S"

            item.setOnClickListener {
                (activity as? MainActivity)?.showChat(
                    conversationId = Conversation.directId(currentUid, uid),
                    title = name,
                    isSectionChat = false,
                    peerUid = uid,
                    peerName = name
                )
            }

            classmatesContainer.addView(item)
        }
    }

    private fun showEmpty() {
        tvEmpty.visibility = View.VISIBLE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        classmatesListener?.remove()
        classmatesListener = null
    }
}
