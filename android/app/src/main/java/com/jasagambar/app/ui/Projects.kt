package com.jasagambar.app.ui

import androidx.compose.runtime.LaunchedEffect
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Download
import com.jasagambar.app.data.Delivery
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.produceState
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.jasagambar.app.data.Catalog
import com.jasagambar.app.data.FileRef
import com.jasagambar.app.data.Offer
import com.jasagambar.app.data.Project
import com.jasagambar.app.data.ROLE_PEKERJA
import com.jasagambar.app.data.ROLE_PEMBERI
import com.jasagambar.app.data.Repo
import com.jasagambar.app.data.UserProfile
import com.jasagambar.app.data.rupiah
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@Composable
fun ProjectList(me: UserProfile, nav: NavHostController) {
    val all by remember { Repo.openProjects() }.collectAsState(initial = null)
    var cat by remember { mutableStateOf("") }
    var q by remember { mutableStateOf("") }
    var disc by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("") }
    var budget by remember { mutableStateOf(BUDGET_RANGES.first()) }
    var sort by remember { mutableStateOf(PROJECT_SORTS.first()) }
    var grid by rememberGridView("proyek")
    val discOptions = listOf("Semua disiplin") + (if (cat.isBlank()) Catalog.disciplines.values.flatten() else Catalog.disciplines[cat].orEmpty())
    val typeOptions = listOf("Semua jenis") + (if (cat.isBlank()) Catalog.jobTypes.values.flatten() else Catalog.jobTypes[cat].orEmpty()).distinct()
    val filtered = disc.isNotBlank() || type.isNotBlank() || budget != BUDGET_RANGES.first() || sort != PROJECT_SORTS.first()
    val list = all.orEmpty().filter {
        (cat.isBlank() || it.category == cat) &&
            (disc.isBlank() || it.discipline == disc) &&
            (type.isBlank() || it.jobType == type) &&
            budget.has(it.budget) &&
            (q.isBlank() || listOf(it.title, it.scope, it.jobType, it.discipline, it.ownerName).joinToString(" ").contains(q, ignoreCase = true))
    }.let { l ->
        when (sort) {
            "Budget tertinggi" -> l.sortedByDescending { it.budget }
            "Budget terendah" -> l.sortedBy { it.budget }
            "Tenggat terdekat" -> l.sortedBy { deadlineKey(it.deadline) }
            "Penawaran paling sedikit" -> l.sortedBy { it.offerCount }
            else -> l.sortedByDescending { it.createdAt }
        }
    }
    val pemberi = me.role == ROLE_PEMBERI
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                HeroHeader(
                    eyebrow = "Halo, ${me.shownName().substringBefore(' ')}",
                    title = if (pemberi) "Temukan pekerja untuk proyek Anda" else "Proyek gambar terbuka",
                    subtitle = "${all.orEmpty().size} proyek sedang mencari pekerja",
                ) {
                    Spacer(Modifier.height(10.dp))
                    SearchBox(q, { q = it }, "Cari judul atau lingkup")
                }
            }
            item { CategoryChips(cat, Modifier.padding(horizontal = 16.dp)) { cat = it; disc = ""; type = "" } }
            item {
                FilterRow {
                    SortPill(sort, PROJECT_SORTS) { sort = it }
                    FilterPill("Disiplin", disc, discOptions) { disc = if (it == discOptions.first()) "" else it }
                    FilterPill("Jenis pekerjaan", type, typeOptions) { type = if (it == typeOptions.first()) "" else it }
                    FilterPill("Budget", budget.label, BUDGET_RANGES.map { it.label }) { l -> budget = BUDGET_RANGES.first { it.label == l } }
                    if (filtered) ResetPill { disc = ""; type = ""; budget = BUDGET_RANGES.first(); sort = PROJECT_SORTS.first() }
                }
            }
            if (all != null && all!!.isNotEmpty()) item { CountViewRow("${list.size} proyek", grid) { grid = it } }
            when {
                all == null -> item { Empty("Memuat proyek…", Icons.Rounded.HourglassTop) }
                list.isEmpty() -> item {
                    Empty(
                        if (all!!.isEmpty()) (if (pemberi) "Belum ada proyek terbuka. Pasang proyek pertama Anda." else "Belum ada proyek terbuka. Cek lagi nanti.") else "Tidak ada proyek yang cocok.",
                        Icons.Rounded.Architecture,
                    )
                }
                grid -> items(list.chunked(2), key = { r -> r.joinToString { it.id } }) { r -> GridRow(r) { p -> ProjectGridCard(p) { nav.navigate(Routes.project(p.id)) } } }
                else -> items(list, key = { it.id }) { p -> Box(Modifier.padding(horizontal = 16.dp)) { ProjectCard(p) { nav.navigate(Routes.project(p.id)) } } }
            }
        }
        if (pemberi) {
            ExtendedFloatingActionButton(
                onClick = { nav.navigate(Routes.post()) },
                icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Pasang proyek") },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
            )
        }
    }
}

