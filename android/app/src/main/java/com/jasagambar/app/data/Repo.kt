package com.jasagambar.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Semua akses ke Firebase ada di sini. */
object Repo {
    private const val TAG = "Repo"
    /** Region Cloud Functions, harus sama dengan functions/index.js. */
    const val REGION = "asia-southeast2"

    val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()
    private val storage: FirebaseStorage get() = FirebaseStorage.getInstance()
    private val functions: FirebaseFunctions get() = FirebaseFunctions.getInstance(REGION)

    val uid: String get() = auth.currentUser?.uid ?: ""

    fun chatId(a: String, b: String) = listOf(a, b).sorted().joinToString("_")

    // ---------- helpers ----------
    private fun <T> Query.observe(cls: Class<T>): Flow<List<T>> = callbackFlow {
        val reg = addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w(TAG, "query gagal", err)
                trySend(emptyList())
                return@addSnapshotListener
            }
            trySend(snap?.toObjects(cls) ?: emptyList())
        }
        awaitClose { reg.remove() }
    }

    private fun <T> DocumentReference.observe(cls: Class<T>): Flow<T?> = callbackFlow {
        val reg = addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w(TAG, "doc gagal", err)
                trySend(null)
                return@addSnapshotListener
            }
            trySend(snap?.takeIf { it.exists() }?.toObject(cls))
        }
        awaitClose { reg.remove() }
    }

    // ---------- profil ----------
    fun profile(uid: String): Flow<UserProfile?> =
        if (uid.isBlank()) flowOf(null) else db.collection("users").document(uid).observe(UserProfile::class.java)

    fun privateInfo(uid: String): Flow<PrivateInfo?> =
        if (uid.isBlank()) flowOf(null) else db.collection("private").document(uid).observe(PrivateInfo::class.java)

    /** true bila yang sedang masuk adalah akun uji; diisi dari profil di MainNav. */
    @Volatile var viewerIsTest = false

    fun talents(): Flow<List<UserProfile>> =
        db.collection("users").whereEqualTo("role", ROLE_PEKERJA).observe(UserProfile::class.java)
            .map { l -> l.filter { !it.test || viewerIsTest } }

    suspend fun saveProfile(p: UserProfile) {
        val now = System.currentTimeMillis()
        val data = p.copy(updatedAt = now, createdAt = if (p.createdAt == 0L) now else p.createdAt)
        db.collection("users").document(uid).set(data).await()
    }

    suspend fun savePrivate(info: PrivateInfo) {
        db.collection("private").document(uid).set(info).await()
    }

    // ---------- proyek ----------
    fun openProjects(): Flow<List<Project>> =
        db.collection("projects").whereEqualTo("status", "terbuka")
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(200).observe(Project::class.java)
            .map { l -> l.filter { !it.test || viewerIsTest } }

    fun project(id: String): Flow<Project?> = db.collection("projects").document(id).observe(Project::class.java)

    fun myProjects(): Flow<List<Project>> =
        db.collection("projects").whereEqualTo("ownerId", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING).observe(Project::class.java)

    fun assignedProjects(): Flow<List<Project>> =
        db.collection("projects").whereEqualTo("freelancerId", uid).observe(Project::class.java)

    fun newProjectId(): String = db.collection("projects").document().id

    suspend fun createProject(id: String, p: Project) {
        db.collection("projects").document(id).set(
            p.copy(ownerId = uid, status = "terbuka", createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis())
        ).await()
    }

    suspend fun updateProject(id: String, fields: Map<String, Any>) {
        db.collection("projects").document(id).update(fields + ("updatedAt" to System.currentTimeMillis())).await()
    }

    // ---------- penawaran ----------
    fun offers(projectId: String): Flow<List<Offer>> =
        db.collection("projects").document(projectId).collection("offers").observe(Offer::class.java)

    fun myOffers(): Flow<List<Offer>> =
        db.collectionGroup("offers").whereEqualTo("freelancerId", uid).observe(Offer::class.java)

    suspend fun sendOffer(p: Project, me: UserProfile, price: Long, days: Long, note: String, existing: Offer?) {
        val now = System.currentTimeMillis()
        db.collection("projects").document(p.id).collection("offers").document(uid).set(
            Offer(
                projectId = p.id, projectTitle = p.title, ownerId = p.ownerId, freelancerId = uid,
                freelancerName = me.shownName(), freelancerPhoto = me.photoUrl, price = price, days = days, note = note, status = "menunggu",
                createdAt = existing?.createdAt?.takeIf { it > 0 } ?: now, updatedAt = now,
            )
        ).await()
        systemMessage(p.ownerId, p.id, "${me.shownName()} ${if (existing == null) "mengirim" else "memperbarui"} penawaran ${rupiah(price)}, $days hari untuk \"${p.title}\".")
    }

    /** Pemberi kerja memilih satu penawaran. Status menjadi menunggu dana rekber. */
    suspend fun chooseOffer(p: Project, o: Offer, others: List<Offer>) {
        val batch = db.batch()
        val pref = db.collection("projects").document(p.id)
        batch.update(
            pref, mapOf(
                "status" to "menunggu_pembayaran", "freelancerId" to o.freelancerId, "offerId" to o.id,
                "agreedPrice" to o.price, "agreedDays" to o.days, "updatedAt" to System.currentTimeMillis(),
            )
        )
        batch.update(pref.collection("offers").document(o.id), "status", "diterima")
        others.filter { it.id != o.id && it.status == "menunggu" }.forEach {
            batch.update(pref.collection("offers").document(it.id), "status", "ditolak")
        }
        batch.commit().await()
        systemMessage(o.freelancerId, p.id, "Penawaran Anda untuk \"${p.title}\" dipilih. Pekerjaan dimulai setelah dana masuk ke rekber.")
    }

    // ---------- hasil & revisi ----------
    fun deliveries(projectId: String): Flow<List<Delivery>> =
        db.collection("projects").document(projectId).collection("deliveries")
            .orderBy("at", Query.Direction.DESCENDING).observe(Delivery::class.java)

    suspend fun deliver(p: Project, note: String, files: List<FileRef>, finals: List<FileRef>) {
        val pref = db.collection("projects").document(p.id)
        val batch = db.batch()
        batch.set(
            pref.collection("deliveries").document(),
            mapOf("kind" to "hasil", "by" to uid, "note" to note, "files" to files, "finals" to finals, "at" to System.currentTimeMillis()),
        )
        batch.update(pref, mapOf("status" to "review", "updatedAt" to System.currentTimeMillis()))
        batch.commit().await()
        systemMessage(p.ownerId, p.id, "Hasil gambar untuk \"${p.title}\" sudah dikirim. Silakan direview.")
    }

    suspend fun requestRevision(p: Project, note: String, files: List<FileRef>) {
        val pref = db.collection("projects").document(p.id)
        val batch = db.batch()
        batch.set(pref.collection("deliveries").document(), Delivery(kind = "revisi", by = uid, note = note, files = files, at = System.currentTimeMillis()))
        batch.update(pref, mapOf("status" to "revisi", "revisions" to p.revisions + 1, "updatedAt" to System.currentTimeMillis()))
        batch.commit().await()
        systemMessage(p.freelancerId, p.id, "Ada permintaan revisi untuk \"${p.title}\".")
    }

    // ---------- rekber (Midtrans lewat Cloud Functions) ----------
    private suspend fun call(name: String, data: Map<String, Any>): Map<*, *> {
        val res = functions.getHttpsCallable(name).call(data).await()
        return res.getData() as? Map<*, *> ?: emptyMap<String, Any>()
    }

    /** Membuat (atau mengambil) link pembayaran Midtrans untuk dana rekber. */
    suspend fun escrowLink(projectId: String): String =
        call("createEscrowPayment", mapOf("projectId" to projectId))["link"] as? String ?: ""

    suspend fun checkPayment(projectId: String): String =
        call("checkEscrowPayment", mapOf("projectId" to projectId))["status"] as? String ?: ""

    suspend fun releaseEscrow(projectId: String) {
        call("releaseEscrow", mapOf("projectId" to projectId))
    }

    // ---------- sengketa ----------
    suspend fun openDispute(projectId: String, reason: String) {
        call("openDispute", mapOf("projectId" to projectId, "reason" to reason))
    }

    /** Menghapus akun beserta datanya (lihat deleteAccount di functions/index.js). */
    suspend fun deleteAccount() {
        call("deleteAccount", emptyMap())
    }

    suspend fun resolveDispute(projectId: String, workerPercent: Int, note: String) {
        call("resolveDispute", mapOf("projectId" to projectId, "workerPercent" to workerPercent, "note" to note))
    }

    private var adminCache: Pair<String, Boolean>? = null

    /** Admin ditentukan di server (ADMIN_UIDS); hasilnya disimpan selama aplikasi berjalan. */
    suspend fun isAdmin(): Boolean {
        adminCache?.takeIf { it.first == uid }?.let { return it.second }
        val admin = runCatching { call("whoami", emptyMap())["admin"] == true }.getOrDefault(false)
        adminCache = uid to admin
        return admin
    }

    fun disputes(): Flow<List<Project>> =
        db.collection("projects").whereEqualTo("status", "sengketa").limit(100).observe(Project::class.java)

    // ---------- saldo & tarik saldo ----------
    fun wallet(): Flow<Wallet?> = db.collection("wallets").document(uid).observe(Wallet::class.java)

    fun ledger(): Flow<List<LedgerEntry>> =
        db.collection("wallets").document(uid).collection("ledger")
            .orderBy("at", Query.Direction.DESCENDING).limit(50).observe(LedgerEntry::class.java)

    fun withdrawals(): Flow<List<Withdrawal>> =
        db.collection("withdrawals").whereEqualTo("freelancerId", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(30).observe(Withdrawal::class.java)

    suspend fun banks(): List<Bank> {
        val res = call("listBanks", emptyMap())
        return (res["banks"] as? List<*>).orEmpty().mapNotNull { b ->
            val m = b as? Map<*, *> ?: return@mapNotNull null
            Bank(m["code"] as? String ?: return@mapNotNull null, m["name"] as? String ?: "")
        }
    }

    /** Mengembalikan nama pemilik rekening dari bank, atau "" jika pengecekan belum tersedia. */
    suspend fun validateBank(bankCode: String, account: String): String =
        call("validateBankAccount", mapOf("bankCode" to bankCode, "account" to account))["accountName"] as? String ?: ""

    suspend fun withdraw(amount: Long): String =
        call("requestWithdrawal", mapOf("amount" to amount))["status"] as? String ?: ""

    suspend fun refreshWithdrawal(id: String): String =
        call("refreshWithdrawal", mapOf("withdrawalId" to id))["status"] as? String ?: ""

    // ---------- chat ----------
    fun chats(): Flow<List<Chat>> =
        db.collection("chats").whereArrayContains("members", uid)
            .orderBy("lastAt", Query.Direction.DESCENDING).observe(Chat::class.java)

    fun messages(chatId: String): Flow<List<ChatMsg>> = callbackFlow {
        // MetadataChanges.INCLUDE: pesan yang belum sampai server ditandai pending, lalu berubah jadi terkirim.
        val reg = db.collection("chats").document(chatId).collection("messages")
            .orderBy("at", Query.Direction.ASCENDING).limitToLast(300)
            .addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) { Log.w(TAG, "pesan gagal", err); trySend(emptyList()); return@addSnapshotListener }
                trySend(snap?.documents.orEmpty().mapNotNull { d -> d.toObject(Message::class.java)?.let { ChatMsg(it, d.metadata.hasPendingWrites()) } })
            }
        awaitClose { reg.remove() }
    }

    fun chat(chatId: String): Flow<Chat?> = db.collection("chats").document(chatId).observe(Chat::class.java)

    /** Menandai pesan sudah sampai ke perangkat ini (centang dua abu-abu di pengirim). */
    suspend fun markDelivered(chatId: String, upTo: Long) {
        if (uid.isBlank()) return
        runCatching { db.collection("chats").document(chatId).update("delivered.$uid", maxOf(System.currentTimeMillis(), upTo)).await() }
    }

    /** Menandai percakapan sudah dibaca (untuk angka di menu Pesan). */
    suspend fun markRead(chatId: String, upTo: Long = 0) {
        // maxOf: jam HP pembaca yang terlambat tidak membuat pesan tampak belum dibaca.
        runCatching { db.collection("chats").document(chatId).update("read.$uid", maxOf(System.currentTimeMillis(), upTo)).await() }
    }

    /** Memastikan dokumen chat ada sebelum pesan dibaca. */
    suspend fun ensureChat(other: String, myName: String, otherName: String) {
        val id = chatId(uid, other)
        db.collection("chats").document(id).set(
            mapOf("members" to listOf(uid, other).sorted(), "names" to mapOf(uid to myName, other to otherName)),
            SetOptions.merge(),
        ).await()
    }

    suspend fun send(other: String, text: String, file: FileRef? = null, projectId: String = "", event: Boolean = false) {
        val id = chatId(uid, other)
        val now = System.currentTimeMillis()
        val cref = db.collection("chats").document(id)
        cref.set(
            mapOf(
                "members" to listOf(uid, other).sorted(),
                "lastText" to (text.ifBlank { file?.let { "Lampiran: ${it.name}" } ?: "" }).take(200),
                "lastAt" to now,
                "lastFrom" to uid,
                "read" to mapOf(uid to now),
            ) + (if (projectId.isNotBlank()) mapOf("projectId" to projectId) else emptyMap()),
            SetOptions.merge(),
        ).await()
        val msg = mutableMapOf<String, Any?>("from" to uid, "text" to text, "file" to file, "projectId" to projectId, "at" to now)
        if (event) msg["event"] = true
        cref.collection("messages").add(msg).await()
    }

    /**
     * Kirim pesan di layar chat (dokumen chat sudah ada). Pesan dan ringkasan chat ditulis dalam satu batch,
     * sehingga pesan langsung tampil sebagai pending walau sinyal lemah, lalu centang saat sampai server.
     */
    fun sendInChat(other: String, text: String, file: FileRef? = null): com.google.android.gms.tasks.Task<Void> {
        val now = System.currentTimeMillis()
        val cref = db.collection("chats").document(chatId(uid, other))
        val batch = db.batch()
        batch.set(
            cref, mapOf(
                "lastText" to (text.ifBlank { file?.let { "Lampiran: ${it.name}" } ?: "" }).take(200),
                "lastAt" to now, "lastFrom" to uid, "read" to mapOf(uid to now),
            ), SetOptions.merge()
        )
        batch.set(cref.collection("messages").document(), mapOf("from" to uid, "text" to text, "file" to file, "projectId" to "", "at" to now))
        return batch.commit()
    }

    /** Pesan pemberitahuan otomatis di chat. Gagal kirim tidak menggagalkan aksi utama. */
    private suspend fun systemMessage(other: String, projectId: String, text: String) {
        if (other.isBlank() || other == uid) return
        runCatching { send(other, text, null, projectId, event = true) }.onFailure { Log.w(TAG, "pesan sistem gagal", it) }
    }

    // ---------- file ----------
    suspend fun upload(ctx: Context, uri: Uri, folder: String): FileRef {
        val name = displayName(ctx, uri)
        val type = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").takeLast(80)
        val ref = storage.reference.child("users/$uid/$folder/${System.currentTimeMillis()}_$safe")
        ref.putFile(uri, StorageMetadata.Builder().setContentType(type).build()).await()
        return FileRef(url = ref.downloadUrl.await().toString(), path = ref.path, name = name, type = type)
    }

    /**
     * File final hasil kerja: disimpan di folder "final" yang hanya bisa dibaca pemiliknya (aturan Storage).
     * URL unduhan sengaja tidak diambil; server membuatnya setelah dana rekber dilepas.
     */
    suspend fun uploadFinal(ctx: Context, uri: Uri, projectId: String): FileRef {
        val name = displayName(ctx, uri)
        val type = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").takeLast(80)
        val ref = storage.reference.child("users/$uid/final/$projectId/${System.currentTimeMillis()}_$safe")
        val snap = ref.putFile(uri, StorageMetadata.Builder().setContentType(type).build()).await()
        return FileRef(url = "", path = ref.path, name = name, type = type, size = snap.totalByteCount)
    }

    /** Foto profil / logo: diperkecil ke maks 640 px (JPEG) lalu diunggah ke folder publik avatar. */
    suspend fun uploadPhoto(ctx: Context, uri: Uri): String {
        val bytes = withContext(Dispatchers.IO) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 640) sample *= 2
            val src = ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: error("Gambar tidak bisa dibaca")
            val scale = 640f / maxOf(src.width, src.height)
            val scaled = if (scale < 1f) Bitmap.createScaledBitmap(src, (src.width * scale).toInt(), (src.height * scale).toInt(), true) else src
            // Logo PNG transparan diberi latar putih supaya tidak menjadi hitam saat diubah ke JPEG.
            val bmp = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
            Canvas(bmp).apply { drawColor(Color.WHITE); drawBitmap(scaled, 0f, 0f, null) }
            ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
        }
        val ref = storage.reference.child("users/$uid/avatar/${System.currentTimeMillis()}.jpg")
        ref.putBytes(bytes, StorageMetadata.Builder().setContentType("image/jpeg").build()).await()
        return ref.downloadUrl.await().toString()
    }

    private fun displayName(ctx: Context, uri: Uri): String {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.let { return it }
        }
        return uri.lastPathSegment ?: "file"
    }

    suspend fun addPortfolio(me: UserProfile, item: PortfolioItem) {
        db.collection("users").document(uid).update("portfolio", FieldValue.arrayUnion(item), "updatedAt", System.currentTimeMillis()).await()
    }

    /** Hapus file di Storage (abaikan bila sudah tidak ada). */
    suspend fun deleteFile(path: String) {
        runCatching { if (path.isNotBlank()) storage.reference.child(path).delete().await() }
    }

    suspend fun removePortfolio(item: PortfolioItem) {
        db.collection("users").document(uid).update("portfolio", FieldValue.arrayRemove(item)).await()
        runCatching { if (item.path.isNotBlank()) storage.reference.child(item.path).delete().await() }
    }
}

fun rupiah(n: Long): String {
    val s = n.toString().reversed().chunked(3).joinToString(".").reversed()
    return "Rp $s"
}
