# AcademiX

A native Android campus communication and workflow platform built for *BUBT CSE* students and teachers. Powered by *Firebase* (Authentication + Firestore).

## ✨ Features

### Authentication
- Role-based registration & login (Student / TA / Teacher)
- Strict university email validation per role
- Email verification before login
- Auto-login session persistence

### Dashboard (Home)
- Personalized greeting + avatar
- Quick access grid (Notice, Assignment, Routine, Courses, Help, Messages)
- Notification bell with *unread badge*
- Today's classes + My courses

### Class Routine
- Student and teacher role-based routine with day-wise tabs

### Notice Board
- Teacher can post / edit / delete notices
- Category + section filter
- Photo / PDF attachment (Base64 — no Firebase Storage)

### Assignments
- Section-scoped, due date picker, course selector
- Question PDF upload
- Student PDF submission with "Your Work" status
- Late submission + resubmit support

### Help Request Tickets
- Student creates ticket → Teacher accepts / rejects / resolves
- Real-time chat inside the ticket

### Direct Messaging
- Student ↔ student (same intake + section)
- Section group chat
- Real-time chat with image sending
- Message edit / delete (with confirmation) / copy
- Delivery ticks (✓ sent / ✓✓ delivered / blue ✓✓ seen) + message time
- Per-chat mute setting

### In-app Notifications
- Bell badge (unread count) + notification list screen
- Triggered by notice, assignment, help request and chat events

### Push Notifications (FCM)
- Firebase Cloud Messaging client (receive)
- Cloud Functions backend (requires Blaze plan)

## 🛠 Tech Stack
- *Language:* Kotlin
- *UI:* XML + Material 3
- *Backend:* Firebase Authentication + Firestore
- *Messaging:* Firebase Cloud Messaging (FCM) + Cloud Functions
- *Attachments:* Base64 in Firestore (no Firebase Storage)

## 👥 Roles & Email Formats
| Role | Email format |
|------|-------------|
| Student | 11-digit@cse.bubt.edu.bd |
| TA | 11-digit@cse.bubt.edu.bd |
| Teacher | @bubt.edu.bd |

## 🚀 Setup
1. Clone the repository.
2. Open the project in *Android Studio*.
3. Make sure app/google-services.json is present (Firebase project academix-b11b2).
4. Publish the *Firestore security rules* in Firebase Console.
5. Build and run on an emulator/device.

## 🔐 Firestore Rules
Collections used: users, notices, assignments, help_requests, conversations, notifications, courses (plus sub-collections). Publish the rules from the Firebase Console → Firestore → Rules.

## 🏗 Build
$env:JAVA_HOME = "D:\ProgramFiles\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleDebug --console=plain

## 🧪 Testing
64 unit tests:
.\gradlew.bat :app:testDebugUnitTest

## ⚠️ Known Limitations
- Attachments are stored as *Base64* in Firestore (~700 KB limit), since Firebase Storage is not enabled.
- *Push notification* backend (Cloud Functions) requires the *Blaze plan* (billing card)