val PROJECT_SORTS = listOf("Terbaru", "Budget tertinggi", "Budget terendah", "Tenggat terdekat", "Penawaran paling sedikit")

@Composable
fun CategoryChips(selected: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.padding(top = 4.dp)) {
        item { CatChip("Semua", Icons.Rounded.GridView, MaterialTheme.colorScheme.primary, selected.isBlank()) { onChange("") } }
        items(Catalog.categories) { c -> CatChip(c, categoryIcon(c), categoryColor(c), selected == c) { onChange(c) } }
    }
}

@Composable
private fun CatChip(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: androidx.compose.ui.graphics.Color, on: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(50),
        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (on) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (on) 4.dp else 0.dp,
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, tint = if (on) MaterialTheme.colorScheme.onPrimary else color, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun ProjectCard(p: Project, onClick: () -> Unit) {
    AppCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(categoryIcon(p.category), categoryColor(p.category), 46)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(p.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                    Text(listOf(p.category, p.discipline, p.jobType).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                StatusBadge(p.status)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Budget", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(rupiah(p.budget), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Meta(Icons.Rounded.CalendarMonth, tanggal(p.deadline))
                    Meta(Icons.Rounded.Groups, "${p.offerCount} penawaran")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Avatar(p.ownerName.ifBlank { "Pemberi kerja" }, 24, p.ownerPhoto, square = true)
                Text(p.ownerName.ifBlank { "Pemberi kerja" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

/** Kartu ringkas untuk tampilan grid (2 kolom). */
@Composable
fun ProjectGridCard(p: Project, onClick: () -> Unit) {
    AppCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(categoryIcon(p.category), categoryColor(p.category), 34)
                Spacer(Modifier.weight(1f))
                Text(p.category, style = MaterialTheme.typography.labelSmall, color = categoryColor(p.category), fontWeight = FontWeight.Bold)
            }
            Text(p.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, minLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(p.jobType.ifBlank { p.discipline }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(rupiah(p.budget), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1)
            Meta(Icons.Rounded.CalendarMonth, tanggal(p.deadline))
            Meta(Icons.Rounded.Groups, "${p.offerCount} penawaran")
        }
    }
}

@Composable
fun ProjectDetail(id: String, me: UserProfile, nav: NavHostController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val p by remember(id) { Repo.project(id) }.collectAsState(initial = null)
    val project = p ?: run { Column(Modifier.safeDrawingPadding()) { BackBar("Proyek", nav); Loading() }; return }
    val mine = project.ownerId == Repo.uid
    val assigned = project.freelancerId == Repo.uid
    LaunchedEffect(project.id, project.offerCount) { if (mine) SeenOffers.mark(ctx, project.id, project.offerCount) }
    val canSeeOffers = mine || me.role == ROLE_PEKERJA
    val offers by remember(id, canSeeOffers, mine) {
        if (mine) Repo.offers(id) else flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val myOffers by remember { if (me.role == ROLE_PEKERJA) Repo.myOffers() else flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val myOffer = myOffers.firstOrNull { it.projectId == id }
    val party = mine || assigned
    val deliveries by remember(id, party) { if (party) Repo.deliveries(id) else flowOf(emptyList()) }.collectAsState(initial = emptyList())

    var offerDlg by remember { mutableStateOf(false) }
    var deliverDlg by remember { mutableStateOf(false) }
    var revisiDlg by remember { mutableStateOf(false) }
    var disputeDlg by remember { mutableStateOf(false) }
    val isAdmin by produceState(false, project.status) { if (project.status == "sengketa") value = Repo.isAdmin() }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun act(block: suspend () -> Unit) {
        busy = true
        scope.launch {
            try { block() } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; toast(ctx, errText(e)) }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BackBar("Detail proyek", nav)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(categoryIcon(project.category), categoryColor(project.category), 52)
                Tags(listOfNotNull(project.category, project.discipline.ifBlank { null }, project.jobType.ifBlank { null }))
                if (project.software.isNotEmpty()) Text("Software: ${project.software.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(project.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                StatusBadge(project.status)
            }
            val owner by remember(project.ownerId) { Repo.profile(project.ownerId) }.collectAsState(initial = null)
            AppCard(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    owner?.let { ProfileAvatar(it, 48) } ?: Avatar(project.ownerName, 48, project.ownerPhoto, square = true)
                    Column(Modifier.weight(1f)) {
                        Text("Dipasang oleh", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(owner?.shownName() ?: project.ownerName, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        val sub = listOf(owner?.field.orEmpty(), owner?.city.orEmpty()).filter { it.isNotBlank() }.joinToString(" · ")
                        if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
            Steps(project.status)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoBox("Budget", rupiah(project.budget), Modifier.weight(1f), Icons.Rounded.Payments)
                InfoBox("Deadline", tanggal(project.deadline), Modifier.weight(1f), Icons.Rounded.CalendarMonth)
            }
            Section("Lingkup pekerjaan") { Text(project.scope) }
            Section("File referensi") {
                if (project.files.isEmpty()) Text("Tidak ada file.", style = MaterialTheme.typography.bodySmall) else FileList(project.files, ctx)
            }

            if (project.freelancerId.isNotBlank()) {
                Section("Kesepakatan dan rekber") {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Harga ${rupiah(project.agreedPrice)} · ${project.agreedDays} hari · revisi ke-${project.revisions}")
                            Text("Status dana: ${Catalog.escrowLabel[project.escrow.status] ?: project.escrow.status}", fontWeight = FontWeight.SemiBold)
                            if (project.escrow.amount > 0) Text("Tagihan ${rupiah(project.escrow.amount)} (termasuk biaya layanan ${rupiah(project.escrow.fee)})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // ----- tenggat otomatis -----
            val party0 = mine || assigned
            if (party0 && project.status == "review" && project.reviewAt > 0) {
                Notice(Icons.Rounded.Schedule, Blue,
                    "Diterima otomatis ${waktu(project.reviewAt + Catalog.AUTO_ACCEPT_DAYS * Catalog.DAY_MS)} bila pemberi kerja tidak menerima, meminta revisi, atau mengajukan sengketa.")
            }
            if (party0 && project.status == "menunggu_pembayaran" && project.chosenAt > 0) {
                Notice(Icons.Rounded.Schedule, Amber,
                    "Setor dana rekber sebelum ${waktu(project.chosenAt + Catalog.PAY_DEADLINE_DAYS * Catalog.DAY_MS)}. Lewat dari itu, pilihan penawaran dibatalkan dan proyek dibuka lagi.")
            }
            if (project.autoAccepted) Notice(Icons.Rounded.CheckCircle, Teal, "Hasil diterima otomatis karena tidak ada tanggapan dalam ${Catalog.AUTO_ACCEPT_DAYS} hari.")
            project.dispute?.takeIf { it.at > 0 }?.let { d ->
                Section("Sengketa") {
                    Surface(color = Red.copy(alpha = 0.08f), shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Red.copy(alpha = 0.25f))) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Diajukan oleh ${if (d.role == ROLE_PEMBERI) "pemberi kerja" else "pekerja"} · ${waktu(d.at)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(d.reason)
                            if (d.resolvedAt > 0) {
                                HorizontalDivider()
                                Text("Keputusan admin: ${d.workerPercent}% untuk pekerja", fontWeight = FontWeight.SemiBold)
                                if (project.escrow.workerAmount > 0) Text("${rupiah(project.escrow.workerAmount)} masuk ke saldo pekerja", style = MaterialTheme.typography.bodySmall)
                                if (project.escrow.refundAmount > 0) Text("${rupiah(project.escrow.refundAmount)} dikembalikan ke pemberi kerja dalam 7 hari kerja", style = MaterialTheme.typography.bodySmall)
                                if (d.note.isNotBlank()) Text("Catatan: ${d.note}", style = MaterialTheme.typography.bodySmall)
                            } else {
                                Text("Dana ditahan sampai admin JasaGambar memutuskan. Lanjutkan diskusi lewat chat dan lampirkan bukti.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (isAdmin && project.status == "sengketa") AdminDisputePanel(project) { pct, note -> act { Repo.resolveDispute(project.id, pct, note); toast(ctx, "Keputusan tersimpan") } }
                }
            }

            // ----- aksi -----
            Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (mine) {
                    when (project.status) {
                        "terbuka" -> OutlinedButton(onClick = { nav.navigate(Routes.post(project.id)) }, modifier = Modifier.fillMaxWidth()) { Text("Ubah proyek") }
                        "menunggu_pembayaran" -> {
                            Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                                act { val link = Repo.escrowLink(project.id); if (link.isNotBlank()) openUrl(ctx, link) else toast(ctx, "Link pembayaran belum tersedia.") }
                            }) { Text("Bayar ke rekber") }
                            OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                                act {
                                    val s = Repo.checkPayment(project.id)
                                    toast(ctx, if (s == "paid") "Pembayaran diterima. Pekerjaan dimulai." else "Pembayaran belum terdeteksi.")
                                }
                            }) { Text("Saya sudah bayar, cek status") }
                        }
                        "review" -> {
                            Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                                confirm = "Terima hasil? Dana rekber langsung masuk ke saldo pekerja dan tidak bisa dibatalkan. Setelah itu file final terbuka untuk Anda unduh." to { act { Repo.releaseEscrow(project.id); toast(ctx, "Proyek selesai. Dana sudah masuk ke saldo pekerja.") } }
                            }) { Text("Terima hasil dan bayar pekerja") }
                            if (project.revisions < Catalog.MAX_REVISIONS) {
                                OutlinedButton(enabled = !busy, onClick = { revisiDlg = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Minta revisi (sisa ${Catalog.MAX_REVISIONS - project.revisions})")
                                }
                            } else {
                                Text("Batas ${Catalog.MAX_REVISIONS} revisi sudah tercapai. Bila hasil belum sesuai, ajukan sengketa.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (project.freelancerId.isNotBlank()) OutlinedButton(onClick = { nav.navigate(Routes.chat(project.freelancerId)) }, modifier = Modifier.fillMaxWidth()) { Text("Chat pekerja") }
                    if (project.status == "terbuka" || (project.status == "menunggu_pembayaran" && project.escrow.status != "ditahan")) {
                        TextButton(onClick = {
                            confirm = "Batalkan proyek ini?" to { act { Repo.updateProject(project.id, mapOf("status" to "dibatalkan")) } }
                        }) { Text("Batalkan proyek") }
                    }
                } else if (me.role == ROLE_PEKERJA) {
                    if (project.status == "terbuka") Button(onClick = { offerDlg = true }, modifier = Modifier.fillMaxWidth()) { Text(if (myOffer == null) "Kirim penawaran" else "Ubah penawaran") }
                    if (assigned && project.status in listOf("dikerjakan", "revisi")) {
                        Button(onClick = { deliverDlg = true }, modifier = Modifier.fillMaxWidth()) { Text(if (project.status == "revisi") "Kirim hasil revisi" else "Kirim hasil gambar") }
                    }
                    if (assigned && project.status == "menunggu_pembayaran") Text("Menunggu pemberi kerja menyetor dana ke rekber. Mulai kerjakan setelah status berubah menjadi Dikerjakan.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { nav.navigate(Routes.chat(project.ownerId)) }, modifier = Modifier.fillMaxWidth()) { Text("Chat pemberi kerja") }
                }
                if ((mine || assigned) && project.status in listOf("dikerjakan", "review", "revisi") && project.escrow.status == "ditahan") {
                    TextButton(onClick = { disputeDlg = true }, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = Red)) {
                        Icon(Icons.Rounded.Gavel, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Ajukan sengketa")
                    }
                }
            }

            if (myOffer != null && !mine) {
                Section("Penawaran Anda") {
                    Text("${rupiah(myOffer.price)} · ${myOffer.days} hari · ${Catalog.offerLabel[myOffer.status] ?: myOffer.status}", fontWeight = FontWeight.SemiBold)
                    if (myOffer.note.isNotBlank()) Text(myOffer.note)
                }
            }

            if (mine) {
                val sorted = offers.sortedBy { it.price }
                val minPrice = sorted.minOfOrNull { it.price }
                val minDays = sorted.minOfOrNull { it.days }
                Section("Bandingkan penawaran (${offers.size})") {
                    if (sorted.isEmpty()) Text("Belum ada penawaran. Undang pekerja dari tab Talenta.", style = MaterialTheme.typography.bodySmall)
                    sorted.forEach { o ->
                        OfferRow(o, o.price == minPrice && sorted.size > 1, o.days == minDays && sorted.size > 1,
                            canChoose = project.status == "terbuka" && o.status == "menunggu",
                            onProfile = { nav.navigate(Routes.talent(o.freelancerId)) },
                            onChat = { nav.navigate(Routes.chat(o.freelancerId)) },
                            onChoose = {
                                confirm = "Pilih ${o.freelancerName} dengan harga ${rupiah(o.price)} dan waktu ${o.days} hari? Setelah itu Anda diminta menyetor dana ke rekber." to {
                                    act { Repo.chooseOffer(project, o, offers) }
                                }
                            })
                    }
                }
            }

            if (party) {
                Section("Riwayat hasil dan revisi") {
                    if (deliveries.isEmpty()) Text("Belum ada hasil yang dikirim.", style = MaterialTheme.typography.bodySmall)
                    deliveries.forEach { d ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Text((if (d.kind == "revisi") "Permintaan revisi" else "Hasil dikirim") + " · " + waktu(d.at), fontWeight = FontWeight.SemiBold)
                            if (d.note.isNotBlank()) Text(d.note)
                            if (d.kind == "hasil" && d.finals.isNotEmpty() && d.files.isNotEmpty()) Text("Preview", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FileList(d.files, ctx)
                            if (d.finals.isNotEmpty()) FinalFiles(d, project, mine)
                            HorizontalDivider(Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (disputeDlg) UploadNoteDialog("Ajukan sengketa", "Jelaskan masalahnya (minimal 10 karakter)", requireNote = true, allowFiles = false, onClose = { disputeDlg = false }) { note, _ ->
        Repo.openDispute(project.id, note)
    }
    if (offerDlg) OfferDialog(project, me, myOffer) { offerDlg = false }
    if (deliverDlg) DeliverDialog(project) { deliverDlg = false }
    if (revisiDlg) UploadNoteDialog("Minta revisi", "Apa yang perlu diperbaiki?", requireNote = true, onClose = { revisiDlg = false }) { note, files -> Repo.requestRevision(project, note, files) }
    confirm?.let { (text, action) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { confirm = null; action() }) { Text("Ya, lanjutkan") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Batal") } },
        )
    }
}

@Composable
private fun OfferRow(o: Offer, cheapest: Boolean, fastest: Boolean, canChoose: Boolean, onProfile: () -> Unit, onChat: () -> Unit, onChoose: () -> Unit) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.clickable(onClick = onProfile)) {
                Avatar(o.freelancerName, 40, o.freelancerPhoto)
                Text(o.freelancerName, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(Catalog.offerLabel[o.status] ?: o.status, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column { Text(rupiah(o.price), fontWeight = FontWeight.Bold); if (cheapest) Text("Termurah", color = Ok, fontSize = 12.sp) }
                Column { Text("${o.days} hari", fontWeight = FontWeight.Bold); if (fastest) Text("Tercepat", color = Ok, fontSize = 12.sp) }
            }
            if (o.note.isNotBlank()) Text(o.note, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (canChoose) Button(onClick = onChoose) { Text("Pilih") }
                OutlinedButton(onClick = onChat) { Text("Chat") }
            }
        }
    }
}

@Composable
private fun OfferDialog(p: Project, me: UserProfile, existing: Offer?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var price by remember { mutableStateOf((existing?.price ?: p.budget).takeIf { it > 0 }?.toString() ?: "") }
    var days by remember { mutableStateOf(existing?.days?.toString() ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("Penawaran Anda") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Budget ${rupiah(p.budget)} · deadline ${tanggal(p.deadline)}", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(price, { price = it.filter(Char::isDigit).take(11) }, label = { Text("Harga (Rp)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(days, { days = it.filter(Char::isDigit).take(3) }, label = { Text("Waktu pengerjaan (hari)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(note, { note = it.take(1500) }, label = { Text("Catatan: pendekatan, software, jumlah revisi") }, modifier = Modifier.height(120.dp))
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                val pr = price.toLongOrNull() ?: 0; val d = days.toLongOrNull() ?: 0
                if (pr <= 0 || d <= 0) { toast(ctx, "Isi harga dan waktu pengerjaan."); return@TextButton }
                busy = true
                scope.launch {
                    try { Repo.sendOffer(p, me, pr, d, note.trim(), existing); toast(ctx, "Penawaran terkirim"); onClose() }
                    catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; toast(ctx, errText(e)) }
                    busy = false
                }
            }) { Text("Kirim") }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = !busy) { Text("Batal") } },
    )
}

/** File final: pekerja melihat namanya; pemberi kerja melihat gembok sampai proyek selesai, lalu bisa mengunduh. */
@Composable
private fun FinalFiles(d: Delivery, p: Project, owner: Boolean) {
    val ctx = LocalContext.current
    val done = p.status == "selesai"
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("File final", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        d.finals.forEach { f ->
            val url = d.finalUrl(f)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (url.isNotBlank()) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                onClick = { if (url.isNotBlank()) openUrl(ctx, url) },
                enabled = url.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(if (url.isNotBlank()) Icons.Rounded.Download else Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Column(Modifier.weight(1f)) {
                        Text(f.name, maxLines = 1, style = MaterialTheme.typography.bodyMedium)
                        if (f.size > 0) Text(ukuran(f.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        val hint = when {
            done && d.finalUrls.isEmpty() -> "Membuka kunci file…"
            done -> null
            owner -> "Terkunci. File final bisa diunduh setelah Anda menerima hasil dan dana dilepas ke pekerja."
            else -> "Terkunci untuk pemberi kerja sampai hasil diterima dan dana dilepas ke Anda."
        }
        if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun ukuran(b: Long): String = when {
    b >= 1_048_576 -> String.format(java.util.Locale.US, "%.1f MB", b / 1_048_576.0)
    b >= 1024 -> "${b / 1024} KB"
    else -> "$b B"
}

/** Kirim hasil: preview (bisa dicek sekarang) + file final (terkunci sampai dana dilepas). */
@Composable
private fun DeliverDialog(p: Project, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }
    var previews by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var finals by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    val pickPreview = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { previews = previews + it }
    val pickFinal = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { finals = finals + it }
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text(if (p.status == "revisi") "Kirim hasil revisi" else "Kirim hasil gambar") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("1. File preview", style = MaterialTheme.typography.titleSmall)
                Text("Langsung bisa dibuka pemberi kerja untuk dicek. Sebaiknya PDF/gambar dengan watermark \"PREVIEW\" atau resolusi rendah.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { pickPreview.launch(arrayOf("application/pdf", "image/*")) }) { Text("Pilih file preview (${previews.size})") }
                PickedFiles(previews) { u -> previews = previews - u }
                Text("2. File final (terkunci)", style = MaterialTheme.typography.titleSmall)
                Text("Misalnya DWG + PDF bersih. Pemberi kerja hanya melihat nama file sampai ia menerima hasil dan dana rekber dilepas ke Anda.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { pickFinal.launch(arrayOf("*/*")) }) { Icon(Icons.Rounded.Lock, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Pilih file final (${finals.size})") }
                PickedFiles(finals) { u -> finals = finals - u }
                OutlinedTextField(note, { note = it.take(2000) }, label = { Text("Catatan untuk pemberi kerja") }, modifier = Modifier.fillMaxWidth().height(110.dp))
                if (busy) Text("Mengunggah dan mengirim…")
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                if (finals.isEmpty()) { toast(ctx, "Lampirkan file final (mis. DWG dan PDF). File ini terkunci sampai dana dilepas."); return@TextButton }
                busy = true
                scope.launch {
                    try {
                        val pv = previews.map { Repo.upload(ctx, it, "files") }
                        val fn = finals.map { Repo.uploadFinal(ctx, it, p.id) }
                        Repo.deliver(p, note.trim(), pv, fn)
                        toast(ctx, "Hasil terkirim"); onClose()
                    } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; toast(ctx, errText(e)) }
                    busy = false
                }
            }) { Text("Kirim") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onClose) { Text("Batal") } },
    )
}

@Composable
fun UploadNoteDialog(title: String, noteLabel: String, requireNote: Boolean, allowFiles: Boolean = true, onClose: () -> Unit, onSubmit: suspend (String, List<FileRef>) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }
    var uris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris = uris + it }
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(note, { note = it.take(2000) }, label = { Text(noteLabel) }, modifier = Modifier.height(120.dp))
                if (allowFiles) OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Lampirkan file (${uris.size})") }
                if (allowFiles) PickedFiles(uris) { u -> uris = uris - u }
                if (busy) Text("Mengunggah dan mengirim…")
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                if (requireNote && note.isBlank()) { toast(ctx, "Isi catatan."); return@TextButton }
                if (!allowFiles && note.trim().length < 10) { toast(ctx, "Tulis minimal 10 karakter."); return@TextButton }
                if (note.isBlank() && uris.isEmpty()) { toast(ctx, "Lampirkan file atau tulis catatan."); return@TextButton }
                busy = true
                scope.launch {
                    try {
                        val files = uris.map { Repo.upload(ctx, it, "files") }
                        onSubmit(note.trim(), files)
                        toast(ctx, "Terkirim"); onClose()
                    } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; toast(ctx, errText(e)) }
                    busy = false
                }
            }) { Text("Kirim") }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = !busy) { Text("Batal") } },
    )
}

@Composable
fun PostProject(editId: String, me: UserProfile, nav: NavHostController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val existing by remember(editId) { if (editId.isNotBlank()) Repo.project(editId) else flowOf(null) }.collectAsState(initial = null)
    if (editId.isNotBlank() && existing == null) { Column(Modifier.safeDrawingPadding()) { BackBar("Ubah proyek", nav); Loading() }; return }
    val e = existing
    var title by remember(e) { mutableStateOf(e?.title ?: "") }
    var cat by remember(e) { mutableStateOf(e?.category ?: "MEP") }
    var disc by remember(e) { mutableStateOf(e?.discipline ?: "") }
    var type by remember(e) { mutableStateOf(e?.jobType ?: "") }
    var soft by remember(e) { mutableStateOf(e?.software ?: emptyList()) }
    var scope_ by remember(e) { mutableStateOf(e?.scope ?: "") }
    var budget by remember(e) { mutableStateOf(e?.budget?.takeIf { it > 0 }?.toString() ?: "") }
    var deadline by remember(e) { mutableStateOf(e?.deadline ?: "") }
    var files by remember(e) { mutableStateOf(e?.files ?: emptyList()) }
    var newUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { newUris = newUris + it }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BackBar(if (e == null) "Pasang proyek" else "Ubah proyek", nav)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(title, { title = it.take(120) }, label = { Text("Judul pekerjaan") }, placeholder = { Text("Contoh: Wiring diagram panel LVMDP gedung 4 lantai") }, modifier = Modifier.fillMaxWidth())
            Text("Bidang", style = MaterialTheme.typography.labelLarge)
            SinglePick(Catalog.categories, cat) { cat = it; disc = ""; type = "" }
            Dropdown("Disiplin", disc, Catalog.disciplines[cat].orEmpty()) { disc = it }
            Dropdown("Jenis pekerjaan", type, Catalog.jobTypes[cat].orEmpty()) { type = it }
            Text("Software yang dibutuhkan (opsional)", style = MaterialTheme.typography.labelLarge)
            MultiPick(Catalog.software, soft) { soft = it }
            OutlinedTextField(scope_, { scope_ = it.take(4000) }, label = { Text("Lingkup pekerjaan") }, supportingText = { Text("Jumlah gambar, standar, format file, data yang sudah tersedia") }, modifier = Modifier.fillMaxWidth().height(160.dp))
            OutlinedTextField(budget, { budget = it.filter(Char::isDigit).take(11) }, label = { Text("Budget (Rp)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            OutlinedButton(onClick = { pickDate(ctx, deadline) { deadline = it } }, modifier = Modifier.fillMaxWidth()) {
                Text(if (deadline.isBlank()) "Pilih deadline" else "Deadline: ${tanggal(deadline)}")
            }
            Text("File referensi", style = MaterialTheme.typography.labelLarge)
            if (files.isNotEmpty()) FileList(files, ctx) { f -> files = files - f }
            PickedFiles(newUris) { u -> newUris = newUris - u }
            OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Tambah file (denah, gambar arsitek, data beban)") }
            Button(
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                onClick = {
                    val b = budget.toLongOrNull() ?: 0
                    if (title.isBlank() || scope_.isBlank() || disc.isBlank() || type.isBlank() || b <= 0 || deadline.isBlank()) {
                        toast(ctx, "Lengkapi judul, disiplin, jenis pekerjaan, lingkup, budget, dan deadline."); return@Button
                    }
                    busy = true
                    scope.launch {
                        try {
                            val uploaded = newUris.map { Repo.upload(ctx, it, "files") }
                            val all = files + uploaded
                            if (e == null) {
                                val id = Repo.newProjectId()
                                Repo.createProject(id, Project(ownerName = me.shownName(), ownerPhoto = me.photoUrl, test = me.test, title = title.trim(), category = cat, discipline = disc, jobType = type, software = soft, scope = scope_.trim(), budget = b, deadline = deadline, files = all))
                                toast(ctx, "Proyek dipasang")
                                nav.popBackStack(); nav.navigate(Routes.project(id))
                            } else {
                                Repo.updateProject(e.id, mapOf("title" to title.trim(), "category" to cat, "discipline" to disc, "jobType" to type, "software" to soft, "scope" to scope_.trim(), "budget" to b, "deadline" to deadline, "files" to all))
                                toast(ctx, "Proyek diperbarui"); nav.popBackStack()
                            }
                        } catch (ex: Exception) { toast(ctx, errText(ex)) }
                        busy = false
                    }
                },
            ) { Text(if (busy) "Menyimpan…" else if (e == null) "Pasang proyek" else "Simpan") }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
fun MyWork(me: UserProfile, nav: NavHostController) {
    val pemberi = me.role == ROLE_PEMBERI
    val mine by remember { if (pemberi) Repo.myProjects() else Repo.assignedProjects() }.collectAsState(initial = null)
    val offers by remember { if (pemberi) flowOf(emptyList()) else Repo.myOffers() }.collectAsState(initial = emptyList())
    var tab by remember { mutableStateOf("Semua") }
    var q by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(WORK_SORTS.first()) }
    val all = mine.orEmpty().filter {
        (cat.isBlank() || it.category == cat) && (q.isBlank() || listOf(it.title, it.scope, it.ownerName, it.jobType).joinToString(" ").contains(q, true))
    }.let { l ->
        when (sort) {
            "Tenggat terdekat" -> l.sortedBy { deadlineKey(it.deadline) }
            "Nilai tertinggi" -> l.sortedByDescending { if (it.agreedPrice > 0) it.agreedPrice else it.budget }
            "Dibuat terbaru" -> l.sortedByDescending { it.createdAt }
            else -> l.sortedByDescending { maxOf(it.updatedAt, it.createdAt) }
        }
    }
    val pendingOffers = offers.filter { it.status == "menunggu" && (q.isBlank() || it.projectTitle.contains(q, true)) }
    val groups = linkedMapOf(
        "Semua" to all,
        "Perlu tindakan" to all.filter { needsAction(it, pemberi) },
        "Berjalan" to all.filter { it.status !in listOf("selesai", "dibatalkan") },
        "Selesai" to all.filter { it.status == "selesai" },
        "Dibatalkan" to all.filter { it.status == "dibatalkan" },
    )
    val tabs = groups.keys.toList() + if (pemberi) emptyList() else listOf("Penawaran")
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScreenTitle(if (pemberi) "Proyek Anda" else "Pekerjaan Anda", if (pemberi) "Pantau penawaran, pembayaran, dan hasil gambar" else "Pekerjaan berjalan dan penawaran yang Anda kirim")
                SearchBox(q, { q = it }, "Cari judul proyek")
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp)) {
                items(tabs) { t ->
                    val n = if (t == "Penawaran") pendingOffers.size else groups[t].orEmpty().size
                    FilterChip(
                        selected = tab == t, onClick = { tab = t },
                        label = { Text(if (t == "Semua") t else "$t ($n)") },
                        colors = if (t == "Perlu tindakan" && n > 0 && tab != t)
                            androidx.compose.material3.FilterChipDefaults.filterChipColors(labelColor = MaterialTheme.colorScheme.error) else androidx.compose.material3.FilterChipDefaults.filterChipColors(),
                    )
                }
            }
        }
        if (tab != "Penawaran") item {
            FilterRow {
                SortPill(sort, WORK_SORTS) { sort = it }
                FilterPill("Kategori", cat, listOf("Semua kategori") + Catalog.categories) { cat = if (it == "Semua kategori") "" else it }
                if (cat.isNotBlank() || sort != WORK_SORTS.first()) ResetPill { cat = ""; sort = WORK_SORTS.first() }
            }
        }
        if (mine == null) { item { Empty("Memuat…", Icons.Rounded.HourglassTop) }; return@LazyColumn }
        if (tab == "Penawaran") {
            if (pendingOffers.isEmpty()) item { Empty("Tidak ada penawaran yang menunggu jawaban.", Icons.Rounded.Work) }
            items(pendingOffers, key = { "o" + it.projectId }) { o ->
                Box(Modifier.padding(horizontal = 16.dp)) {
                    AppCard(onClick = { nav.navigate(Routes.project(o.projectId)) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(o.projectTitle, fontWeight = FontWeight.SemiBold)
                            Text("${rupiah(o.price)} · ${o.days} hari · ${Catalog.offerLabel[o.status]}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            return@LazyColumn
        }
        val list = groups[tab].orEmpty()
        if (list.isEmpty()) item {
            Box(Modifier.padding(horizontal = 16.dp)) {
                Empty(
                    when {
                        mine!!.isEmpty() -> if (pemberi) "Anda belum memasang proyek." else "Belum ada pekerjaan. Kirim penawaran dari tab Cari."
                        tab == "Perlu tindakan" -> "Tidak ada yang perlu ditindaklanjuti. Mantap!"
                        else -> "Tidak ada proyek di bagian ini."
                    },
                    Icons.Rounded.Work,
                )
            }
        }
        items(list, key = { it.id }) { p -> Box(Modifier.padding(horizontal = 16.dp)) { ProjectCard(p) { nav.navigate(Routes.project(p.id)) } } }
        if (tab == "Semua" && !pemberi && pendingOffers.isNotEmpty()) {
            item { Text("Penawaran terkirim (${pendingOffers.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp, top = 6.dp)) }
            items(pendingOffers, key = { "so" + it.projectId }) { o ->
                Box(Modifier.padding(horizontal = 16.dp)) {
                    AppCard(onClick = { nav.navigate(Routes.project(o.projectId)) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(o.projectTitle, fontWeight = FontWeight.SemiBold)
                            Text("${rupiah(o.price)} · ${o.days} hari · ${Catalog.offerLabel[o.status]}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

val WORK_SORTS = listOf("Terakhir diperbarui", "Tenggat terdekat", "Nilai tertinggi", "Dibuat terbaru")

/** Kotak pemberitahuan berikon. */
@Composable
fun Notice(icon: androidx.compose.ui.graphics.vector.ImageVector, color: androidx.compose.ui.graphics.Color, text: String) {
    Surface(color = color.copy(alpha = 0.10f), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Panel admin untuk memutuskan sengketa: persentase dana untuk pekerja. */
@Composable
private fun AdminDisputePanel(p: Project, onResolve: (Int, String) -> Unit) {
    var pct by remember { mutableStateOf(50f) }
    var note by remember { mutableStateOf("") }
    var ask by remember { mutableStateOf(false) }
    val price = p.escrow.price
    val worker = Math.round(price * pct.toInt() / 100.0)
    AppCard(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Panel admin", style = MaterialTheme.typography.titleSmall)
            Text("Untuk pekerja: ${pct.toInt()}% = ${rupiah(worker)}", fontWeight = FontWeight.SemiBold)
            Text("Dikembalikan ke pemberi kerja: ${rupiah(price - worker + if (pct.toInt() == 0) p.escrow.fee else 0)} (transfer manual)", style = MaterialTheme.typography.bodySmall)
            androidx.compose.material3.Slider(value = pct, onValueChange = { pct = Math.round(it / 5f) * 5f }, valueRange = 0f..100f)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 50, 100).forEach { v -> FilterChip(selected = pct.toInt() == v, onClick = { pct = v.toFloat() }, label = { Text("$v%") }) }
            }
            OutlinedTextField(note, { note = it.take(1000) }, label = { Text("Catatan keputusan") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = { ask = true }, modifier = Modifier.fillMaxWidth()) { Text("Putuskan sengketa") }
        }
    }
    if (ask) AlertDialog(
        onDismissRequest = { ask = false },
        text = { Text("Putuskan ${pct.toInt()}% untuk pekerja? Keputusan ini tidak bisa dibatalkan.") },
        confirmButton = { TextButton(onClick = { ask = false; onResolve(pct.toInt(), note.trim()) }) { Text("Ya, putuskan") } },
        dismissButton = { TextButton(onClick = { ask = false }) { Text("Batal") } },
    )
}
