# Firestore Rules

## Test project only

These rules allow verified users to create or update their own section membership. A user can choose a section, so this self-enrollment rule is only for a dedicated test Firebase project. Do not publish it to production.

To use these rules, open **Firebase Console > Firestore Database > Rules**, replace the editor contents with the rules below, and click **Publish**.

```text
rules_version = '2';

service cloud.firestore {
  match /databases/{database}/documents {

    function verifiedUser() {
      return request.auth != null
        && request.auth.token.email_verified == true;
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
      return verifiedUser()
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

    match /users/{userId} {
      allow read, create, update:
        if verifiedUser() && request.auth.uid == userId;
    }

    match /userDirectory/{userId} {
      allow read: if verifiedUser();

      allow create, update:
        if verifiedUser()
        && request.auth.uid == userId
        && request.resource.data.keys().hasAll(['fullName'])
        && request.resource.data.keys().hasOnly(['fullName'])
        && request.resource.data.fullName is string
        && request.resource.data.fullName.size() > 0
        && request.resource.data.fullName.size() <= 150;
    }

    match /sections/{sectionId}/members/{userId} {
      // TEST ONLY: allows a verified user to create/update their own membership.
      allow get: if verifiedUser()
        && (userId == request.auth.uid
          || isSectionMember(sectionId, request.auth.uid));
      allow list: if verifiedUser()
        && isSectionMember(sectionId, request.auth.uid);
      allow create, update: if verifiedUser()
        && userId == request.auth.uid
        && request.resource.data.keys().hasAll(['fullName', 'role'])
        && request.resource.data.keys().hasOnly(['fullName', 'role'])
        && request.resource.data.fullName is string
        && request.resource.data.fullName.size() > 0
        && request.resource.data.fullName.size() <= 150
        && request.resource.data.role in ['Student', 'Teacher', 'TA'];
      allow delete: if false;
    }

    match /sections/{sectionId}/messages/{messageId} {
      allow get, list: if verifiedUser()
        && isSectionMember(sectionId, request.auth.uid);
      allow create: if verifiedUser()
        && isSectionMember(sectionId, request.auth.uid)
        && request.resource.data.keys().hasAll(['senderId', 'text', 'sentAt'])
        && request.resource.data.keys().hasOnly(['senderId', 'text', 'sentAt'])
        && request.resource.data.senderId == request.auth.uid
        && request.resource.data.text is string
        && request.resource.data.text.size() > 0
        && request.resource.data.text.size() <= 2000
        && request.resource.data.sentAt == request.time;
      allow update, delete: if false;
    }

    match /conversations/{conversationId} {
      allow get: if canAccessConversation(conversationId);
      allow list: if verifiedUser()
        && request.auth.uid in resource.data.participantIds;

      allow create: if verifiedUser()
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
          && request.resource.data.keys().hasAll(['senderId', 'text', 'sentAt'])
          && request.resource.data.keys().hasOnly(['senderId', 'text', 'sentAt'])
          && request.resource.data.senderId == request.auth.uid
          && request.resource.data.text is string
          && request.resource.data.text.size() > 0
          && request.resource.data.text.size() <= 2000
          && request.resource.data.sentAt == request.time;
        allow update, delete: if false;
      }
    }
  }
}
```
