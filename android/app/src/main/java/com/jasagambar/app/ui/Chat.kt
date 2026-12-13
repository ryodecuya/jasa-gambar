package com.jasagambar.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil3.compose.AsyncImage
import com.jasagambar.app.data.Message
import com.jasagambar.app.data.Repo
import com.jasagambar.app.data.UserProfile
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

@Composable
fun ChatList(me: UserProfile, nav: NavHostController) {
    val chats by remember { Repo.chats() }.collectAsState(initial = null)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Pesan", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold) }
        val list = chats?.filter { it.lastAt > 0 }
        when {
            list == null -> item { Empty("Memuat…") }
            list.isEmpty() -> item { Empty("Belum ada percakapan. Mulai dari halaman proyek atau profil pekerja.") }
            else -> items(list, key = { it.id }) { c ->
                val other = c.members.firstOrNull { it != Repo.uid } ?: ""
                val name = c.names[other] ?: "Pengguna"
                Card(onClick = { nav.navigate(Routes.chat(other)) }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Avatar(name, 40)
                        Column(Modifier.weight(1f)) {
                            Text(name, fontWeight = FontWeight.SemiBold)
                            Text(c.lastText, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(waktu(c.lastAt), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
fun ChatScreen(other: String, me: UserProfile, nav: NavHostController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val otherProfile by remember(other) { Repo.profile(other) }.collectAsState(initial = null)
    val chatId = Repo.chatId(Repo.uid, other)
    // Dokumen chat dibuat dulu supaya aturan keamanan mengizinkan membaca pesan.
    val ready by produceState(false, other, otherProfile?.id) {
        val op = otherProfile ?: return@produceState
        runCatching { Repo.ensureChat(other, me.shownName(), op.shownName()) }
            .onSuccess { value = true }
            .onFailure { if (it !is kotlinx.coroutines.CancellationException) toast(ctx, errText(it)) }
    }
    val messages by remember(ready) { if (ready) Repo.messages(chatId) else emptyFlow() }.collectAsState(initial = emptyList())
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1) }

    fun send(file: Uri?) {
        val t = text.trim()
        if (t.isBlank() && file == null) return
        sending = true
        scope.launch {
            try {
                val f = file?.let { Repo.upload(ctx, it, "chat") }
                Repo.send(other, t, f)
                text = ""
            } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; toast(ctx, errText(e)) }
            sending = false
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let { u -> send(u) } }

    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { BackBar(otherProfile?.shownName() ?: "Pesan", nav) }
            if (otherProfile?.role == "pekerja") TextButton(onClick = { nav.navigate(Routes.talent(other)) }) { Text("Profil") }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (messages.isEmpty()) item { Empty("Mulai percakapan. Anda bisa mengirim gambar atau PDF.") }
            items(messages, key = { it.id }) { m -> Bubble(m, nav) }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.Bottom) {
            IconButton(enabled = !sending && ready, onClick = { picker.launch(arrayOf("image/*", "application/pdf", "*/*")) }) { Icon(Icons.Filled.Add, "Lampirkan file") }
            OutlinedTextField(text, { text = it.take(3000) }, placeholder = { Text("Tulis pesan") }, modifier = Modifier.weight(1f), maxLines = 4)
            IconButton(enabled = !sending && ready, onClick = { send(null) }) { Icon(Icons.AutoMirrored.Filled.Send, "Kirim") }
        }
    }
}

@Composable
private fun Bubble(m: Message, nav: NavHostController) {
    val ctx = LocalContext.current
    val mine = m.from == Repo.uid
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Surface(
            color = if (mine) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Column(Modifier.padding(10.dp)) {
                if (m.text.isNotBlank()) Text(m.text)
                m.file?.takeIf { it.url.isNotBlank() }?.let { f ->
                    if (f.type.startsWith("image/")) {
                        AsyncImage(model = f.url, contentDescription = f.name, contentScale = ContentScale.Fit, modifier = Modifier.widthIn(max = 260.dp).padding(top = 4.dp))
                    }
                    TextButton(onClick = { openUrl(ctx, f.url) }) { Text(f.name.ifBlank { "Buka file" }) }
                }
                if (m.projectId.isNotBlank()) TextButton(onClick = { nav.navigate(Routes.project(m.projectId)) }) { Text("Lihat proyek") }
                Text(waktu(m.at), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
