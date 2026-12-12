package com.example.academix

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class HomeFragment : Fragment() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private lateinit var scrollHome: ScrollView
    private lateinit var tvGreeting: TextView
    private lateinit var tvName: TextView
    private lateinit var tvSubtitle: TextView
    private lateinit var tvAvatar: TextView
    private lateinit var coursesContainer: LinearLayout
    private lateinit var tvCoursesEmpty: TextView
    private lateinit var tvCoursesHeader: TextView
    private lateinit var todayClassesContainer: LinearLayout
    private lateinit var tvTodayEmpty: TextView
    private lateinit var tvTodayLabel: TextView
    private lateinit var badgeNotification: TextView
    private lateinit var cardMessages: View

    private var profileListener: ListenerRegistration? = null
    private var notificationListener: ListenerRegistration? = null
    private var currentRole: String = "Student"

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_home, container, false)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        scrollHome = view.findViewById(R.id.scrollHome)
        tvGreeting = view.findViewById(R.id.tvGreeting)
        tvName = view.findViewById(R.id.tvName)
        tvSubtitle = view.findViewById(R.id.tvSubtitle)
        tvAvatar = view.findViewById(R.id.tvAvatar)
        coursesContainer = view.findViewById(R.id.coursesContainer)
        tvCoursesEmpty = view.findViewById(R.id.tvCoursesEmpty)
        tvCoursesHeader = view.findViewById(R.id.tvCoursesHeader)
        todayClassesContainer = view.findViewById(R.id.todayClassesContainer)
        tvTodayEmpty = view.findViewById(R.id.tvTodayEmpty)
        tvTodayLabel = view.findViewById(R.id.tvTodayLabel)

        badgeNotification = view.findViewById(R.id.badgeNotification)

        view.findViewById<View>(R.id.ivNotification).setOnClickListener {
            (activity as? MainActivity)?.showNotifications()
        }

        setupQuickActions(view)
        loadUser()
        setupNotificationBadge()

        return view
    }

    private fun setupQuickActions(view: View) {
        view.findViewById<View>(R.id.cardNotice).setOnClickListener {
            openTab(R.id.nav_notice)
        }
        view.findViewById<View>(R.id.cardAssignment).setOnClickListener {
            openTab(R.id.nav_assignment)
        }
        view.findViewById<View>(R.id.cardRoutine).setOnClickListener {
            (activity as? MainActivity)?.showRoutine()
        }
        view.findViewById<View>(R.id.cardCourses).setOnClickListener {
            scrollHome.smoothScrollTo(0, tvCoursesHeader.top)
        }
        view.findViewById<View>(R.id.cardHelp).setOnClickListener {
            (activity as? MainActivity)?.showHelpRequests()
        }
        cardMessages = view.findViewById(R.id.cardMessages)
        cardMessages.setOnClickListener {
            (activity as? MainActivity)?.showMessages()
        }
    }

    private fun openTab(itemId: Int) {
        (activity as? MainActivity)?.selectTab(itemId)
    }

    private fun comingSoon(feature: String) {
        Toast.makeText(requireContext(), "$feature coming soon", Toast.LENGTH_SHORT).show()
    }

    private fun loadUser() {
        val uid = auth.currentUser?.uid ?: return

        profileListener = db.collection("users").document(uid)
            .addSnapshotListener { doc, error ->
                if (error != null || doc == null) return@addSnapshotListener
                currentRole = doc.getString("role") ?: "Student"
                updateHeader(doc)
                updateCourses(doc)
                renderTodayClasses()
            }
    }

    private fun updateHeader(doc: DocumentSnapshot) {
        val name = doc.getString("fullName") ?: "Student"
        val department = doc.getString("department") ?: "CSE"
        val intake = doc.getString("intake") ?: ""
        val section = doc.getString("section") ?: ""

        val firstName = name.split(" ").firstOrNull() ?: name

        tvName.text = name
        tvAvatar.text = firstName.firstOrNull()?.toString()?.uppercase() ?: "S"

        if (currentRole == "Teacher") {
            tvSubtitle.text = "Teacher"
            cardMessages.visibility = View.GONE
        } else {
            val parts = mutableListOf(department)
            if (intake.isNotBlank()) parts.add("Intake $intake")
            if (section.isNotBlank()) parts.add("Section $section")
            tvSubtitle.text = parts.joinToString(" · ")
            cardMessages.visibility = View.VISIBLE
        }
    }

    private fun updateCourses(doc: DocumentSnapshot) {
        // Teachers show the unique courses they teach (from their routine).
        // Students show the courses they selected at registration.
        val courseCodes: List<String> =
            if (currentRole == "Teacher") {
                RoutineCatalog.teacherCourseCodes()
            } else {
                (doc.get("courses") as? List<*> ?: emptyList<Any>()).map { it.toString() }
            }

        coursesContainer.removeAllViews()

        if (courseCodes.isEmpty()) {
            tvCoursesEmpty.visibility = View.VISIBLE
            return
        }

        tvCoursesEmpty.visibility = View.GONE

        for (code in courseCodes) {
            val title = CourseCatalog.titleOf(code)

            val item = layoutInflater.inflate(
                R.layout.item_course,
                coursesContainer,
                false
            )
            item.findViewById<TextView>(R.id.tvCourseCode).text = code
            item.findViewById<TextView>(R.id.tvCourseTitle).text = title
            coursesContainer.addView(item)
        }
    }

    private fun renderTodayClasses() {
        val today = RoutineCatalog.today()
        val schedule = RoutineCatalog.scheduleFor(today, currentRole)

        tvTodayLabel.text = RoutineCatalog.todayName()

        todayClassesContainer.removeAllViews()

        if (schedule.isEmpty()) {
            tvTodayEmpty.visibility = View.VISIBLE
            return
        }

        tvTodayEmpty.visibility = View.GONE

        for (entry in schedule) {
            val item = layoutInflater.inflate(
                R.layout.item_routine,
                todayClassesContainer,
                false
            )
            item.findViewById<TextView>(R.id.tvStartTime).text = entry.startTime
            item.findViewById<TextView>(R.id.tvEndTime).text = entry.endTime
            item.findViewById<TextView>(R.id.tvCourseCode).text = entry.courseCode
            item.findViewById<TextView>(R.id.tvCourseTitle).text =
                CourseCatalog.titleOf(entry.courseCode)
            item.findViewById<TextView>(R.id.tvFacultyRoom).text = entry.facultyRoomText()
            todayClassesContainer.addView(item)
        }
    }

    private fun setupNotificationBadge() {
        val uid = auth.currentUser?.uid ?: return
        notificationListener = db.collection("notifications")
            .whereEqualTo("recipientUid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val unread = snapshot.documents.count { it.getBoolean("read") != true }
                if (unread > 0) {
                    badgeNotification.visibility = View.VISIBLE
                    badgeNotification.text = if (unread > 99) "99+" else unread.toString()
                } else {
                    badgeNotification.visibility = View.GONE
                }
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        profileListener?.remove()
        profileListener = null
        notificationListener?.remove()
        notificationListener = null
    }
}
