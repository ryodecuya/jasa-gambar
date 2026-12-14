package com.jasagambar.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavHostController
import com.jasagambar.app.data.Catalog
import com.jasagambar.app.data.ROLE_PEMBERI
import com.jasagambar.app.data.Repo
import com.jasagambar.app.data.UserProfile
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

val TALENT_SORTS = listOf("Pengalaman terbanyak", "Tarif terendah", "Tarif tertinggi", "Portofolio terbanyak", "Baru bergabung", "Nama A–Z")

@Composable
fun TalentList(nav: NavHostController) {
    val all by remember { Repo.talents() }.collectAsState(initial = null)
    var cat by remember { mutableStateOf("") }
    var soft by remember { mutableStateOf("") }
    var q by remember { mutableStateOf("") }
    var disc by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var exp by remember { mutableStateOf(EXPERIENCE.first()) }
    var rate by remember { mutableStateOf(RATE_RANGES.first()) }
    var withPf by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf(TALENT_SORTS.first()) }
    var grid by rememberGridView("talenta")
    val discOptions = listOf("Semua disiplin") + (if (cat.isBlank()) Catalog.disciplines.values.flatten() else Catalog.disciplines[cat].orEmpty())
    val cityOptions = listOf("Semua kota") + all.orEmpty().map { it.city.trim() }.filter { it.isNotBlank() }
        .distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    val filtered = disc.isNotBlank() || soft.isNotBlank() || city.isNotBlank() || exp != EXPERIENCE.first() ||
        rate != RATE_RANGES.first() || withPf || sort != TALENT_SORTS.first()
    val list = all.orEmpty().filter {
        (cat.isBlank() || cat in it.categories) && (disc.isBlank() || disc in it.disciplines) &&
            (soft.isBlank() || soft in it.software) && (city.isBlank() || it.city.trim().equals(city, true)) &&
            it.years >= exp.second && (rate == RATE_RANGES.first() || rate.has(it.rate)) && (!withPf || it.portfolio.isNotEmpty()) &&
            (q.isBlank() || listOf(it.name, it.headline, it.city, it.bio, it.certs, it.software.joinToString(" "), it.disciplines.joinToString(" ")).joinToString(" ").contains(q, true))
    }.let { l ->
        when (sort) {
            "Tarif terendah" -> l.sortedWith(compareBy({ it.rate <= 0 }, { it.rate }))
            "Tarif tertinggi" -> l.sortedByDescending { it.rate }
            "Portofolio terbanyak" -> l.sortedByDescending { it.portfolio.size }
            "Baru bergabung" -> l.sortedByDescending { it.createdAt }
            "Nama A–Z" -> l.sortedBy { it.name.lowercase() }
            else -> l.sortedByDescending { it.years }
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            HeroHeader(eyebrow = "Talenta", title = "Drafter dan engineer siap bekerja", subtitle = "${all.orEmpty().size} pekerja terdaftar") {
                Spacer(Modifier.height(10.dp))
                SearchBox(q, { q = it }, "Cari nama, keahlian, kota")
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryChips(cat) { cat = it; disc = "" }
            }
        }
        item {
            FilterRow {
                SortPill(sort, TALENT_SORTS) { sort = it }
                FilterPill("Disiplin", disc, discOptions) { disc = if (it == discOptions.first()) "" else it }
                FilterPill("Software", soft, listOf("Semua software") + Catalog.software) { soft = if (it == "Semua software") "" else it }
                FilterPill("Kota", city, cityOptions) { city = if (it == cityOptions.first()) "" else it }
                FilterPill("Pengalaman", exp.first, EXPERIENCE.map { it.first }) { l -> exp = EXPERIENCE.first { it.first == l } }
                FilterPill("Tarif", rate.label, RATE_RANGES.map { it.label }) { l -> rate = RATE_RANGES.first { it.label == l } }
                TogglePill("Ada portofolio", withPf) { withPf = it }
                if (filtered) ResetPill { disc = ""; soft = ""; city = ""; exp = EXPERIENCE.first(); rate = RATE_RANGES.first(); withPf = false; sort = TALENT_SORTS.first() }
            }
        }
        if (all != null && all!!.isNotEmpty()) item { CountViewRow("${list.size} pekerja", grid) { grid = it } }
        when {
            all == null -> item { Empty("Memuat pekerja…", Icons.Rounded.HourglassTop) }
            list.isEmpty() -> item { Empty("Belum ada pekerja yang cocok.", Icons.Rounded.PersonSearch) }
            grid -> items(list.chunked(2), key = { r -> r.joinToString { it.id } }) { r -> GridRow(r) { p -> TalentGridCard(p) { nav.navigate(Routes.talent(p.id)) } } }
            else -> items(list, key = { it.id }) { p -> Box(Modifier.padding(horizontal = 16.dp)) { TalentCard(p) { nav.navigate(Routes.talent(p.id)) } } }
        }
    }
}

