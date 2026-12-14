package com.jasagambar.app.data

import com.google.firebase.firestore.DocumentId

const val ROLE_PEKERJA = "pekerja"
const val ROLE_PEMBERI = "pemberi"

data class FileRef(
    val url: String = "",
    val path: String = "",
    val name: String = "",
    val type: String = "",
    val size: Long = 0,
)

/** Paket tarif pekerja, misalnya "Dasar: Rp 150.000/gambar, 1x revisi, 3 hari". */
data class RatePackage(
    val name: String = "",
    val price: Long = 0,
    val unit: String = "gambar",
    val revisions: Long = 0,
    val days: Long = 0,
    val desc: String = "",
)

const val MAX_RATE_PACKAGES = 3

const val ALERT_BIDANG = "bidang"
const val ALERT_SOFTWARE = "software"
const val ALERT_KEDUANYA = "keduanya"

data class PortfolioItem(
    val url: String = "",
    val path: String = "",
    val name: String = "",
    val type: String = "",
    val title: String = "",
    val desc: String = "",
)

data class UserProfile(
    @DocumentId val id: String = "",
    val role: String = "",
    val name: String = "",
    val photoUrl: String = "",
    val city: String = "",
    val bio: String = "",
    // pekerja
    val headline: String = "",
    val categories: List<String> = emptyList(),
    val disciplines: List<String> = emptyList(),
    val software: List<String> = emptyList(),
    val years: Long = 0,
    val rate: Long = 0,
    /** Paket tarif (maks 3). [rate] diisi otomatis dengan harga paket termurah agar filter/urutan lama tetap jalan. */
    val rates: List<RatePackage> = emptyList(),
    val certs: String = "",
    val portfolio: List<PortfolioItem> = emptyList(),
    /** Push saat ada proyek baru yang cocok. Mode: [ALERT_BIDANG], [ALERT_SOFTWARE], atau [ALERT_KEDUANYA]. */
    val jobAlert: Boolean = false,
    val jobAlertMode: String = ALERT_BIDANG,
    // pemberi kerja
    val company: String = "",
    val field: String = "",
    // Akun uji (misalnya peninjau Google Play): diatur manual di Firebase Console.
    // Data akun uji hanya terlihat oleh sesama akun uji.
    val test: Boolean = false,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
) {
    fun shownName(): String = if (role == ROLE_PEMBERI && company.isNotBlank()) company else name.ifBlank { "Pengguna" }
}

/** Data pribadi, hanya bisa dibaca pemiliknya. */
data class PrivateInfo(
    val email: String = "",
    val phone: String = "",
    val bankCode: String = "",
    val bankName: String = "",
    val bankAccount: String = "",
    val bankHolder: String = "",
)

data class Wallet(
    val balance: Long = 0,
    val totalEarned: Long = 0,
    val updatedAt: Long = 0,
)

data class LedgerEntry(
    @DocumentId val id: String = "",
    val type: String = "",
    val amount: Long = 0,
    val note: String = "",
    val projectId: String = "",
    val withdrawalId: String = "",
    val at: Long = 0,
)

data class Withdrawal(
    @DocumentId val id: String = "",
    val freelancerId: String = "",
    val amount: Long = 0,
    val bankCode: String = "",
    val bankName: String = "",
    val bankAccount: String = "",
    val bankHolder: String = "",
    val status: String = "",
    val referenceNo: String = "",
    val error: String = "",
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val completedAt: Long = 0,
)

data class Bank(val code: String = "", val name: String = "")

data class Escrow(
    val status: String = "belum",
    val orderId: String = "",
    val invoiceId: String = "",
    val transactionId: String = "",
    val link: String = "",
    val amount: Long = 0,
    val price: Long = 0,
    val fee: Long = 0,
    val expiredAt: Long = 0,
    val paidAt: Long = 0,
    val releasedAt: Long = 0,
    val paidOutAt: Long = 0,
    val workerAmount: Long = 0,
    val refundAmount: Long = 0,
)

/** Sengketa: diajukan salah satu pihak, diputuskan admin. */
data class Dispute(
    val by: String = "",
    val role: String = "",
    val reason: String = "",
    val at: Long = 0,
    val prevStatus: String = "",
    val decision: String = "",
    val workerPercent: Long = -1,
    val note: String = "",
    val resolvedAt: Long = 0,
)

