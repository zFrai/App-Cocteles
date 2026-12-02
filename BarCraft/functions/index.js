/**
 * Cloud Functions de BarCraft (#115): avisos push con la app cerrada.
 *
 * Al crearse un mensaje, un seguimiento o un comentario en Firestore, mandan un mensaje de datos por FCM
 * a los móviles de quien tiene que enterarse (tokens en users/{uid}/private/push). La app lo enseña con
 * sus canales (PushService.kt). Respetan los mismos ajustes que la app: avisos apagados, chats
 * silenciados o restringidos y apodos.
 *
 * Necesitan el plan Blaze de Firebase. Despliegue: ver FIREBASE_SETUP.md ("Avisos con la app cerrada").
 */
const { setGlobalOptions } = require("firebase-functions/v2");
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const logger = require("firebase-functions/logger");
const admin = require("firebase-admin");
const { messagePush, followPush, commentPush, DEAD_TOKEN_ERRORS } = require("./push");

admin.initializeApp();
const db = admin.firestore();

// Misma región que la base de datos de Firestore (FIREBASE_SETUP.md recomienda eur3 → europe-west1).
// Si tu Firestore está en otra ubicación, cambia esto antes de desplegar.
setGlobalOptions({ region: "europe-west1", maxInstances: 5 });

async function settingsOf(uid) {
  const snap = await db.doc(`users/${uid}/private/settings`).get();
  return snap.exists ? snap.data() : {};
}

async function nameOf(uid) {
  const snap = await db.doc(`users/${uid}`).get();
  return (snap.exists && snap.get("name")) || "";
}

/** Envía [data] a todos los móviles de data.recipient y borra los tokens que FCM da por muertos. */
async function send(data) {
  if (!data) return;
  const ref = db.doc(`users/${data.recipient}/private/push`);
  const snap = await ref.get();
  const tokens = (snap.exists && snap.get("tokens")) || [];
  if (tokens.length === 0) return;

  const res = await admin.messaging().sendEachForMulticast({
    tokens,
    data,
    android: {
      priority: data.kind === "message" ? "high" : "normal",
      // Si el móvil está apagado, un aviso de hace más de un día ya no interesa.
      ttl: 24 * 60 * 60 * 1000,
    },
  });

  const dead = [];
  res.responses.forEach((r, i) => {
    if (!r.success && DEAD_TOKEN_ERRORS.has(r.error && r.error.code)) dead.push(tokens[i]);
  });
  if (dead.length > 0) {
    await ref.update({ tokens: admin.firestore.FieldValue.arrayRemove(...dead) });
  }
  logger.info("push", { kind: data.kind, sent: res.successCount, failed: res.failureCount, removed: dead.length });
}

exports.onChatMessage = onDocumentCreated("chats/{roomId}/messages/{messageId}", async (event) => {
  const message = event.data && event.data.data();
  if (!message) return;
  const roomId = event.params.roomId;
  const roomSnap = await db.doc(`chats/${roomId}`).get();
  if (!roomSnap.exists) return;
  const room = roomSnap.data();
  const others = (room.participants || []).filter((uid) => uid !== message.senderId);
  await Promise.all(others.map(async (to) =>
    send(messagePush({ to, roomId, room, message, settings: await settingsOf(to) }))));
});

exports.onFollow = onDocumentCreated("follows/{followId}", async (event) => {
  const follow = event.data && event.data.data();
  if (!follow || !follow.followedId) return;
  const [settings, followerName] = await Promise.all([settingsOf(follow.followedId), nameOf(follow.followerId)]);
  await send(followPush({ follow, settings, followerName }));
});

exports.onComment = onDocumentCreated("posts/{postId}/comments/{commentId}", async (event) => {
  const comment = event.data && event.data.data();
  if (!comment) return;
  const postId = event.params.postId;
  const postSnap = await db.doc(`posts/${postId}`).get();
  if (!postSnap.exists) return;
  const post = postSnap.data();
  await send(commentPush({ postId, post, comment, settings: await settingsOf(post.authorId) }));
});
