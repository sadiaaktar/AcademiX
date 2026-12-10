# AcademiX – Campus Communication & Workflow Platform

AcademiX is a native Android application designed to make academic communication and everyday university activities easier for students, teachers, and teaching assistants (TAs).

The idea behind AcademiX is simple: bring important academic information, course-related activities, and campus communication together in one place. Instead of relying on different platforms for notices, class routines, assignments, and communication, AcademiX aims to provide a more organized and convenient experience through a single mobile application.

The project is being developed as part of our university coursework using Kotlin, XML layouts, and Firebase services.

## Project Overview

- **Project Name:** AcademiX
- **Project Type:** Native Android Application
- **Programming Language:** Kotlin
- **UI Design:** XML Layouts
- **Database:** Firebase Cloud Firestore
- **Authentication:** Firebase Authentication
- **Platform:** Android

## Main Objectives

The main goal of AcademiX is to improve communication and simplify academic activities within a university environment.

The project aims to:

- Provide secure registration and login for university users.
- Maintain student profiles and academic information.
- Organize students into academic groups and course groups.
- Make academic notices and class schedule updates easier to access.
- Support communication between students and other authorized academic users.
- Provide a place for assignment distribution and submission.
- Allow students to submit academic help requests and follow their progress.
- Keep academic information organized and accessible from a mobile device.

## Features

### Implemented So Far

**1. User Registration**
- Registration form for collecting user and academic information.
- Input validation before account creation.
- Firebase Authentication integration.
- Email verification support.
- Temporary storage of registration information using SharedPreferences.

**2. User Login**
- Login using email and password.
- University email validation in release builds; debug builds accept any valid email address for testing.
- Email verification check.
- Password reset email support.
- Firestore profile creation during the login flow.

**3. Home Dashboard**
- Dashboard layout with quick-access cards.
- Display of the logged-in user's profile information.
- Course information displayed from the user's Firestore profile.
- Today's class routine displayed from locally defined schedule data.
- Navigation to the available application sections.

**4. Profile**
- Display of user information, including name, email, student ID, and academic details.
- Logout functionality using Firebase Authentication.

**5. Basic Academic Screens**
- Notice screen layout.
- Assignment screen layout.
- Class routine screen with selectable days.
- Course cards and routine cards.

**6. Messaging**
- Section group chat and one-to-one messages for approved members.
- Messages are stored in Firestore and displayed with real-time listeners.
- The app checks membership documents before opening a section chat or starting a direct chat.

### Features Planned for Further Development

- Role-based access for students, teachers, and TAs.
- Academic group and course management.
- Firebase-backed notice publishing and viewing.
- Assignment creation, file upload, and submission management.
- Academic help requests and ticket status tracking.
- Push notifications for important academic updates.
- Improved security rules, testing, and final application polishing.

*Note: Some screens are currently at the UI or navigation stage. The planned features will be implemented and tested as development continues.*

### Messaging setup in Firebase

Messaging uses these Firestore paths:

```text
sections/{sectionId}/members/{userId}
sections/{sectionId}/messages/{messageId}
conversations/{conversationId}
conversations/{conversationId}/messages/{messageId}
```

`sectionId` is generated from the user's department, intake, and section by trimming and lowercasing each value, replacing runs of non-alphanumeric characters with `-`, then joining the values with `-`. For example, CSE / 45 / 2 becomes `cse-45-2`.

Membership documents live at `sections/{sectionId}/members/{userId}`. Use the user's Firebase Authentication UID as `{userId}`. Each document contains:

```json
{
  "fullName": "Member name",
  "role": "Student"
}
```

In debug builds, the app automatically creates a user's membership in the section from their profile, both after first login and when opening Messages. This is for testing only: registration fields are user-provided and do not prove that the person belongs to that section. Release builds do not self-enroll. For real users, an administrator or trusted backend must approve membership.

Message documents store the sender's Authentication UID rather than a user-supplied display name. The chat screen resolves names from section member documents.

#### Firestore security rules for messaging

Merge the following match blocks into the existing `service cloud.firestore { ... }` rules in Firebase Console under **Firestore Database → Rules**. Do not replace existing rules with only these blocks: that could disable access to the app's existing user, notice, assignment, and submission data. Keep any existing rules for those collections and ensure there is no broader overlapping rule that grants untrusted users access to the messaging paths.

