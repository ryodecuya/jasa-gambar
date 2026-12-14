package com.jasagambar.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Baris filter yang bisa digeser ke samping. */
@Composable
fun FilterRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = content,
    )
}

/**
 * Tombol filter berbentuk pil. Opsi pertama dianggap "semua" (tidak aktif).
 * Saat aktif, pil berwarna dan menampilkan pilihan yang dipakai.
 */
@Composable
fun FilterPill(label: String, value: String, options: List<String>, icon: ImageVector? = null, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val active = value.isNotBlank() && value != options.firstOrNull()
    Box {
        Surface(
            onClick = { open = true }, shape = RoundedCornerShape(50),
            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text(
                    if (active) value else label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(end = 2.dp),
                )
                Icon(Icons.Rounded.ExpandMore, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            options.forEach { o ->
                val sel = o == value || (!active && o == options.first())
                DropdownMenuItem(
                    text = { Text(o) }, onClick = { onPick(o); open = false },
                    trailingIcon = { if (sel) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary) },
                )
            }
        }
    }
}

/** Pil urutan (selalu tampil dengan ikon panah). */
@Composable
fun SortPill(value: String, options: List<String>, onPick: (String) -> Unit) =
    FilterPill("Urutkan", value, options, Icons.Rounded.SwapVert, onPick)

/** Pil aktif/nonaktif sederhana. */
@Composable
fun TogglePill(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Surface(
        onClick = { onChange(!on) }, shape = RoundedCornerShape(50),
        color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (on) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Tombol hapus semua filter. */
@Composable
fun ResetPill(onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Rounded.Close, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
            Text("Reset", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
        }
    }
}

/** Rentang nilai rupiah untuk filter budget/tarif. */
data class Range(val label: String, val min: Long, val max: Long) {
    fun has(v: Long) = v in min..max
}

val BUDGET_RANGES = listOf(
    Range("Semua budget", 0, Long.MAX_VALUE),
    Range("Di bawah Rp2 jt", 0, 1_999_999),
    Range("Rp2–5 jt", 2_000_000, 5_000_000),
    Range("Rp5–10 jt", 5_000_001, 10_000_000),
    Range("Di atas Rp10 jt", 10_000_001, Long.MAX_VALUE),
)

val RATE_RANGES = listOf(
    Range("Semua tarif", 0, Long.MAX_VALUE),
    Range("Sampai Rp250 rb", 1, 250_000),
    Range("Rp250–500 rb", 250_001, 500_000),
    Range("Di atas Rp500 rb", 500_001, Long.MAX_VALUE),
    Range("Tarif nego", 0, 0),
)

val EXPERIENCE = listOf("Semua pengalaman" to 0L, "1+ tahun" to 1L, "3+ tahun" to 3L, "5+ tahun" to 5L, "10+ tahun" to 10L)

/** Tenggat "yyyy-MM-dd" sebagai angka untuk diurutkan; kosong ditaruh paling akhir. */
fun deadlineKey(s: String): String = s.ifBlank { "9999-99-99" }

/** Pilihan tampilan daftar/grid, diingat per layar di perangkat. */
@Composable
fun rememberGridView(key: String): androidx.compose.runtime.MutableState<Boolean> {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("tampilan", android.content.Context.MODE_PRIVATE) }
    val state = remember { mutableStateOf(prefs.getBoolean(key, false)) }
    androidx.compose.runtime.LaunchedEffect(state.value) { prefs.edit().putBoolean(key, state.value).apply() }
    return state
}

/** Baris jumlah hasil + tombol ganti tampilan daftar / grid. */
@Composable
fun CountViewRow(text: String, grid: Boolean, onGrid: (Boolean) -> Unit) {
    Row(Modifier.padding(start = 16.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        ViewIcon(Icons.AutoMirrored.Rounded.ViewList, "Tampilan daftar", !grid) { onGrid(false) }
        ViewIcon(Icons.Rounded.GridView, "Tampilan grid", grid) { onGrid(true) }
    }
}

@Composable
private fun ViewIcon(icon: ImageVector, desc: String, on: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(10.dp),
        color = if (on) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent,
        modifier = Modifier.padding(start = 4.dp),
    ) {
        Icon(icon, desc, tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(6.dp).size(20.dp))
    }
}

/** Dua kartu per baris di dalam LazyColumn. */
@Composable
fun <T> GridRow(row: List<T>, card: @Composable (T) -> Unit) {
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        row.forEach { Box(Modifier.weight(1f)) { card(it) } }
        repeat(2 - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
    }
}
