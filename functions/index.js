const {onDocumentCreated, onDocumentUpdated} = require("firebase-functions/v2/firestore");
const {initializeApp} = require("firebase-admin/app");
const {getFirestore} = require("firebase-admin/firestore");
const {getMessaging} = require("firebase-admin/messaging");

initializeApp();
const db = getFirestore();

async function studentIdsForSection(section) {
  const snapshot = await db.collection("users").where("role", "==", "Student").get();
  return snapshot.docs.filter((doc) => {
    const user = doc.data();
    const sectionMatches = !section || section === "All" || user.section === section;
    return sectionMatches;
  }).map((doc) => doc.id);
}

async function sendToUsers(userIds, type, title, body) {
  const ids = [...new Set(userIds.filter(Boolean))];
  if (!ids.length) return;
  const tokenDocs = (await Promise.all(ids.map((uid) =>
    db.collection("users").doc(uid).collection("fcmTokens").get()
  ))).flatMap((snapshot) => snapshot.docs);
  const tokenMap = new Map();
  for (const doc of tokenDocs) {
    const token = doc.get("token");
    if (typeof token === "string" && token) tokenMap.set(token, doc.ref);
  }
  const tokens = [...tokenMap.keys()];
  for (let offset = 0; offset < tokens.length; offset += 500) {
    const batch = tokens.slice(offset, offset + 500);
    const result = await getMessaging().sendEachForMulticast({
      tokens: batch,
      data: {type, title: title.slice(0, 150), body: body.slice(0, 500)},
      android: {priority: "high"},
    });
    const expired = [];
    result.responses.forEach((response, index) => {
      const code = response.error?.code;
      if (code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-registration-token") {
        expired.push(tokenMap.get(batch[index]).delete());
      }
    });
    await Promise.all(expired);
  }
}

async function excludeMutedUsers(userIds, conversationId) {
  const ids = [...new Set(userIds.filter(Boolean))];
  const settings = await Promise.all(ids.map((uid) =>
    db.collection("users").doc(uid).collection("chatSettings")
        .doc(conversationId).get()
  ));
  return ids.filter((uid, index) => settings[index].get("muted") !== true);
}

exports.notifyNewNotice = onDocumentCreated("notices/{noticeId}", async (event) => {
  const notice = event.data?.data();
  if (!notice) return;
  const ids = await studentIdsForSection(notice.section);
  await sendToUsers(ids, "notice", "New notice", String(notice.title || "A teacher posted a notice"));
});

exports.notifyNewAssignment = onDocumentCreated("assignments/{assignmentId}", async (event) => {
  const assignment = event.data?.data();
  if (!assignment) return;
  const ids = await studentIdsForSection(assignment.section);
  await sendToUsers(ids, "assignment", "New assignment", String(assignment.title || "A teacher posted an assignment"));
});

exports.notifyHelpStatus = onDocumentUpdated("help_requests/{ticketId}", async (event) => {
  const before = event.data?.before.data();
  const after = event.data?.after.data();
  if (!before || !after || before.status === after.status ||
      !["ACCEPTED", "REJECTED", "RESOLVED"].includes(after.status)) return;
  const labels = {ACCEPTED: "accepted", REJECTED: "rejected", RESOLVED: "resolved"};
  await sendToUsers([after.studentUid], "help_request", "Help request updated",
      `Your request “${after.topic || "Help request"}” was ${labels[after.status]}.`);
});

exports.notifyHelpMessage = onDocumentCreated(
    "help_requests/{ticketId}/messages/{messageId}", async (event) => {
      const message = event.data?.data();
      if (!message) return;
      const ticket = await db.collection("help_requests").doc(event.params.ticketId).get();
      if (!ticket.exists) return;
      const {studentUid, teacherUid, topic} = ticket.data();
      if (![studentUid, teacherUid].includes(message.senderUid)) return;
      const recipient = message.senderUid === studentUid ? teacherUid : studentUid;
      await sendToUsers([recipient], "help_message", `Message about ${topic || "help request"}`,
          String(message.text || "New message"));
    });

exports.notifyChatMessage = onDocumentCreated(
    "conversations/{conversationId}/messages/{messageId}", async (event) => {
      const message = event.data?.data();
      if (!message) return;
      const conversation = await db.collection("conversations").doc(event.params.conversationId).get();
      if (!conversation.exists) return;
      const chat = conversation.data();
      let ids;
      if (chat.type === "section") {
        const members = await db.collection("users").where("role", "==", "Student").get();
        ids = members.docs.filter((doc) =>
          `section_${doc.get("intake")}_${doc.get("section")}` === chat.sectionId
        ).map((doc) => doc.id);
      } else if (chat.type === "direct") {
        ids = Array.isArray(chat.participantIds) ? chat.participantIds : [];
        if (!ids.includes(message.senderUid)) return;
      } else return;
      const body = message.text || (message.imageBase64 ? "Photo" : "New message");
      const recipients = await excludeMutedUsers(
          ids.filter((uid) => uid !== message.senderUid), event.params.conversationId);
      await sendToUsers(recipients, "chat",
          chat.type === "section" ? (chat.sectionTitle || "Section group") :
            (message.senderName || "New message"), String(body));
    });
