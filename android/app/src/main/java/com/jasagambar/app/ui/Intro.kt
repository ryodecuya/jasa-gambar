package com.jasagambar.app.ui

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Satu halaman perkenalan fitur. */
private data class Feature(val icon: ImageVector, val color: Color, val eyebrow: String, val title: String, val desc: String, val points: List<String>)

private val FEATURES = listOf(
    Feature(
        Icons.Rounded.Architecture, Blue, "Selamat datang di JasaGambar",
        "Gambar teknik dikerjakan oleh orang yang tepat",
        "Marketplace yang mempertemukan kontraktor dan konsultan dengan drafter serta engineer.",
        listOf("Bidang MEP, arsitektur, dan struktur", "Masuk cukup dengan akun Google", "Pilih peran: pemberi kerja atau pekerja"),
    ),
    Feature(
        Icons.Rounded.PostAdd, Teal, "Untuk pemberi kerja",
        "Pasang proyek, bandingkan penawaran",
        "Tulis lingkup pekerjaan, budget, dan tenggat. Pekerja yang cocok akan mengirim penawaran.",
        listOf("Lampirkan file referensi, foto tampil sebagai preview", "Cantumkan software yang dibutuhkan", "Bandingkan harga dan waktu, termurah dan tercepat ditandai"),
    ),
    Feature(
        Icons.Rounded.PersonSearch, Amber, "Cari talenta",
        "Temukan drafter dan engineer terbaik",
        "Lihat profil lengkap sebelum memilih, lalu undang langsung ke proyek Anda.",
        listOf("Filter disiplin, software, kota se-Indonesia, pengalaman, tarif", "Tampilan daftar atau grid", "Portofolio gambar dan hingga 3 paket tarif (harga, revisi, waktu)"),
    ),
    Feature(
        Icons.Rounded.Shield, Ok, "Rekber aman",
        "Dana ditahan sampai hasil diterima",
        "Pembayaran lewat Midtrans: virtual account bank, QRIS, atau e-wallet. Dana tidak langsung ke pekerja.",
        listOf("Dana dilepas saat pemberi kerja menerima hasil", "Diterima otomatis bila tidak ada respons 7 hari", "Ajukan sengketa bila ada masalah"),
    ),
    Feature(
        Icons.Rounded.Lock, BlueDeep, "Serah terima adil",
        "Preview dulu, file final terkunci",
        "Pekerja mengirim preview untuk dicek. File final (DWG, PDF) terkunci sampai dana dilepas.",
        listOf("Pemberi kerja bisa minta revisi hingga 3 kali", "File final terbuka otomatis setelah hasil diterima", "Aman untuk kedua pihak"),
    ),
    Feature(
        Icons.Rounded.Forum, Blue, "Pesan",
        "Diskusi langsung di aplikasi",
        "Chat dengan pemberi kerja atau pekerja, kirim gambar dan PDF.",
        listOf("Status pesan: pending, terkirim, diterima, dibaca", "Penanda pesan belum dibaca di menu", "Pemberitahuan otomatis setiap tahap proyek"),
    ),
    Feature(
        Icons.Rounded.NotificationsActive, Red, "Notifikasi",
        "Tidak ada yang terlewat",
        "Push notification untuk pesan, penawaran, pembayaran, hasil, revisi, dan pencairan dana.",
        listOf("Pekerja dapat notifikasi proyek baru yang cocok bidang/software", "Ketuk notifikasi untuk langsung membuka halamannya", "Angka penanda di menu Pekerjaan dan Pesan"),
    ),
    Feature(
        Icons.Rounded.AccountBalanceWallet, Teal, "Untuk pekerja",
        "Saldo dan tarik dana ke rekening",
        "Bayaran proyek masuk ke saldo Anda setelah hasil diterima, lalu bisa ditarik ke rekening bank.",
        listOf("Riwayat pemasukan dan penarikan", "Rekening divalidasi sebelum penarikan", "Status penarikan dikabari lewat notifikasi"),
    ),
)

private const val PREF_INTRO = "intro_seen"
fun introSeen(ctx: Context): Boolean = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(PREF_INTRO, false)
fun markIntroSeen(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(PREF_INTRO, true).apply()

/** Halaman perkenalan fitur: muncul saat aplikasi pertama dibuka, dan bisa dibuka lagi dari menu Akun. */
@Composable
fun FeatureIntro(onDone: () -> Unit) {
    val pager = rememberPagerState { FEATURES.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == FEATURES.lastIndex
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        HorizontalPager(pager, Modifier.weight(1f)) { i -> FeaturePage(FEATURES[i], i) }
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(FEATURES.size) { i ->
                    val on = i == pager.currentPage
                    val w by animateDpAsState(if (on) 22.dp else 8.dp, label = "dot")
                    val c by animateColorAsState(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, label = "dotc")
                    Box(Modifier.height(8.dp).width(w).clip(CircleShape).background(c))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!last) TextButton(onClick = onDone) { Text("Lewati") } else Spacer(Modifier.width(1.dp))
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.height(50.dp),
                ) {
                    Text(if (last) "Mulai sekarang" else "Lanjut", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun FeaturePage(f: Feature, index: Int) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp)).background(heroBrush).blueprintGrid()
        ) {
            Column(
                Modifier.fillMaxWidth().statusBarsPadding().padding(top = 36.dp, bottom = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("${index + 1} / ${FEATURES.size}", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium)
                Box(Modifier.size(132.dp).clip(RoundedCornerShape(40.dp)).background(Color.White.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(92.dp).clip(RoundedCornerShape(28.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                        Icon(f.icon, null, tint = f.color, modifier = Modifier.size(50.dp))
                    }
                }
                Text(f.eyebrow, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge)
            }
        }
        Column(Modifier.padding(horizontal = 24.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(f.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(f.desc, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            f.points.forEach { p ->
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = f.color, modifier = Modifier.size(20.dp).padding(top = 2.dp))
                    Text(p, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
