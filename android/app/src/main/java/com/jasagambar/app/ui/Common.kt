package com.jasagambar.app.ui

import android.app.DatePickerDialog
import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jasagambar.app.data.Catalog
import com.jasagambar.app.data.FileRef
import java.util.Calendar

val Red = Color(0xFFE3120B)
val Slate = Color(0xFF2E6F8E)
val Ok = Color(0xFF1D7A46)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) darkColorScheme(
        primary = Color(0xFFFF5A4E), secondary = Color(0xFF86C0DC), background = Color(0xFF10191E),
        surface = Color(0xFF10191E), surfaceVariant = Color(0xFF172630),
    ) else lightColorScheme(
        primary = Red, secondary = Slate, background = Color.White, surface = Color.White,
        surfaceVariant = Color(0xFFE3ECF0), secondaryContainer = Color(0xFFD6E6EE),
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

fun openUrl(ctx: Context, url: String) {
    if (!url.startsWith("https://")) return
    CustomTabsIntent.Builder().build().launchUrl(ctx, Uri.parse(url))
}

fun pickDate(ctx: Context, current: String, onPick: (String) -> Unit) {
    val c = Calendar.getInstance()
    Regex("""(\d{4})-(\d{2})-(\d{2})""").matchEntire(current)?.destructured?.let { (y, m, d) ->
        c.set(y.toInt(), m.toInt() - 1, d.toInt())
    }
    DatePickerDialog(ctx, { _, y, m, d -> onPick("%04d-%02d-%02d".format(y, m + 1, d)) },
        c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).apply {
        datePicker.minDate = System.currentTimeMillis() - 1000
    }.show()
}

private val bulan = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

fun tanggal(s: String): String {
    val m = Regex("""(\d{4})-(\d{2})-(\d{2})""").matchEntire(s) ?: return "-"
    val (y, mo, d) = m.destructured
    return "${d.toInt()} ${bulan[mo.toInt() - 1]} $y"
}

fun waktu(ms: Long): String {
    if (ms <= 0) return ""
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    return "%d %s, %02d.%02d".format(c.get(Calendar.DAY_OF_MONTH), bulan[c.get(Calendar.MONTH)], c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
}

fun initials(name: String) = name.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.uppercase() }.joinToString("").ifBlank { "?" }

@Composable
fun Avatar(name: String, dim: Int = 44) {
    Box(
        Modifier.size(dim.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary),
        contentAlignment = Alignment.Center,
    ) { Text(initials(name), color = MaterialTheme.colorScheme.background, fontWeight = FontWeight.Bold, fontSize = (dim / 3).sp) }
}

@Composable
fun StatusBadge(status: String) {
    val color = when (status) {
        "terbuka" -> Ok
        "review", "revisi", "menunggu_pembayaran" -> Red
        "selesai", "dibatalkan" -> Color(0xFF68737A)
        else -> Slate
    }
    Surface(color = color, shape = RoundedCornerShape(12.dp)) {
        Text(Catalog.statusLabel[status] ?: status, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp))
    }
}

@Composable
fun Tag(text: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
        Text(text, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Tags(items: List<String>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { Tag(it) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiPick(options: List<String>, selected: List<String>, onChange: (List<String>) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { o ->
            val on = o in selected
            FilterChip(selected = on, onClick = { onChange(if (on) selected - o else selected + o) }, label = { Text(o) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SinglePick(options: List<String>, selected: String, onChange: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { o -> FilterChip(selected = o == selected, onClick = { onChange(o) }, label = { Text(o) }) }
    }
}

/** Dropdown sederhana tanpa API eksperimental. */
@Composable
fun Dropdown(label: String, value: String, options: List<String>, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedTextField(value = value, onValueChange = {}, readOnly = true, label = { Text(label) }, modifier = Modifier.fillMaxWidth())
        Box(Modifier.matchParentSize().clickable { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o -> DropdownMenuItem(text = { Text(o) }, onClick = { onChange(o); open = false }) }
        }
    }
}

@Composable
fun FileList(files: List<FileRef>, ctx: Context) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        files.forEach { f ->
            AssistChip(onClick = { openUrl(ctx, f.url) }, label = { Text(f.name.ifBlank { "File" }, maxLines = 1) })
        }
    }
}

@Composable
fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
fun InfoBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp), modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun Empty(text: String) {
    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { androidx.compose.material3.CircularProgressIndicator() }
}

/** Indikator langkah alur kerja. */
@Composable
fun Steps(status: String) {
    val idx = when (status) {
        "revisi" -> 3
        else -> Catalog.flow.indexOfFirst { it.first == status }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Catalog.flow.forEachIndexed { i, (_, label) ->
            val color = when {
                status == "selesai" || i < idx -> MaterialTheme.colorScheme.secondary
                i == idx -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth().height(5.dp).background(color))
                Text(if (status == "revisi" && i == 3) "Revisi" else label, fontSize = 10.sp, maxLines = 2, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}
