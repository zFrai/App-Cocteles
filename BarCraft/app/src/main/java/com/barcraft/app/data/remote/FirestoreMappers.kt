package com.barcraft.app.data.remote

import com.barcraft.app.R
import com.barcraft.app.model.ChatMessage
import com.barcraft.app.model.ChatRoom
import com.barcraft.app.model.Comment
import com.barcraft.app.model.Follow
import com.barcraft.app.model.Friendship
import com.barcraft.app.model.MessageType
import com.barcraft.app.model.NotificationPrefs
import com.barcraft.app.model.PrivateSettings
import com.barcraft.app.model.Post
import com.barcraft.app.model.ProfileLinks
import com.barcraft.app.model.Report
import com.barcraft.app.model.ReportTarget
import com.barcraft.app.model.ReportReason
import com.barcraft.app.model.ReportStatus
import com.barcraft.app.model.RecipeVisibility
import com.barcraft.app.model.Role
import com.barcraft.app.model.SavedPost
import com.barcraft.app.model.SharedIngredient
import com.barcraft.app.model.SharedRecipe
import com.barcraft.app.model.UserProfile
import com.barcraft.app.utils.Txt
import com.google.firebase.firestore.DocumentSnapshot

// Conversión manual documento -> modelo. Evita depender de constructores vacíos.

