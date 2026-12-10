package com.barcraft.app.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.barcraft.app.MainActivity
import com.barcraft.app.R
import com.barcraft.app.model.ChatRoom
import com.barcraft.app.model.Post
import com.barcraft.app.ui.navigation.Routes

/** Canales y notificaciones locales de BarCraft (#115). */
class Notifier(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    /** Crea los canales (Android 8+). Se puede llamar varias veces. */
    fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val system = context.getSystemService(NotificationManager::class.java) ?: return
        listOf(
            NotificationChannel(CHANNEL_MESSAGES, context.getString(R.string.notif_channel_messages), NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_FOLLOWERS, context.getString(R.string.notif_channel_followers), NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CHANNEL_POSTS, context.getString(R.string.notif_channel_posts), NotificationManager.IMPORTANCE_DEFAULT)
        ).forEach(system::createNotificationChannel)
    }

    /** false si la persona no ha dado permiso (Android 13+) o ha apagado las notificaciones de la app. */
    fun canNotify(): Boolean =
        manager.areNotificationsEnabled() && (
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            )

    /** [title] permite usar el apodo privado que le he puesto a la otra persona. */
    fun message(room: ChatRoom, myUid: String, title: String = room.otherName(myUid)) =
        message(room.id, title, room.lastMessage)

    /** Mensaje nuevo en un chat; también lo usan los avisos del servidor (PushService). */
    fun message(roomId: String, title: String, preview: String) = show(
        channel = CHANNEL_MESSAGES,
        id = "chat:$roomId",
        title = title,
        text = preview.ifBlank { context.getString(R.string.notif_new_message) },
        route = Routes.chat(roomId)
    )

    fun follower(followerId: String, name: String, pending: Boolean) = show(
        channel = CHANNEL_FOLLOWERS,
        id = "follow:$followerId",
        title = context.getString(if (pending) R.string.notif_follow_request_title else R.string.notif_new_follower_title),
        text = context.getString(if (pending) R.string.notif_follow_request else R.string.notif_new_follower, name),
        route = Routes.user(followerId)
    )

    fun comments(post: Post, added: Int) =
        comments(post.id, added, post.text.take(PREVIEW_CHARS).ifBlank { post.cocktailName })

    /** Comentarios nuevos en una publicación mía; también los usan los avisos del servidor. */
    fun comments(postId: String, added: Int, preview: String) = show(
        channel = CHANNEL_POSTS,
        id = "post:$postId",
        title = context.resources.getQuantityString(R.plurals.notif_new_comments_title, added, added),
        text = preview.take(PREVIEW_CHARS),
        route = Routes.post(postId)
    )

    @SuppressLint("MissingPermission") // canNotify() lo comprueba justo antes
    private fun show(channel: String, id: String, title: String, text: String, route: String) {
        if (!canNotify()) return
        val open = Intent(context, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(NotificationRoute.EXTRA_ROUTE, route)
        val pending = PendingIntent.getActivity(
            context, id.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(if (channel == CHANNEL_MESSAGES) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(if (channel == CHANNEL_MESSAGES) NotificationCompat.CATEGORY_MESSAGE else NotificationCompat.CATEGORY_SOCIAL)
            .build()
        // Una por conversación, seguidor o publicación: la nueva sustituye a la anterior.
        manager.notify(id, NOTIFICATION_ID, n)
    }

    /** Quita la notificación de un chat al abrirlo. */
    fun clearChat(roomId: String) = manager.cancel("chat:$roomId", NOTIFICATION_ID)

    companion object {
        const val CHANNEL_MESSAGES = "messages"
        const val CHANNEL_FOLLOWERS = "followers"
        const val CHANNEL_POSTS = "posts"
        private const val NOTIFICATION_ID = 1
        private const val PREVIEW_CHARS = 120
    }
}
