package com.jasagambar.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.tasks.await

/** Menerima push dari Cloud Functions (pushOnMessage, pushOnWithdrawal). */
class PushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        Push.saveToken(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val d = message.data
        val title = d["title"] ?: message.notification?.title ?: "JasaGambar"
        val body = d["body"] ?: message.notification?.body ?: return
        Push.show(this, title, body, d)
        // Pesan sudah sampai ke HP ini: tandai "diterima" (centang dua abu-abu di pengirim).
        val me = FirebaseAuth.getInstance().currentUser?.uid
        val other = d["other"].orEmpty()
        if (me != null && other.isNotBlank() && other != me) {
            val id = listOf(me, other).sorted().joinToString("_")
            runCatching {
                FirebaseFirestore.getInstance().collection("chats").document(id).update("delivered.$me", System.currentTimeMillis())
            }
        }
    }
}

object Push {
    private const val TAG = "Push"
    const val CHANNEL = "umum"

    /** Rute yang harus dibuka setelah notifikasi diketuk (dibaca oleh MainNav). */
    val pendingRoute = MutableStateFlow<String?>(null)

    fun routeFrom(intent: Intent?): String? {
        val x = intent?.extras ?: return null
        val project = x.getString("projectId").orEmpty()
        val other = x.getString("other").orEmpty()
        return when (x.getString("kind")) {
            "chat" -> if (other.isNotBlank()) "chat/$other" else null
            "proyek" -> if (project.isNotBlank()) "project/$project" else if (other.isNotBlank()) "chat/$other" else null
            "saldo" -> "tab/4"
            else -> null
        }
    }

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Proyek dan pesan", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Penawaran, pembayaran, hasil gambar, revisi, dan pesan chat"
            })
        }
    }

    fun show(ctx: Context, title: String, body: String, extras: Map<String, String>) {
        ensureChannel(ctx)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val intent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            extras.forEach { (k, v) -> putExtra(k, v) }
        }
        val id = (extras["projectId"] ?: extras["other"] ?: title).hashCode()
        val pi = PendingIntent.getActivity(ctx, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(ContextCompat.getColor(ctx, R.color.notif))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(id, n) } catch (e: SecurityException) { Log.w(TAG, "izin notifikasi", e) }
    }

    private fun tokens(uid: String) = FirebaseFirestore.getInstance().collection("private").document(uid)

    fun saveToken(token: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        tokens(uid).set(mapOf("fcmTokens" to FieldValue.arrayUnion(token)), SetOptions.merge())
            .addOnFailureListener { Log.w(TAG, "simpan token gagal", it) }
    }

    /** Dipanggil setelah masuk: daftarkan HP ini untuk menerima notifikasi. */
    suspend fun register() {
        runCatching { saveToken(FirebaseMessaging.getInstance().token.await()) }.onFailure { Log.w(TAG, "token gagal", it) }
    }

    /** Dipanggil sebelum keluar: HP ini berhenti menerima notifikasi akun tersebut. */
    suspend fun unregister() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        runCatching {
            val t = FirebaseMessaging.getInstance().token.await()
            tokens(uid).update("fcmTokens", FieldValue.arrayRemove(t)).await()
        }.onFailure { Log.w(TAG, "hapus token gagal", it) }
    }
}