private fun DocumentSnapshot.millis(field: String): Long =
    getTimestamp(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
        ?: System.currentTimeMillis()

@Suppress("UNCHECKED_CAST")
private fun DocumentSnapshot.stringList(field: String): List<String> =
    (get(field) as? List<*>)?.filterIsInstance<String>() ?: emptyList()

@Suppress("UNCHECKED_CAST")
private fun DocumentSnapshot.stringMap(field: String): Map<String, String> =
    (get(field) as? Map<*, *>)
        ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
        ?.toMap() ?: emptyMap()

fun DocumentSnapshot.toUserProfile(): UserProfile? {
    if (!exists()) return null
    return UserProfile(
        uid = id,
        name = getString("name").orEmpty().ifBlank { Txt.get(R.string.user_no_name) },
        email = getString("email").orEmpty(),
        role = Role.from(getString("role")),
        banned = getBoolean("banned") ?: false,
        bio = getString("bio").orEmpty(),
        createdAt = millis("createdAt"),
        tag = getString("tag").orEmpty(),
        links = ProfileLinks.fromMap(stringMap("links")),
        privateAccount = getBoolean("privateAccount") ?: false,
        photoId = getString("photoId").orEmpty()
    )
}

fun DocumentSnapshot.toChatRoom(): ChatRoom = ChatRoom(
    id = id,
    participants = stringList("participants"),
    names = stringMap("names"),
    lastMessage = getString("lastMessage").orEmpty(),
    lastSenderId = getString("lastSenderId").orEmpty(),
    updatedAt = millis("updatedAt"),
    blockedBy = stringList("blockedBy")
)

fun DocumentSnapshot.toChatMessage(): ChatMessage = ChatMessage(
    id = id,
    senderId = getString("senderId").orEmpty(),
    senderName = getString("senderName").orEmpty(),
    type = MessageType.from(getString("type")),
    text = getString("text").orEmpty(),
    mediaId = getString("mediaId").orEmpty(),
    gifUrl = getString("gifUrl").orEmpty(),
    durationMs = getLong("durationMs") ?: 0L,
    reactions = stringMap("reactions"),
    recipe = (get("recipe") as? Map<*, *>)?.let { sharedRecipeFrom(getString("recipeId").orEmpty(), it) },
    createdAt = millis("createdAt")
)

fun DocumentSnapshot.toFollow(): Follow = Follow(
    id = id,
    followerId = getString("followerId").orEmpty(),
    followedId = getString("followedId").orEmpty(),
    accepted = getString("status") == "accepted",
    createdAt = millis("createdAt")
)

fun DocumentSnapshot.toFriendship(): Friendship = Friendship(
    id = id,
    users = stringList("users"),
    names = stringMap("names"),
    requesterId = getString("requesterId").orEmpty(),
    accepted = getString("status") == "accepted",
    createdAt = millis("createdAt")
)

fun DocumentSnapshot.toPrivateSettings(): PrivateSettings =
    if (!exists()) PrivateSettings()
    else PrivateSettings(
        favorites = stringList("favorites"),
        blocked = stringList("blocked"),
        followsMigrated = getBoolean("followsMigrated") ?: false,
        muted = stringList("muted"),
        restricted = stringList("restricted"),
        nicknames = stringMap("nicknames"),
        notifications = NotificationPrefs(
            comments = getBoolean(NotificationPrefs.COMMENTS) ?: true,
            messages = getBoolean(NotificationPrefs.MESSAGES) ?: true,
            followers = getBoolean(NotificationPrefs.FOLLOWERS) ?: true
        )
    )

fun DocumentSnapshot.toPost(): Post = Post(
    id = id,
    authorId = getString("authorId").orEmpty(),
    authorName = getString("authorName").orEmpty(),
    authorRole = Role.from(getString("authorRole")),
    authorTag = getString("authorTag").orEmpty(),
    text = getString("text").orEmpty(),
    imageUrl = getString("imageUrl").orEmpty(),
    mediaId = getString("mediaId").orEmpty(),
    cocktailName = getString("cocktailName").orEmpty(),
    cocktailSummary = getString("cocktailSummary").orEmpty(),
    likes = stringList("likes"),
    commentCount = (getLong("commentCount") ?: 0L).toInt().coerceAtLeast(0),
    createdAt = millis("createdAt"),
    editedAt = getTimestamp("editedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time ?: 0L
)

fun DocumentSnapshot.toSavedPost(): SavedPost = SavedPost(
    postId = id,
    savedAt = millis("savedAt"),
    seenEditAt = getLong("seenEditAt") ?: 0L
)

fun DocumentSnapshot.toComment(): Comment = Comment(
    id = id,
    authorId = getString("authorId").orEmpty(),
    authorName = getString("authorName").orEmpty(),
    text = getString("text").orEmpty(),
    createdAt = millis("createdAt")
)

fun DocumentSnapshot.toReport(): Report = Report(
    id = id,
    reporterId = getString("reporterId").orEmpty(),
    reporterName = getString("reporterName").orEmpty(),
    reportedId = getString("reportedId").orEmpty(),
    reportedName = getString("reportedName").orEmpty(),
    roomId = getString("roomId").orEmpty(),
    reason = ReportReason.from(getString("reason")),
    details = getString("details").orEmpty(),
    messageId = getString("messageId").orEmpty(),
    messageText = getString("messageText").orEmpty(),
    status = ReportStatus.from(getString("status")),
    createdAt = millis("createdAt"),
    target = ReportTarget.from(getString("targetType"), getString("messageId").orEmpty()),
    targetId = getString("targetId").orEmpty(),
    postId = getString("postId").orEmpty()
)

fun DocumentSnapshot.toSharedRecipe(): SharedRecipe =
    sharedRecipeFrom(id, data.orEmpty(), updatedAt = millis("updatedAt"))

/**
 * Receta a partir de un mapa de Firestore: el documento `users/{uid}/recipes/{id}` o la copia
 * que va dentro de un mensaje de chat (campo `recipe`, #113).
 */
fun sharedRecipeFrom(id: String, map: Map<*, *>, updatedAt: Long = 0L): SharedRecipe = SharedRecipe(
    id = id,
    authorId = map["authorId"] as? String ?: "",
    authorName = (map["authorName"] as? String).orEmpty().ifBlank { Txt.get(R.string.user_fallback_name) },
    authorTag = map["authorTag"] as? String ?: "",
    visibility = RecipeVisibility.from(map["visibility"] as? String),
    name = map["name"] as? String ?: "",
    description = map["description"] as? String ?: "",
    category = map["category"] as? String ?: "",
    difficulty = (map["difficulty"] as? Number)?.toInt() ?: 2,
    prepTimeMinutes = (map["prepTimeMinutes"] as? Number)?.toInt() ?: 5,
    hasSmoke = map["hasSmoke"] as? Boolean ?: false,
    isCubata = map["isCubata"] as? Boolean ?: false,
    garnishDescription = map["garnishDescription"] as? String ?: "",
    imageUrl = map["imageUrl"] as? String ?: "",
    ingredients = (map["ingredients"] as? List<*>)?.mapNotNull { item ->
        (item as? Map<*, *>)?.let {
            SharedIngredient(
                name = it["name"] as? String ?: return@let null,
                amount = it["amount"] as? String ?: "",
                type = it["type"] as? String ?: "Alcohol"
            )
        }
    } ?: emptyList(),
    steps = (map["steps"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
    updatedAt = updatedAt
)

/** Mapa que se guarda en Firestore (sin `updatedAt`, que pone cada sitio). Recorta textos largos. */
fun SharedRecipe.toFirestoreMap(): Map<String, Any> = mapOf(
    "authorId" to authorId,
    "authorName" to authorName,
    "authorTag" to authorTag,
    "visibility" to visibility.id,
    "name" to name.take(SharedRecipe.MAX_NAME),
    "description" to description.take(SharedRecipe.MAX_TEXT),
    "category" to category,
    "difficulty" to difficulty,
    "prepTimeMinutes" to prepTimeMinutes,
    "hasSmoke" to hasSmoke,
    "isCubata" to isCubata,
    "garnishDescription" to garnishDescription.take(SharedRecipe.MAX_TEXT),
    "imageUrl" to imageUrl,
    "ingredients" to ingredients.take(SharedRecipe.MAX_ITEMS).map {
        mapOf("name" to it.name, "amount" to it.amount, "type" to it.type)
    },
    "steps" to steps.take(SharedRecipe.MAX_ITEMS).map { it.take(SharedRecipe.MAX_TEXT) }
)
