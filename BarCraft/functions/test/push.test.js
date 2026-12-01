const test = require("node:test");
const assert = require("node:assert");
const { messagePush, followPush, commentPush } = require("../push");

const room = { participants: ["a", "b"], names: { a: "Ana", b: "Bea" }, lastMessage: "Hola" };
const message = { senderId: "a", senderName: "Ana", text: "Hola" };

test("mensaje: avisa al otro con el nombre y el texto", () => {
  assert.deepStrictEqual(messagePush({ to: "b", roomId: "r1", room, message, settings: {} }),
    { recipient: "b", kind: "message", roomId: "r1", title: "Ana", preview: "Hola" });
});

test("mensaje: usa el apodo privado", () => {
  const p = messagePush({ to: "b", roomId: "r1", room, message, settings: { nicknames: { a: "Anita" } } });
  assert.strictEqual(p.title, "Anita");
});

test("mensaje: no avisa al que escribe, ni bloqueado, silenciado, restringido o apagado", () => {
  assert.strictEqual(messagePush({ to: "a", roomId: "r1", room, message, settings: {} }), null);
  assert.strictEqual(messagePush({ to: "b", roomId: "r1", room: { ...room, blockedBy: ["b"] }, message, settings: {} }), null);
  assert.strictEqual(messagePush({ to: "b", roomId: "r1", room, message, settings: { muted: ["a"] } }), null);
  assert.strictEqual(messagePush({ to: "b", roomId: "r1", room, message, settings: { restricted: ["a"] } }), null);
  assert.strictEqual(messagePush({ to: "b", roomId: "r1", room, message, settings: { notifyMessages: false } }), null);
});

test("seguidor: solicitud pendiente o seguidor nuevo", () => {
  const follow = { followerId: "a", followedId: "b", status: "pending" };
  assert.deepStrictEqual(followPush({ follow, settings: {}, followerName: "Ana" }),
    { recipient: "b", kind: "follow", followerId: "a", name: "Ana", pending: "1" });
  assert.strictEqual(followPush({ follow: { ...follow, status: "accepted" }, settings: {}, followerName: "Ana" }).pending, "0");
  assert.strictEqual(followPush({ follow, settings: { notifyFollowers: false }, followerName: "Ana" }), null);
});

test("comentario: al autor, salvo si comenta él", () => {
  const post = { authorId: "b", text: "Mi negroni" };
  assert.deepStrictEqual(commentPush({ postId: "p1", post, comment: { authorId: "a" }, settings: {} }),
    { recipient: "b", kind: "comment", postId: "p1", preview: "Mi negroni" });
  assert.strictEqual(commentPush({ postId: "p1", post, comment: { authorId: "b" }, settings: {} }), null);
  assert.strictEqual(commentPush({ postId: "p1", post, comment: { authorId: "a" }, settings: { notifyComments: false } }), null);
});