data class Project(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val ownerPhoto: String = "",
    val title: String = "",
    val category: String = "",
    val discipline: String = "",
    val jobType: String = "",
    /** Software yang dibutuhkan (opsional), dipakai untuk mencocokkan notifikasi pekerjaan baru. */
    val software: List<String> = emptyList(),
    val scope: String = "",
    val budget: Long = 0,
    val deadline: String = "",
    val files: List<FileRef> = emptyList(),
    val status: String = "terbuka",
    val freelancerId: String = "",
    val offerId: String = "",
    val agreedPrice: Long = 0,
    val agreedDays: Long = 0,
    val revisions: Long = 0,
    val offerCount: Long = 0,
    val escrow: Escrow = Escrow(),
    val dispute: Dispute? = null,
    val chosenAt: Long = 0,
    val reviewAt: Long = 0,
    val autoAccepted: Boolean = false,
    val test: Boolean = false,
    val startedAt: Long = 0,
    val finishedAt: Long = 0,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
)

data class Offer(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val projectTitle: String = "",
    val ownerId: String = "",
    val freelancerId: String = "",
    val freelancerName: String = "",
    val freelancerPhoto: String = "",
    val price: Long = 0,
    val days: Long = 0,
    val note: String = "",
    val status: String = "menunggu",
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
)

data class Delivery(
    @DocumentId val id: String = "",
    val kind: String = "hasil",
    val by: String = "",
    val note: String = "",
    /** File preview: langsung bisa dibuka pemberi kerja untuk dicek. */
    val files: List<FileRef> = emptyList(),
    /** File final (mis. DWG + PDF bersih): terkunci, tanpa URL, sampai proyek selesai dan dana dilepas. */
    val finals: List<FileRef> = emptyList(),
    /** Diisi Cloud Functions saat proyek selesai: path file final -> URL unduhan. */
    val finalUrls: Map<String, String> = emptyMap(),
    val at: Long = 0,
) {
    fun finalUrl(f: FileRef): String = finalUrls[f.path.trimStart('/').replace('/', '|')].orEmpty()
}

data class Chat(
    @DocumentId val id: String = "",
    val members: List<String> = emptyList(),
    val names: Map<String, String> = emptyMap(),
    val lastText: String = "",
    val lastAt: Long = 0,
    val lastFrom: String = "",
    val read: Map<String, Long> = emptyMap(),
    /** Kapan aplikasi tiap anggota terakhir menerima pesan (centang dua abu-abu). */
    val delivered: Map<String, Long> = emptyMap(),
    val projectId: String = "",
) {
    /** Ada pesan dari pihak lain yang belum sampai ke perangkat [uid]. */
    fun undeliveredFor(uid: String): Boolean = lastFrom.isNotBlank() && lastFrom != uid && lastFrom != "system" &&
        lastAt > maxOf(delivered[uid] ?: 0L, read[uid] ?: 0L)

    /** Status pesan milik saya yang dikirim pada [at], dilihat dari sisi lawan bicara [other]. */
    fun statusOf(at: Long, other: String): MsgStatus = when {
        (read[other] ?: 0L) >= at -> MsgStatus.DIBACA
        (delivered[other] ?: 0L) >= at -> MsgStatus.DITERIMA
        else -> MsgStatus.TERKIRIM
    }

    /** Ada pesan dari pihak lain yang belum dibuka oleh [uid]. */
    fun unreadFor(uid: String): Boolean = lastFrom.isNotBlank() && lastFrom != uid && lastAt > (read[uid] ?: 0L)
}

/** Status pesan seperti WhatsApp: jam (pending), ✓ terkirim, ✓✓ diterima, ✓✓ biru dibaca. */
enum class MsgStatus { PENDING, TERKIRIM, DITERIMA, DIBACA }

/** Pesan + apakah masih menunggu tersimpan di server (belum terkirim). */
data class ChatMsg(val m: Message, val pending: Boolean)

data class Message(
    @DocumentId val id: String = "",
    val from: String = "",
    val text: String = "",
    val file: FileRef? = null,
    val projectId: String = "",
    val at: Long = 0,
)

