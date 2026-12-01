/**
 * Lógica pura de los avisos (#115): quién recibe qué. Sin Firebase, para poder probarla con `npm test`.
 * Los campos de los datos deben coincidir con PushPayload.kt de la app.
 */

const MAX_TEXT = 200;

const clip = (s) => String(s || "").slice(0, MAX_TEXT);

/** Ajustes privados de una persona (users/{uid}/private/settings). Por defecto, todo activado. */
function prefs(settings) {
  const s = settings || {};
  return {
    messages: s.notifyMessages !== false,
    followers: s.notifyFollowers !== false,
    comments: s.notifyComments !== false,
    muted: Array.isArray(s.muted) ? s.muted : [],
    restricted: Array.isArray(s.restricted) ? s.restricted : [],
    nicknames: s.nicknames && typeof s.nicknames === "object" ? s.nicknames : {},
  };
}

/**
 * Aviso de mensaje nuevo para [to], o null si no hay que avisar: es mío, el chat está bloqueado,
 * tengo los mensajes apagados o la otra persona está silenciada o restringida.
 */
function messagePush({ to, roomId, room, message, settings }) {
  const senderId = message.senderId;
  if (!to || to === senderId) return null;
  if (Array.isArray(room.blockedBy) && room.blockedBy.length > 0) return null;
  const p = prefs(settings);
  if (!p.messages || p.muted.includes(senderId) || p.restricted.includes(senderId)) return null;
  const names = room.names || {};
  const title = p.nicknames[senderId] || message.senderName || names[senderId] || "";
  return {
    recipient: to,
    kind: "message",
    roomId,
    title: clip(title),
    preview: clip(room.lastMessage || message.text),
  };
}

/** Aviso de nuevo seguidor o solicitud para quien es seguido. */
function followPush({ follow, settings, followerName }) {
  const to = follow.followedId;
  if (!to || to === follow.followerId) return null;
  if (!prefs(settings).followers) return null;
  return {
    recipient: to,
    kind: "follow",
    followerId: follow.followerId,
    name: clip(followerName),
    pending: follow.status === "accepted" ? "0" : "1",
  };
}

/** Aviso de comentario nuevo para el autor de la publicación (no si comenta él mismo). */
function commentPush({ postId, post, comment, settings }) {
  const to = post.authorId;
  if (!to || to === comment.authorId) return null;
  if (!prefs(settings).comments) return null;
  return {
    recipient: to,
    kind: "comment",
    postId,
    preview: clip(post.text || post.cocktailName),
  };
}

/** Errores de FCM que significan "este token ya no sirve": se borra de la cuenta. */
const DEAD_TOKEN_ERRORS = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
  "messaging/invalid-argument",
]);

module.exports = { prefs, messagePush, followPush, commentPush, DEAD_TOKEN_ERRORS };
