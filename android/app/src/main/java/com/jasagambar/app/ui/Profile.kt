package com.jasagambar.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil3.compose.AsyncImage
import com.jasagambar.app.data.Catalog
import com.jasagambar.app.data.PortfolioItem
import com.jasagambar.app.data.RatePackage
import com.jasagambar.app.data.MAX_RATE_PACKAGES
import com.jasagambar.app.data.ALERT_BIDANG
import com.jasagambar.app.data.ALERT_SOFTWARE
import com.jasagambar.app.data.ALERT_KEDUANYA
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import com.jasagambar.app.data.PrivateInfo
import com.jasagambar.app.data.ROLE_PEKERJA
import com.jasagambar.app.data.Repo
import com.jasagambar.app.data.UserProfile
import com.jasagambar.app.data.rupiah
import kotlinx.coroutines.launch

/** Formulir profil, dipakai saat daftar pertama kali dan saat ubah profil. */
@Composable
fun SetupProfile(role: String, existing: UserProfile?, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val user = Repo.auth.currentUser
    val p = existing ?: UserProfile(role = role, name = user?.displayName ?: "", photoUrl = user?.photoUrl?.toString() ?: "")
    val priv by remember { Repo.privateInfo(Repo.uid) }.collectAsState(initial = null)
    val pekerja = role == ROLE_PEKERJA

    var name by remember { mutableStateOf(p.name) }
    var city by remember { mutableStateOf(p.city) }
    var bio by remember { mutableStateOf(p.bio) }
    var headline by remember { mutableStateOf(p.headline) }
    var cats by remember { mutableStateOf(p.categories) }
    var discs by remember { mutableStateOf(p.disciplines) }
    var soft by remember { mutableStateOf(p.software) }
    var years by remember { mutableStateOf(if (p.years > 0) p.years.toString() else "") }
    // Profil lama hanya punya satu tarif: dijadikan paket pertama.
    val rates = remember {
        androidx.compose.runtime.mutableStateListOf<RateDraft>().apply {
            addAll(p.rates.map { RateDraft.of(it) }.ifEmpty { if (p.rate > 0) listOf(RateDraft(name = "Dasar", price = p.rate.toString())) else emptyList() })
            if (isEmpty() && role == ROLE_PEKERJA) add(RateDraft(name = "Dasar"))
        }
    }
    val pf = remember { androidx.compose.runtime.mutableStateListOf<PortfolioItem>().apply { addAll(p.portfolio) } }
    var addPf by remember { mutableStateOf(false) }
    var jobAlert by remember { mutableStateOf(if (existing == null) role == ROLE_PEKERJA else p.jobAlert) }
    var alertMode by remember { mutableStateOf(p.jobAlertMode) }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) toast(ctx, "Izin notifikasi ditolak. Aktifkan di Pengaturan HP > Aplikasi > JasaGambar > Notifikasi.")
    }
    var certs by remember { mutableStateOf(p.certs) }
    var company by remember { mutableStateOf(p.company) }
    var field by remember { mutableStateOf(p.field) }
    var phone by remember(priv) { mutableStateOf(priv?.phone ?: "") }
    var busy by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf(p.photoUrl) }
    var uploading by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            uploading = true
            scope.launch {
                try { photo = Repo.uploadPhoto(ctx, uri) }
                catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; toast(ctx, "Gagal mengunggah foto: ${errText(e)}") }
                uploading = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            if (existing != null) "Ubah profil" else if (pekerja) "Lengkapi profil pekerja" else "Lengkapi profil pemberi kerja",
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
        )
        AppCard(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Avatar(if (pekerja) name else company.ifBlank { name }, 84, photo, square = !pekerja)
                    if (uploading) CircularProgressIndicator(Modifier.size(32.dp), strokeWidth = 3.dp)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (pekerja) "Foto profil" else "Logo perusahaan", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (pekerja) "Wajah terlihat jelas membuat pemberi kerja lebih yakin memilih Anda."
                        else "Logo resmi membuat drafter dan engineer lebih yakin mengirim penawaran.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(enabled = !uploading, onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Rounded.PhotoCamera, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                        Text(if (photo.isBlank()) (if (pekerja) "Pilih foto" else "Unggah logo") else "Ganti")
                    }
                }
            }
        }
        OutlinedTextField(name, { name = it }, label = { Text("Nama lengkap") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        if (pekerja) {
            OutlinedTextField(headline, { headline = it }, label = { Text("Keahlian utama") }, placeholder = { Text("Contoh: Drafter elektrikal, spesialis panel") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Text("Bidang", style = MaterialTheme.typography.labelLarge)
            MultiPick(Catalog.categories, cats) { cats = it; discs = discs.filter { d -> it.any { c -> d in Catalog.disciplines[c].orEmpty() } } }
            val discOptions = cats.flatMap { Catalog.disciplines[it].orEmpty() }
            if (discOptions.isNotEmpty()) {
                Text("Disiplin", style = MaterialTheme.typography.labelLarge)
                MultiPick(discOptions, discs) { discs = it }
            }
            Text("Software yang dikuasai", style = MaterialTheme.typography.labelLarge)
            MultiPick(Catalog.software, soft) { soft = it }
            OutlinedTextField(years, { years = it.filter(Char::isDigit).take(2) }, label = { Text("Pengalaman (tahun)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            Text("Paket tarif (maks $MAX_RATE_PACKAGES)", style = MaterialTheme.typography.labelLarge)
            Text("Contoh: Dasar Rp 150.000/gambar, 1x revisi, 3 hari. Kosongkan semua paket bila tarif nego.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            rates.forEachIndexed { i, r ->
                RateEditor(i, r, onChange = { rates[i] = it }, onRemove = { rates.removeAt(i) })
            }
            if (rates.size < MAX_RATE_PACKAGES) OutlinedButton(onClick = { rates.add(RateDraft(name = listOf("Dasar", "Standar", "Lengkap").getOrElse(rates.size) { "" })) }) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Tambah paket")
            }
            OutlinedTextField(certs, { certs = it }, label = { Text("Sertifikasi (SKK, K3, dll.)") }, modifier = Modifier.fillMaxWidth())
        } else {
            OutlinedTextField(company, { company = it }, label = { Text("Nama perusahaan") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(field, { field = it }, label = { Text("Bidang usaha") }, placeholder = { Text("Contoh: Kontraktor MEP gedung komersial") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }
        CityField(city) { city = it }
        OutlinedTextField(phone, { phone = it.filter { c -> c.isDigit() || c == '+' }.take(16) }, label = { Text("Nomor HP / WhatsApp") }, supportingText = { Text("Tidak ditampilkan ke publik. Dipakai untuk tagihan rekber.") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
        OutlinedTextField(bio, { bio = it }, label = { Text(if (pekerja) "Tentang saya" else "Tentang perusahaan") }, modifier = Modifier.fillMaxWidth().height(130.dp))
        if (pekerja) JobAlertCard(jobAlert, alertMode, soft.isEmpty(), onToggle = { on ->
            jobAlert = on
            if (on && android.os.Build.VERSION.SDK_INT >= 33 &&
                androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) notifPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }) { alertMode = it }
        if (pekerja) {
            Text("Portofolio gambar", style = MaterialTheme.typography.labelLarge)
            Text("Unggah contoh gambar (foto/PDF) yang pernah Anda buat. Tersimpan saat Anda menekan ${if (existing != null) "Simpan" else "Mulai"}.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Portfolio(pf, onDelete = { pf.remove(it) })
            OutlinedButton(onClick = { addPf = true }) { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Tambah contoh gambar") }
        }

        Button(
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            onClick = {
                if (uploading) { toast(ctx, "Tunggu foto selesai diunggah."); return@Button }
                if (name.isBlank()) { toast(ctx, "Isi nama lengkap."); return@Button }
                if (!pekerja && company.isBlank()) { toast(ctx, "Isi nama perusahaan."); return@Button }
                if (pekerja && cats.isEmpty()) { toast(ctx, "Pilih minimal satu bidang."); return@Button }
                val packs = if (pekerja) rates.filter { !it.isBlank() } else emptyList()
                if (packs.any { (it.price.toLongOrNull() ?: 0) <= 0 }) { toast(ctx, "Isi harga untuk setiap paket tarif, atau hapus paket yang kosong."); return@Button }
                val ratePkgs = packs.mapIndexed { i, d -> d.toPackage(i) }
                busy = true
                scope.launch {
                    try {
                        // Data privat disimpan dulu: begitu profil tersimpan, layar ini langsung diganti.
                        Repo.savePrivate((priv ?: PrivateInfo()).copy(email = user?.email ?: priv?.email ?: "", phone = phone.trim()))
                        Repo.saveProfile(
                            p.copy(
                                role = role, photoUrl = photo, name = name.trim(), city = city.trim(), bio = bio.trim(),
                                headline = headline.trim(), categories = cats, disciplines = discs, software = soft,
                                years = years.toLongOrNull() ?: 0, rates = ratePkgs, rate = ratePkgs.minOfOrNull { it.price } ?: 0,
                                portfolio = if (pekerja) pf.toList() else p.portfolio, certs = certs.trim(),
                                jobAlert = pekerja && jobAlert, jobAlertMode = alertMode,
                                company = company.trim(), field = field.trim(),
                            )
                        )
                        // File portofolio yang dihapus di formulir ini ikut dihapus dari penyimpanan.
                        p.portfolio.filter { it !in pf }.forEach { Repo.deleteFile(it.path) }
                        toast(ctx, "Profil tersimpan")
                        onDone()
                    } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; toast(ctx, "Gagal menyimpan: ${errText(e)}") }
                    busy = false
                }
            },
        ) { Text(if (existing != null) "Simpan" else "Mulai") }
        if (existing == null) {
            TextButton(onClick = { scope.launch { signOut(ctx) } }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Batal dan keluar") }
        }
    }
    if (addPf) AddPortfolioDialog(onClose = { addPf = false }) { pf.add(it) }
}

@Composable
private fun JobAlertCard(on: Boolean, mode: String, noSoftware: Boolean, onToggle: (Boolean) -> Unit, onMode: (String) -> Unit) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Notifikasi pekerjaan baru", style = MaterialTheme.typography.titleSmall)
                    Text("Dapat push di HP saat ada proyek baru yang cocok dengan keahlian Anda. Ketuk notifikasinya untuk membuka proyek.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                androidx.compose.material3.Switch(checked = on, onCheckedChange = onToggle)
            }
            if (on) {
                listOf(
                    ALERT_BIDANG to "Cocok bidang/disiplin saya",
                    ALERT_SOFTWARE to "Cocok software yang saya kuasai",
                    ALERT_KEDUANYA to "Cocok bidang dan software sekaligus",
                ).forEach { (k, label) ->
                    Row(Modifier.fillMaxWidth().clickable { onMode(k) }, verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.RadioButton(selected = mode == k, onClick = { onMode(k) })
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (noSoftware && mode != ALERT_BIDANG) Text("Pilih software yang dikuasai di atas supaya pencocokan software berjalan.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/** Isian paket tarif di formulir (teks mentah, dikonversi saat simpan). */
data class RateDraft(val name: String = "", val price: String = "", val unit: String = "gambar", val revisions: String = "", val days: String = "", val desc: String = "") {
    fun isBlank() = price.isBlank() && desc.isBlank() && revisions.isBlank() && days.isBlank()
    fun toPackage(i: Int) = RatePackage(
        name = name.trim().ifBlank { "Paket ${i + 1}" }, price = price.toLongOrNull() ?: 0, unit = unit.trim().ifBlank { "gambar" },
        revisions = revisions.toLongOrNull() ?: 0, days = days.toLongOrNull() ?: 0, desc = desc.trim(),
    )
    companion object {
        fun of(r: RatePackage) = RateDraft(r.name, r.price.takeIf { it > 0 }?.toString() ?: "", r.unit, r.revisions.toString(), r.days.takeIf { it > 0 }?.toString() ?: "", r.desc)
    }
}

val RATE_UNITS = listOf("gambar", "lembar", "proyek", "m²", "jam")

@Composable
private fun RateEditor(i: Int, r: RateDraft, onChange: (RateDraft) -> Unit, onRemove: () -> Unit) {
    val num = KeyboardOptions(keyboardType = KeyboardType.Number)
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Paket ${i + 1}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                TextButton(onClick = onRemove) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
            }
            OutlinedTextField(r.name, { onChange(r.copy(name = it.take(30))) }, label = { Text("Nama paket") }, placeholder = { Text("Dasar / Standar / Lengkap") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(r.price, { onChange(r.copy(price = it.filter(Char::isDigit).take(10))) }, label = { Text("Harga (Rp)") }, singleLine = true, keyboardOptions = num, modifier = Modifier.weight(1.4f),
                    supportingText = { r.price.toLongOrNull()?.let { Text(rupiah(it)) } })
                Box(Modifier.weight(1f)) { Dropdown("Per", r.unit, RATE_UNITS) { onChange(r.copy(unit = it)) } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(r.revisions, { onChange(r.copy(revisions = it.filter(Char::isDigit).take(2))) }, label = { Text("Maks revisi (x)") }, singleLine = true, keyboardOptions = num, modifier = Modifier.weight(1f))
                OutlinedTextField(r.days, { onChange(r.copy(days = it.filter(Char::isDigit).take(3))) }, label = { Text("Waktu (hari)") }, singleLine = true, keyboardOptions = num, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(r.desc, { onChange(r.copy(desc = it.take(300))) }, label = { Text("Yang didapat") }, placeholder = { Text("Contoh: file DWG + PDF, gambar detail panel") }, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Daftar paket tarif untuk profil publik. */
@Composable
fun RatePackages(p: UserProfile) {
    val packs = p.rates.ifEmpty { if (p.rate > 0) listOf(RatePackage(name = "Tarif", price = p.rate)) else emptyList() }
    if (packs.isEmpty()) { Text("Tarif nego. Diskusikan lewat chat.", style = MaterialTheme.typography.bodySmall); return }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        packs.forEach { r ->
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(r.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text("${rupiah(r.price)}/${r.unit}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    val meta = listOfNotNull(
                        if (p.rates.isNotEmpty()) "Maks ${r.revisions}x revisi" else null,
                        r.days.takeIf { it > 0 }?.let { "$it hari" },
                    )
                    if (meta.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { meta.forEach { Tag(it) } }
                    if (r.desc.isNotBlank()) Text(r.desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun Account(me: UserProfile, nav: NavHostController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val priv by remember { Repo.privateInfo(Repo.uid) }.collectAsState(initial = null)
    var addPf by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }
    val pekerja = me.role == ROLE_PEKERJA

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(heroBrush).blueprintGrid()
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.clip(if (pekerja) CircleShape else RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.25f)).padding(3.dp)) { ProfileAvatar(me, 64) }
                    Column(Modifier.weight(1f)) {
                        Text(me.shownName(), style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text((if (pekerja) "Pekerja" else "Pemberi kerja") + if (me.city.isNotBlank()) " · ${me.city}" else "", color = Color.White.copy(alpha = 0.85f))
                        Text(priv?.email ?: Repo.auth.currentUser?.email ?: "", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { nav.navigate(Routes.EDIT_PROFILE) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Blue),
                    ) { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Ubah profil") }
                    if (pekerja) OutlinedButton(
                        onClick = { nav.navigate(Routes.talent(me.id)) },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    ) { Text("Profil publik") }
                }
            }
        }
        if (pekerja) {
            WalletSection(priv ?: PrivateInfo())
            Section("Portofolio gambar") {
                Text("Unggah contoh gambar atau PDF yang pernah Anda buat.", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { addPf = true }) { Text("Tambah contoh gambar") }
                Portfolio(me.portfolio, onDelete = { item -> scope.launch { runCatching { Repo.removePortfolio(item) }.onFailure { if (it !is kotlinx.coroutines.CancellationException) toast(ctx, errText(it)) } } })
            }
        } else {
            Section("Data perusahaan") {
                Text("Penanggung jawab: ${me.name}")
                Text("Bidang: ${me.field.ifBlank { "-" }}")
                if (me.bio.isNotBlank()) Text(me.bio)
            }
        }
        val admin by androidx.compose.runtime.produceState(false) { value = Repo.isAdmin() }
        if (admin) {
            val disputes by remember { Repo.disputes() }.collectAsState(initial = emptyList())
            Section("Sengketa (admin)") {
                if (disputes.isEmpty()) Text("Tidak ada sengketa terbuka.", style = MaterialTheme.typography.bodySmall)
                disputes.forEach { d -> ProjectCard(d) { nav.navigate(Routes.project(d.id)) } }
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { nav.navigate(Routes.INTRO) }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Kenali fitur aplikasi")
        }
        OutlinedButton(
            onClick = { scope.launch { signOut(ctx) } }, modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
        ) { Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Keluar") }
        TextButton(onClick = { askDelete = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Hapus akun", color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(30.dp))
    }

    if (addPf) AddPortfolioDialog(onClose = { addPf = false }) { Repo.addPortfolio(me, it) }
    if (askDelete) DeleteAccountDialog { askDelete = false }
}

@Composable
fun Portfolio(items: List<PortfolioItem>, onDelete: ((PortfolioItem) -> Unit)? = null) {
    val ctx = LocalContext.current
    if (items.isEmpty()) { Text("Belum ada contoh gambar.", style = MaterialTheme.typography.bodySmall); return }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { item ->
            AppCard(onClick = { openUrl(ctx, item.url) }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isImageFile(item.type, item.name)) {
                        AsyncImage(model = item.url, contentDescription = item.title, contentScale = ContentScale.Crop, modifier = Modifier.size(84.dp).clip(RoundedCornerShape(14.dp)))
                    } else {
                        Tag(item.name.substringAfterLast('.', "FILE").uppercase())
                    }
                    Column(Modifier.weight(1f)) {
                        Text(item.title, fontWeight = FontWeight.SemiBold)
                        if (item.desc.isNotBlank()) Text(item.desc, style = MaterialTheme.typography.bodySmall)
                    }
                    if (onDelete != null) TextButton(onClick = { onDelete(item) }) { Text("Hapus") }
                }
            }
        }
    }
}

@Composable
private fun AddPortfolioDialog(onClose: () -> Unit, onAdded: suspend (PortfolioItem) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var uri by remember { mutableStateOf<android.net.Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri = it }
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("Tambah contoh gambar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Judul") }, singleLine = true)
                OutlinedTextField(desc, { desc = it }, label = { Text("Keterangan") })
                OutlinedButton(onClick = { picker.launch(arrayOf("image/*", "application/pdf")) }) { Text(if (uri == null) "Pilih file" else "File dipilih") }
                if (busy) Text("Mengunggah…")
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && uri != null && title.isNotBlank(), onClick = {
                busy = true
                scope.launch {
                    try {
                        val f = Repo.upload(ctx, uri!!, "portfolio")
                        onAdded(PortfolioItem(f.url, f.path, f.name, f.type, title.trim(), desc.trim()))
                        onClose()
                    } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; toast(ctx, "Gagal: ${errText(e)}") }
                    busy = false
                }
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = !busy) { Text("Batal") } },
    )
}

@Composable
private fun DeleteAccountDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var sure by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("Hapus akun?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Profil, foto, portofolio, data rekening, penawaran yang belum dipilih, proyek yang belum dibayar, dan semua chat Anda akan dihapus permanen.")
                Text("Catatan transaksi yang sudah dibayar tetap disimpan untuk keperluan hukum, tanpa nama dan foto Anda.", style = MaterialTheme.typography.bodySmall)
                Text("Akun tidak bisa dihapus bila masih ada proyek berjalan, saldo, atau penarikan yang diproses.", style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(checked = sure, onCheckedChange = { sure = it }, enabled = !busy)
                    Text("Saya mengerti, data tidak bisa dikembalikan.")
                }
                if (busy) Text("Menghapus…")
            }
        },
        confirmButton = {
            TextButton(enabled = sure && !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        Repo.deleteAccount()
                        toast(ctx, "Akun Anda sudah dihapus.")
                        signOut(ctx)
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        toast(ctx, errText(e))
                        busy = false
                    }
                }
            }) { Text("Hapus permanen", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = !busy) { Text("Batal") } },
    )
}

/** Ringkasan tarif untuk kartu talenta. */
fun rateText(p: UserProfile): String {
    val min = p.rates.minByOrNull { it.price }
    return when {
        min != null -> "Mulai ${rupiah(min.price)}/${min.unit}"
        p.rate > 0 -> "Mulai ${rupiah(p.rate)}"
        else -> "Tarif nego"
    }
}

