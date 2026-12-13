package com.jasagambar.app.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Card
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Drafter dan engineer siap mengerjakan", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(q, { q = it }, placeholder = { Text("Cari nama, keahlian, kota") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
            CategoryChips(cat) { cat = it }
            Column(Modifier.padding(top = 6.dp)) { Dropdown("Software", soft.ifBlank { "Semua software" }, listOf("Semua software") + Catalog.software) { soft = if (it == "Semua software") "" else it } }
        }
        when {
            all == null -> item { Empty("Memuat…") }
            list.isEmpty() -> item { Empty("Belum ada pekerja yang cocok.") }
            else -> items(list, key = { it.id }) { p -> TalentCard(p) { nav.navigate(Routes.talent(p.id)) } }
        }
    }
}

@Composable
fun TalentCard(p: UserProfile, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar(p.shownName())
                Column {
                    Text(p.shownName(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(p.headline.ifBlank { "Drafter / engineer" }, style = MaterialTheme.typography.bodySmall)
                }
            }
            Tags(p.categories + p.disciplines + p.software.take(4))
            Text("${p.city.ifBlank { "-" }} · ${p.years} th pengalaman · ${rateText(p)} · ${p.portfolio.size} portofolio", style = MaterialTheme.typography.bodySmall)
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar(t.shownName(), 64)
                Column {
                    Text(t.shownName(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text(t.headline.ifBlank { "Drafter / engineer" } + if (t.city.isNotBlank()) " · ${t.city}" else "")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 14.dp)) {
                InfoBox("Pengalaman", "${t.years} tahun", Modifier.weight(1f))
                InfoBox("Tarif", rateText(t), Modifier.weight(1f))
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