object Catalog {
    val categories = listOf("MEP", "Arsitektur", "Struktur")

    val disciplines = mapOf(
        "MEP" to listOf("Elektrikal", "Plumbing", "HVAC", "Fire protection"),
        "Arsitektur" to listOf("Gambar kerja", "Desain interior", "3D & rendering", "Lansekap"),
        "Struktur" to listOf("Beton bertulang", "Baja", "Pondasi", "Analisis struktur"),
    )

    val jobTypes = mapOf(
        "MEP" to listOf(
            "Wiring diagram panel", "Single line diagram", "Instalasi penerangan & stop kontak",
            "Sistem air bersih", "Sistem air kotor & air bekas", "Layout ducting HVAC",
            "Fire alarm", "Sprinkler & hydrant", "Shop drawing MEP", "As-built drawing MEP", "Perhitungan & BOQ MEP", "Lainnya",
        ),
        "Arsitektur" to listOf(
            "Gambar kerja arsitektur", "Denah, tampak, potongan", "Desain fasad", "3D & rendering",
            "Desain interior", "Gambar untuk PBG/IMB", "Shop drawing arsitektur", "Perhitungan & BOQ arsitektur", "Lainnya",
        ),
        "Struktur" to listOf(
            "Gambar kerja struktur", "Perhitungan struktur", "Detail penulangan", "Struktur baja",
            "Pondasi", "Shop drawing struktur", "Perhitungan & BOQ struktur", "Lainnya",
        ),
    )

    val software = listOf(
        "AutoCAD", "Revit", "SketchUp", "ArchiCAD", "Lumion", "Enscape", "ETAP", "Dialux",
        "EPLAN", "Navisworks", "ETABS", "SAP2000", "Tekla",
    )

    val statusLabel = mapOf(
        "terbuka" to "Terbuka",
        "menunggu_pembayaran" to "Menunggu dana rekber",
        "dikerjakan" to "Dikerjakan",
        "review" to "Menunggu review",
        "revisi" to "Revisi",
        "selesai" to "Selesai",
        "dibatalkan" to "Dibatalkan",
        "sengketa" to "Sengketa",
    )

    val escrowLabel = mapOf(
        "belum" to "Belum dibayar",
        "menunggu_bayar" to "Menunggu pembayaran",
        "ditahan" to "Dana ditahan di rekber",
        "dicairkan" to "Dana sudah masuk ke saldo pekerja",
        "dibagi" to "Dana dibagi sesuai keputusan sengketa",
        "dikembalikan" to "Dana dikembalikan ke pemberi kerja",
    )

    // Batas waktu perlindungan dana. Harus sama dengan functions/index.js.
    const val AUTO_ACCEPT_DAYS = 7
    const val PAY_DEADLINE_DAYS = 3
    const val MAX_REVISIONS = 3
    const val DAY_MS = 24L * 60 * 60 * 1000

    val withdrawalLabel = mapOf(
        "menunggu" to "Menunggu diproses",
        "diproses" to "Sedang ditransfer",
        "perlu_dicek" to "Sedang dicek admin",
        "berhasil" to "Berhasil",
        "gagal" to "Gagal, saldo dikembalikan",
    )

    /** Dipakai jika daftar bank dari Midtrans Payouts belum tersedia. */
    val fallbackBanks = listOf(
        Bank("bca", "BCA"), Bank("mandiri", "Mandiri"), Bank("bni", "BNI"), Bank("bri", "BRI"),
        Bank("cimb", "CIMB Niaga"), Bank("permata", "Permata"), Bank("danamon", "Danamon"), Bank("btn", "BTN"),
    )

    val offerLabel = mapOf("menunggu" to "Menunggu", "diterima" to "Diterima", "ditolak" to "Tidak dipilih", "kedaluwarsa" to "Dibatalkan, dana tidak disetor")

    /** Urutan alur kerja untuk indikator langkah. */
    val flow = listOf(
        "terbuka" to "Penawaran",
        "menunggu_pembayaran" to "Dana rekber",
        "dikerjakan" to "Pengerjaan",
        "review" to "Review",
        "selesai" to "Serah terima",
    )
}