@Composable
fun TalentCard(p: UserProfile, onClick: () -> Unit) {
    AppCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfileAvatar(p, 52)
                Column(Modifier.weight(1f)) {
                    Text(p.shownName(), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(p.headline.ifBlank { "Drafter / engineer" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(rateText(p), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, maxLines = 1)
                    if (p.rates.size > 1) Text("${p.rates.size} paket", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Tags(p.categories + p.disciplines + p.software.take(3))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Meta(Icons.Rounded.LocationOn, p.city.ifBlank { "-" })
                Meta(Icons.Rounded.WorkspacePremium, "${p.years} th pengalaman")
                Meta(Icons.Rounded.Collections, "${p.portfolio.size} portofolio")
            }
        }
    }
}

/** Kartu ringkas untuk tampilan grid (2 kolom). */
@Composable
fun TalentGridCard(p: UserProfile, onClick: () -> Unit) {
    AppCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ProfileAvatar(p, 60)
            Text(p.shownName(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Text(p.headline.ifBlank { "Drafter / engineer" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Text(rateText(p).removePrefix("Mulai "), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, maxLines = 1)
            Meta(Icons.Rounded.LocationOn, p.city.ifBlank { "-" })
            Meta(Icons.Rounded.WorkspacePremium, "${p.years} th · ${p.portfolio.size} portofolio")
        }
    }
}

@Composable
fun TalentDetail(id: String, me: UserProfile, nav: NavHostController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val p by remember(id) { Repo.profile(id) }.collectAsState(initial = null)
    val myOpen by remember { if (me.role == ROLE_PEMBERI) Repo.myProjects() else flowOf(emptyList()) }.collectAsState(initial = emptyList())
    var invite by remember { mutableStateOf(false) }
    val t = p ?: run { Column(Modifier.safeDrawingPadding()) { BackBar("Profil", nav); Loading() }; return }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BackBar("Profil pekerja", nav)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ProfileAvatar(t, 72)
                Column {
                    Text(t.shownName(), style = MaterialTheme.typography.headlineSmall)
                    Text(t.headline.ifBlank { "Drafter / engineer" }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (t.city.isNotBlank()) Meta(Icons.Rounded.LocationOn, t.city)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 14.dp)) {
                InfoBox("Pengalaman", "${t.years} tahun", Modifier.weight(1f), Icons.Rounded.WorkspacePremium)
                InfoBox("Tarif", rateText(t), Modifier.weight(1f), Icons.Rounded.Payments)
            }
            Section("Bidang, disiplin, software") { Tags(t.categories + t.disciplines + t.software) }
            if (t.certs.isNotBlank()) Section("Sertifikasi") { Text(t.certs) }
            Section("Tentang") { Text(t.bio.ifBlank { "-" }) }
            Section("Paket tarif") { RatePackages(t) }
            Section("Portofolio gambar") { Portfolio(t.portfolio) }
            if (id != Repo.uid) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 16.dp)) {
                    Button(onClick = { nav.navigate(Routes.chat(id)) }) { Text("Kirim pesan") }
                    if (me.role == ROLE_PEMBERI) OutlinedButton(onClick = { invite = true }) { Text("Undang ke proyek") }
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (invite) {
        val open = myOpen.filter { it.status == "terbuka" }
        AlertDialog(
            onDismissRequest = { invite = false },
            title = { Text("Undang ke proyek") },
            text = {
                Column {
                    if (open.isEmpty()) Text("Anda belum punya proyek terbuka.")
                    open.forEach { pr ->
                        TextButton(onClick = {
                            invite = false
                            scope.launch {
                                runCatching { Repo.send(id, "Halo, kami mengundang Anda mengirim penawaran untuk proyek \"${pr.title}\".", null, pr.id) }
                                    .onSuccess { toast(ctx, "Undangan terkirim lewat pesan") }
                                    .onFailure { if (it !is kotlinx.coroutines.CancellationException) toast(ctx, errText(it)) }
                            }
                        }) { Text(pr.title) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { invite = false }) { Text("Tutup") } },
        )
    }
}
