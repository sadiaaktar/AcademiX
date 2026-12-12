# Push notifications

The Android app stores each signed-in device's FCM token at
`users/{uid}/fcmTokens/{sha256(token)}`. Cloud Functions send data-only FCM messages
when a notice, assignment, help-request message, or chat message is created, or
when a help request changes to ACCEPTED, REJECTED, or RESOLVED.

Before deployment, enable Cloud Messaging and Cloud Functions in the Firebase
project used by `app/google-services.json`. In Firebase CLI, select that project
and deploy the `functions` source from the repository root. Cloud Functions
require the appropriate Firebase billing plan.

Firestore security rules must allow a signed-in user to create, update, and
delete only their own `users/{uid}/fcmTokens/{tokenId}` documents. Other users
must not be able to read these token documents. The Admin SDK used by the
functions reads them with server privileges. Keep any existing Firestore rules
for notices, assignments, help requests, conversations, and user profiles.

Chat mute settings are stored at `users/{uid}/chatSettings/{conversationId}`.
Rules must let a user read and write only their own settings documents. The
chat-message function checks these settings before sending a push notification.

The app requests notification permission on Android 13 and newer. A user who
denies that permission will not see system notifications.
