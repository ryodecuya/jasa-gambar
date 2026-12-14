package com.jasagambar.app.ui

import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.jasagambar.app.data.ChatMsg
import com.jasagambar.app.data.Message
import com.jasagambar.app.data.MsgStatus
import com.jasagambar.app.data.Repo
import com.jasagambar.app.data.UserProfile
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

@Composable
fun ChatList(me: UserProfile, nav: NavHostController) {
    val chats by remember { Repo.chats() }.collectAsState(initial = null)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { ScreenTitle("Pesan", "Diskusi dengan pemberi kerja dan pekerja") }
        val list = chats?.filter { it.lastAt > 0 }
        when {
            list == null -> item { Empty("Memuat…", Icons.Rounded.HourglassTop) }
            list.isEmpty() -> item { Empty("Belum ada percakapan. Mulai dari halaman proyek atau profil pekerja.", Icons.Rounded.Forum) }
            else -> items(list, key = { it.id }) { c ->
                val other = c.members.firstOrNull { it != Repo.uid } ?: ""
                val name = c.names[other] ?: "Pengguna"
                AppCard(onClick = { nav.navigate(Routes.chat(other)) }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Avatar(name, 48)
                        Column(Modifier.weight(1f)) {
                            val unread = c.unreadFor(Repo.uid)
                            Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = if (unread) androidx.compose.ui.text.font.FontWeight.Bold else null)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (c.lastFrom == Repo.uid) {
                                    StatusTicks(c.statusOf(c.lastAt, other), MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(c.lastText, maxLines = 1, style = MaterialTheme.typography.bodySmall,
                                    color = if (unread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (unread) androidx.compose.ui.text.font.FontWeight.SemiBold else null)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(waktu(c.lastAt), style = MaterialTheme.typography.labelSmall, color = if (c.unreadFor(Repo.uid)) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            if (c.unreadFor(Repo.uid)) androidx.compose.foundation.layout.Box(
                                Modifier.size(10.dp).clip(androidx.compose.foundation.shape.CircleShape).background(MaterialTheme.colorScheme.primary)
                            )
                        }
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
    val chat by remember(chatId) { Repo.chat(chatId) }.collectAsState(initial = null)
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1) }
    LaunchedEffect(ready, messages.size) { if (ready) Repo.markRead(chatId, messages.lastOrNull()?.m?.at ?: 0) }

    fun send(file: Uri?) {
        val t = text.trim()
        if (t.isBlank() && file == null) return
        val fail: (Exception) -> Unit = { e -> toast(ctx, "Pesan gagal terkirim: ${errText(e)}") }
        if (file == null) {
            // Teks langsung tampil (jam = pending) tanpa menunggu server, seperti WhatsApp.
            text = ""
            Repo.sendInChat(other, t).addOnFailureListener(fail)
            return
        }
        sending = true
        scope.launch {
            try {
                val f = Repo.upload(ctx, file, "chat")
                text = ""
                Repo.sendInChat(other, t, f).addOnFailureListener(fail)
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
            if (messages.isEmpty()) item { Empty("Mulai percakapan. Anda bisa mengirim gambar atau PDF.", Icons.Rounded.Forum) }
            items(messages, key = { it.m.id }) { cm ->
                val st = if (cm.pending) MsgStatus.PENDING else chat?.statusOf(cm.m.at, other) ?: MsgStatus.TERKIRIM
                Bubble(cm.m, st, nav)
            }
            if (sending) item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusTicks(MsgStatus.PENDING, MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Mengunggah lampiran…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(enabled = !sending && ready, onClick = { picker.launch(arrayOf("image/*", "application/pdf", "*/*")) }) { Icon(Icons.Rounded.AttachFile, "Lampirkan file") }
                OutlinedTextField(
                    text, { text = it.take(3000) }, placeholder = { Text("Tulis pesan") }, modifier = Modifier.weight(1f), maxLines = 4,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant, unfocusedContainerColor = MaterialTheme.colorScheme.background, focusedContainerColor = MaterialTheme.colorScheme.background),
                )
                FilledIconButton(enabled = ready, onClick = { send(null) }) { Icon(Icons.AutoMirrored.Rounded.Send, "Kirim") }
            }
        }
    }
}

@Composable
private fun Bubble(m: Message, status: MsgStatus, nav: NavHostController) {
    val ctx = LocalContext.current
    val mine = m.from == Repo.uid
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Surface(
            color = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            contentColor = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = if (mine) 18.dp else 4.dp, bottomEnd = if (mine) 4.dp else 18.dp),
            shadowElevation = if (mine) 0.dp else 1.dp,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (m.text.isNotBlank()) Text(m.text)
                m.file?.takeIf { it.url.isNotBlank() }?.let { f ->
                    if (f.type.startsWith("image/")) {
                        AsyncImage(model = f.url, contentDescription = f.name, contentScale = ContentScale.Fit, modifier = Modifier.widthIn(max = 260.dp).padding(top = 4.dp))
                    }
                    TextButton(onClick = { openUrl(ctx, f.url) }) { Text(f.name.ifBlank { "Buka file" }) }
                }
                if (m.projectId.isNotBlank()) TextButton(onClick = { nav.navigate(Routes.project(m.projectId)) }) { Text("Lihat proyek") }
                val faint = androidx.compose.material3.LocalContentColor.current.copy(alpha = 0.7f)
                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(waktu(m.at), style = MaterialTheme.typography.labelSmall, color = faint)
                    if (mine) StatusTicks(status, faint, readColor = ReadOnBlue)
                }
            }
        }
    }
}

/** Warna centang "dibaca" di atas gelembung biru (kontras dengan latar biru). */
private val ReadOnBlue = androidx.compose.ui.graphics.Color(0xFF7DF9FF)

/** Ikon status pesan: jam (pending), ✓ terkirim, ✓✓ diterima, ✓✓ berwarna dibaca. */
@Composable
fun StatusTicks(s: MsgStatus, tint: androidx.compose.ui.graphics.Color, readColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary) {
    val (icon, desc) = when (s) {
        MsgStatus.PENDING -> Icons.Rounded.Schedule to "Menunggu dikirim"
        MsgStatus.TERKIRIM -> Icons.Rounded.Done to "Terkirim"
        MsgStatus.DITERIMA -> Icons.Rounded.DoneAll to "Diterima"
        MsgStatus.DIBACA -> Icons.Rounded.DoneAll to "Dibaca"
    }
    Icon(icon, desc, tint = if (s == MsgStatus.DIBACA) readColor else tint, modifier = Modifier.size(16.dp))
}