```text
function signedIn() {
  return request.auth != null;
}

function isSectionMember(sectionId, userId) {
  return exists(
    /databases/$(database)/documents/sections/$(sectionId)/members/$(userId)
  );
}

function canAccessConversation(conversationId) {
  let chat = get(
    /databases/$(database)/documents/conversations/$(conversationId)
  );
  return signedIn()
    && chat.data.participantIds is list
    && request.auth.uid in chat.data.participantIds
    && isSectionMember(chat.data.sectionId, request.auth.uid);
}

function validConversationUpdate() {
  let changed = request.resource.data.diff(resource.data).affectedKeys();
  return changed.hasOnly(['lastMessage', 'lastMessageAt'])
    && (!changed.hasAny(['lastMessage', 'lastMessageAt'])
      || (
        request.resource.data.lastMessage is string
        && request.resource.data.lastMessage.size() > 0
        && request.resource.data.lastMessage.size() <= 2000
        && request.resource.data.lastMessageAt == request.time
      ));
}

match /sections/{sectionId}/members/{userId} {
  allow get, list: if signedIn()
    && isSectionMember(sectionId, request.auth.uid);
  allow create, update, delete: if false;
}

match /sections/{sectionId}/messages/{messageId} {
  allow get, list: if signedIn()
    && isSectionMember(sectionId, request.auth.uid);
  allow create: if signedIn()
    && isSectionMember(sectionId, request.auth.uid)
    && request.resource.data.keys().hasAll(
      ['senderId', 'text', 'sentAt']
    )
    && request.resource.data.keys().hasOnly(
      ['senderId', 'text', 'sentAt']
    )
    && request.resource.data.senderId == request.auth.uid
    && request.resource.data.text is string
    && request.resource.data.text.size() > 0
    && request.resource.data.text.size() <= 2000
    && request.resource.data.sentAt == request.time;
  allow update, delete: if false;
}

match /conversations/{conversationId} {
  allow get, list: if canAccessConversation(conversationId);

  allow create: if signedIn()
    && request.resource.data.keys().hasAll(
      ['type', 'sectionId', 'participantIds']
    )
    && request.resource.data.keys().hasOnly(
      ['type', 'sectionId', 'participantIds']
    )
    && request.resource.data.type == 'direct'
    && request.resource.data.sectionId is string
    && request.resource.data.participantIds is list
    && request.resource.data.participantIds.size() == 2
    && request.auth.uid in request.resource.data.participantIds
    && request.resource.data.participantIds[0]
      != request.resource.data.participantIds[1]
    && isSectionMember(
      request.resource.data.sectionId,
      request.resource.data.participantIds[0]
    )
    && isSectionMember(
      request.resource.data.sectionId,
      request.resource.data.participantIds[1]
    );

  allow update: if canAccessConversation(conversationId)
    && request.resource.data.participantIds == resource.data.participantIds
    && request.resource.data.sectionId == resource.data.sectionId
    && request.resource.data.type == 'direct'
    && validConversationUpdate();
  allow delete: if false;

  match /messages/{messageId} {
    allow get, list: if canAccessConversation(conversationId);
    allow create: if canAccessConversation(conversationId)
      && request.resource.data.keys().hasAll(
        ['senderId', 'text', 'sentAt']
      )
      && request.resource.data.keys().hasOnly(
        ['senderId', 'text', 'sentAt']
      )
      && request.resource.data.senderId == request.auth.uid
      && request.resource.data.text is string
      && request.resource.data.text.size() > 0
      && request.resource.data.text.size() <= 2000
      && request.resource.data.sentAt == request.time;
    allow update, delete: if false;
  }
}
```

These rules intentionally prevent the Android app from changing membership. Firestore Console/admin operations bypass client rules, so an administrator can maintain the roster. Test the rules with two approved test users and a third non-member: approved users should read/send in their section and in direct chats with another member; the non-member should be denied. Rules for existing app collections must remain in place.

The direct-message list query filters by both participant and section. Firestore may prompt you to create the required composite index; if it does, use the index-creation link shown in the Firebase error.

#### Temporary debug self-enrollment (test Firebase project only)

The production membership rule above denies client writes. To let debug builds create test memberships automatically, replace only the `/sections/{sectionId}/members/{userId}` match block in a separate test project's Rules with:

