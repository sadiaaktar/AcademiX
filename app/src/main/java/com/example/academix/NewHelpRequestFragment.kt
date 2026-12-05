package com.example.academix

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class NewHelpRequestFragment : Fragment() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private lateinit var etTopic: TextInputEditText
    private lateinit var etDescription: TextInputEditText
    private lateinit var teacherDropdown: MaterialAutoCompleteTextView
    private lateinit var btnSubmit: MaterialButton

    private val teachers = mutableListOf<Pair<String, String>>() // (uid, name)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_new_help_request, container, false)

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        etTopic = view.findViewById(R.id.etTopic)
        etDescription = view.findViewById(R.id.etDescription)
        teacherDropdown = view.findViewById(R.id.teacherDropdown)
        btnSubmit = view.findViewById(R.id.btnSubmit)

        view.findViewById<TextView>(R.id.tvBack).setOnClickListener {
            (activity as? MainActivity)?.selectTab(R.id.nav_home)
        }

        loadTeachers()

        btnSubmit.setOnClickListener {
            submit()
        }

        return view
    }

    private fun loadTeachers() {
        db.collection("users")
            .whereEqualTo("role", "Teacher")
            .get()
            .addOnSuccessListener { snapshot ->
                teachers.clear()
                val names = mutableListOf<String>()

                for (doc in snapshot.documents) {
                    val name = doc.getString("fullName") ?: "Teacher"
                    teachers.add(doc.id to name)
                    names.add(name)
                }

                teacherDropdown.setAdapter(
                    ArrayAdapter(
                        requireContext(),
                        android.R.layout.simple_list_item_1,
                        names
                    )
                )
            }
    }

    private fun submit() {
        val topic = etTopic.text.toString().trim()
        val description = etDescription.text.toString().trim()

        if (topic.isEmpty()) {
            etTopic.error = "Enter a topic"
            etTopic.requestFocus()
            return
        }

        if (description.isEmpty()) {
            etDescription.error = "Enter a description"
            etDescription.requestFocus()
            return
        }

        val selectedName = teacherDropdown.text.toString().trim()
        val teacher = teachers.firstOrNull { it.second == selectedName }

        if (teacher == null) {
            Toast.makeText(requireContext(), "Select a teacher", Toast.LENGTH_LONG).show()
            return
        }

        val uid = auth.currentUser?.uid ?: return

        btnSubmit.isEnabled = false

        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                val studentName = doc.getString("fullName") ?: "Student"

                val ticket = hashMapOf<String, Any>(
                    "studentUid" to uid,
                    "studentName" to studentName,
                    "teacherUid" to teacher.first,
                    "teacherName" to teacher.second,
                    "topic" to topic,
                    "description" to description,
                    "status" to HelpStatus.PENDING,
                    "createdAtMillis" to System.currentTimeMillis()
                )

                db.collection("help_requests").add(ticket)
                    .addOnSuccessListener {
                        btnSubmit.isEnabled = true
                        Toast.makeText(
                            requireContext(),
                            "Help request sent",
                            Toast.LENGTH_SHORT
                        ).show()
                        (activity as? MainActivity)?.selectTab(R.id.nav_home)
                    }
                    .addOnFailureListener { e ->
                        btnSubmit.isEnabled = true
                        Toast.makeText(
                            requireContext(),
                            "Failed: ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
            }
    }
}
