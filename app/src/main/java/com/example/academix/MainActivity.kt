package com.example.academix

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth

class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var bottomNav: BottomNavigationView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        auth = FirebaseAuth.getInstance()

        bottomNav = findViewById(R.id.bottomNav)

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> replaceFragment(HomeFragment())
                R.id.nav_notice -> replaceFragment(NoticeFragment())
                R.id.nav_assignment -> replaceFragment(AssignmentFragment())
                R.id.nav_profile -> replaceFragment(ProfileFragment())
                else -> return@setOnItemSelectedListener false
            }
            true
        }

        if (savedInstanceState == null) {
            bottomNav.selectedItemId = R.id.nav_home
        }

        // Device back button: go back to Home instead of exiting the app.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    supportFragmentManager.backStackEntryCount > 0 -> {
                        supportFragmentManager.popBackStack()
                    }
                    bottomNav.selectedItemId != R.id.nav_home -> {
                        bottomNav.selectedItemId = R.id.nav_home
                    }
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    fun selectTab(itemId: Int) {
        bottomNav.selectedItemId = itemId
    }

    fun showRoutine() {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, RoutineFragment())
            .addToBackStack(null)
            .commit()
    }

    fun showTeacherNotices(teacherUid: String, teacherName: String) {
        supportFragmentManager.beginTransaction()
            .replace(
                R.id.fragmentContainer,
                TeacherNoticesFragment.newInstance(teacherUid, teacherName)
            )
            .addToBackStack(null)
            .commit()
    }

    fun showPostNotice() {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, PostNoticeFragment())
            .addToBackStack(null)
            .commit()
    }

    fun showEditNotice(notice: Notice) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, PostNoticeFragment.editInstance(notice))
            .addToBackStack(null)
            .commit()
    }

    fun showCreateAssignment() {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, CreateAssignmentFragment())
            .addToBackStack(null)
            .commit()
    }

    fun showSubmissions(assignment: Assignment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, SubmissionsFragment.newInstance(assignment))
            .addToBackStack(null)
            .commit()
    }

    fun showAssignmentDetail(assignment: Assignment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, AssignmentDetailFragment.newInstance(assignment))
            .addToBackStack(null)
            .commit()
    }

    fun showEditAssignment(assignment: Assignment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, CreateAssignmentFragment.editInstance(assignment))
            .addToBackStack(null)
            .commit()
    }

    fun showHelpRequests() {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, HelpRequestFragment())
            .addToBackStack(null)
            .commit()
    }

    fun showNewHelpRequest() {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, NewHelpRequestFragment())
            .addToBackStack(null)
            .commit()
    }

    fun showTicketDetail(ticket: HelpRequest) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, TicketDetailFragment.newInstance(ticket))
            .addToBackStack(null)
            .commit()
    }

    fun showMessages() {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, MessagesFragment())
            .addToBackStack(null)
            .commit()
    }

    fun showNewConversation() {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, NewConversationFragment())
            .addToBackStack(null)
            .commit()
    }

    fun showChat(
        conversationId: String,
        title: String,
        isSectionChat: Boolean,
        peerUid: String = "",
        peerName: String = "",
        sectionId: String = "",
        sectionTitle: String = ""
    ) {
        supportFragmentManager.beginTransaction()
            .replace(
                R.id.fragmentContainer,
                ChatFragment.newInstance(
                    conversationId,
                    title,
                    isSectionChat,
                    peerUid,
                    peerName,
                    sectionId,
                    sectionTitle
                )
            )
            .addToBackStack(null)
            .commit()
    }

    private fun replaceFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }
}
