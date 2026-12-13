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
import androidx.navigation.NavHostController
import com.jasagambar.app.data.Catalog
import com.jasagambar.app.data.ROLE_PEMBERI
import com.jasagambar.app.data.Repo
import com.jasagambar.app.data.UserProfile
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@Composable
fun TalentList(nav: NavHostController) {
    val all by remember { Repo.talents() }.collectAsState(initial = null)
    var cat by remember { mutableStateOf("") }
    var soft by remember { mutableStateOf("") }
    var q by remember { mutableStateOf("") }
    val list = all.orEmpty().filter {
        (cat.isBlank() || cat in it.categories) && (soft.isBlank() || soft in it.software) &&
            (q.isBlank() || listOf(it.name, it.headline, it.city, it.bio, it.certs).joinToString(" ").contains(q, true))
    }.sortedByDescending { it.years }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            HeroHeader(eyebrow = "Talenta", title = "Drafter dan engineer siap bekerja", subtitle = "${all.orEmpty().size} pekerja terdaftar") {
                Spacer(Modifier.height(10.dp))
                SearchBox(q, { q = it }, "Cari nama, keahlian, kota")
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryChips(cat) { cat = it }
                Dropdown("Software", soft.ifBlank { "Semua software" }, listOf("Semua software") + Catalog.software) { soft = if (it == "Semua software") "" else it }
            }
        }
        when {
            all == null -> item { Empty("Memuat pekerja…", Icons.Rounded.HourglassTop) }
            list.isEmpty() -> item { Empty("Belum ada pekerja yang cocok.", Icons.Rounded.PersonSearch) }
            else -> items(list, key = { it.id }) { p -> Box(Modifier.padding(horizontal = 16.dp)) { TalentCard(p) { nav.navigate(Routes.talent(p.id)) } } }
        }
    }
}

@Composable
fun TalentCard(p: UserProfile, onClick: () -> Unit) {
    AppCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar(p.shownName(), 52)
                Column(Modifier.weight(1f)) {
                    Text(p.shownName(), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(p.headline.ifBlank { "Drafter / engineer" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(rateText(p), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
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
                Avatar(t.shownName(), 72)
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