```text
match /sections/{sectionId}/members/{userId} {
  allow get: if signedIn()
    && (userId == request.auth.uid
      || isSectionMember(sectionId, request.auth.uid));
  allow list: if signedIn()
    && isSectionMember(sectionId, request.auth.uid);
  allow create, update: if signedIn()
    && userId == request.auth.uid
    && request.resource.data.keys().hasAll(['fullName', 'role'])
    && request.resource.data.keys().hasOnly(['fullName', 'role'])
    && request.resource.data.fullName is string
    && request.resource.data.fullName.size() > 0
    && request.resource.data.fullName.size() <= 150
    && request.resource.data.role in ['Student', 'Teacher', 'TA'];
  allow delete: if false;
}
```

This permits a signed-in user to self-join any section, so it must never be published to a production Firebase project. Firestore Rules cannot tell whether a request came from a debug APK; use a separate Firebase project for this test rule.

## Technology Stack

| Technology | Purpose |
|---|---|
| Kotlin | Application logic and event handling |
| XML | Designing Android screens |
| Android Studio | Development environment |
| Firebase Authentication | Account creation, login, and email verification |
| Cloud Firestore | Storing user profiles and future academic data |
| Material Components | UI components and visual styling |
| AndroidX | Android application and UI support libraries |

## Project Structure

The project is organized into Kotlin source files and XML resources.

```text
AcademiX/
├── app/
│   ├── src/
│   │   └── main/
│   │       ├── java/com/example/academix/
│   │       │   ├── LoginActivity.kt
│   │       │   ├── RegisterActivity.kt
│   │       │   ├── MainActivity.kt
│   │       │   ├── HomeFragment.kt
│   │       │   ├── NoticeFragment.kt
│   │       │   ├── AssignmentFragment.kt
│   │       │   ├── ProfileFragment.kt
│   │       │   ├── RoutineFragment.kt
│   │       │   ├── Course.kt
│   │       │   ├── CourseCatalog.kt
│   │       │   └── RoutineCatalog.kt
│   │       ├── res/
│   │       │   ├── layout/
│   │       │   ├── drawable/
│   │       │   ├── menu/
│   │       │   └── values/
│   │       └── AndroidManifest.xml
│   └── build.gradle.kts
├── build.gradle.kts
└── README.md
```

The structure above highlights the main files and folders. Additional Android resource and project configuration files may also be present.

## How the Application Works

The current application flow is:

1. A user opens AcademiX and reaches the login screen.
2. A new user can open the registration screen and provide the required information.
3. Firebase Authentication creates the account and sends an email verification message.
4. The user verifies their email and returns to the application to log in.
5. The application checks the authentication and email verification status.
6. The application creates or loads the user's Firestore profile as appropriate.
7. After successful login, the user can access the dashboard and available screens.

## Getting Started

To open and run AcademiX on your computer:

1. Install Android Studio.
2. Clone the repository or open the project folder in Android Studio.
3. Allow Android Studio to sync the Gradle dependencies.
4. Connect the application to the appropriate Firebase project.
5. Make sure Firebase Authentication and Cloud Firestore are configured.
6. Ensure the required Android SDK version is installed.
7. Run the application on an Android emulator or a compatible physical device.

### Firebase Configuration

The application uses Firebase services, so a valid Firebase Android configuration is required.

- Register the Android application in Firebase using the package name `com.example.academix`.
- Place the appropriate `google-services.json` file inside the `app/` directory.
- Enable Email/Password authentication in Firebase Authentication.
- Configure Cloud Firestore and publish suitable security rules before testing database operations.

**Security note:** Never commit passwords, private keys, service-account credentials, or other sensitive secrets to a public repository. Review the repository contents before pushing changes to GitHub.

## Current Development Status

AcademiX is under active development. The registration and login flow, Firebase integration, dashboard structure, profile screen, and basic academic screens have been developed.

The next stage focuses on improving role management, connecting more screens to Firestore, and implementing the remaining communication and academic workflow features.

The goal is to build the application incrementally, testing each feature before moving on to the next one.

## Future Goal

The long-term goal is to make AcademiX a practical campus companion where students can access academic information, communicate with classmates, follow important notices, manage assignments, and request academic assistance from one organized platform.

---

**AcademiX — Bringing academic communication and campus activities together in one place.**