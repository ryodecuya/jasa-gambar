package com.jasagambar.app.ui

import android.app.DatePickerDialog
import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Foundation
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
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

// ---------------------------------------------------------------------------
// Tema "blueprint": biru gambar kerja, aksen teal dan oranye.
// ---------------------------------------------------------------------------

val Blue = Color(0xFF1F4FD8)
val BlueDeep = Color(0xFF0B1F5C)
val Teal = Color(0xFF0FA3A3)
val Amber = Color(0xFFF59E0B)
val Red = Color(0xFFE5484D)
val Ok = Color(0xFF16A34A)
val Slate = Color(0xFF64748B)

private val LightColors = lightColorScheme(
    primary = Blue, onPrimary = Color.White,
    primaryContainer = Color(0xFFE3EAFF), onPrimaryContainer = Color(0xFF0B1F5C),
    secondary = Teal, onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5F5F3), onSecondaryContainer = Color(0xFF053B3B),
    tertiary = Amber, tertiaryContainer = Color(0xFFFFF1D6), onTertiaryContainer = Color(0xFF5A3A00),
    background = Color(0xFFF5F7FB), onBackground = Color(0xFF0F172A),
    surface = Color.White, onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEEF2F8), onSurfaceVariant = Color(0xFF5B6475),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF8FAFD),
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFF1F4F9), surfaceContainerHighest = Color(0xFFEAEFF6),
    outline = Color(0xFFCBD3E1), outlineVariant = Color(0xFFE4E9F2),
    error = Red,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AA8FF), onPrimary = Color(0xFF0A1A4A),
    primaryContainer = Color(0xFF1B2F6E), onPrimaryContainer = Color(0xFFDDE5FF),
    secondary = Color(0xFF5EDAD6), secondaryContainer = Color(0xFF0C4A4A), onSecondaryContainer = Color(0xFFCFF7F5),
    tertiary = Color(0xFFFBC768), tertiaryContainer = Color(0xFF4A3300), onTertiaryContainer = Color(0xFFFFE6B5),
    background = Color(0xFF0B1120), onBackground = Color(0xFFE6EAF2),
    surface = Color(0xFF121A2B), onSurface = Color(0xFFE6EAF2),
    surfaceVariant = Color(0xFF1C2638), onSurfaceVariant = Color(0xFFA3AEC2),
    surfaceContainerLowest = Color(0xFF0B1120), surfaceContainerLow = Color(0xFF101828),
    surfaceContainer = Color(0xFF121A2B), surfaceContainerHigh = Color(0xFF182235), surfaceContainerHighest = Color(0xFF1E2A40),
    outline = Color(0xFF3A475E), outlineVariant = Color(0xFF263248),
    error = Color(0xFFFF8A8E),
)

private val AppType = Typography().run {
    copy(
        headlineLarge = headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp), extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, typography = AppType, shapes = AppShapes) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
    }
}

val heroBrush: Brush get() = Brush.linearGradient(listOf(Color(0xFF0B1F5C), Color(0xFF1F4FD8), Color(0xFF2B7BE4)))

/** Pola kisi tipis seperti kertas blueprint. */
fun Modifier.blueprintGrid(step: Float = 56f, color: Color = Color.White.copy(alpha = 0.07f)): Modifier = drawBehind {
    var x = 0f
    while (x < size.width) { drawLine(color, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
    var y = 0f
    while (y < size.height) { drawLine(color, Offset(0f, y), Offset(size.width, y), 1f); y += step }
}

/** Kepala layar bergradasi biru dengan kisi blueprint, menjorok sampai ke bawah status bar. */
@Composable
fun HeroHeader(title: String, subtitle: String, eyebrow: String = "", content: @Composable ColumnScope.() -> Unit = {}) {
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(heroBrush)
            .blueprintGrid()
    ) {
        Column(Modifier.statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (eyebrow.isNotBlank()) Text(eyebrow.uppercase(), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium, letterSpacing = 1.2.sp)
            Text(title, color = Color.White, style = MaterialTheme.typography.headlineSmall)
            if (subtitle.isNotBlank()) Text(subtitle, color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.bodyMedium)
            content()
        }
    }
}

/** Judul halaman sederhana untuk tab tanpa hero. */
@Composable
fun ScreenTitle(title: String, subtitle: String = "") {
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        if (subtitle.isNotBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Kolom cari berbentuk kapsul. */
@Composable
fun SearchBox(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp).height(50.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.weight(1f).padding(start = 10.dp)) {
                if (value.isEmpty()) Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                BasicTextField(value, onChange, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary), modifier = Modifier.fillMaxWidth())
            }
            if (value.isNotEmpty()) Icon(Icons.Rounded.Close, "Hapus", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp).clickable { onChange("") })
        }
    }
}

/** Kartu putih membulat dengan garis tipis dan bayangan lembut. */
@Composable
fun AppCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val m = modifier.shadow(8.dp, shape, ambientColor = Blue.copy(alpha = 0.10f), spotColor = Blue.copy(alpha = 0.10f))
    val colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    if (onClick != null) OutlinedCard(onClick = onClick, modifier = m, shape = shape, colors = colors, border = border, content = content)
    else OutlinedCard(modifier = m, shape = shape, colors = colors, border = border, content = content)
}

fun categoryIcon(cat: String): ImageVector = when (cat) {
    "MEP" -> Icons.Rounded.Bolt
    "Arsitektur" -> Icons.Rounded.Architecture
    "Struktur" -> Icons.Rounded.Foundation
    else -> Icons.Rounded.Draw
}

fun categoryColor(cat: String): Color = when (cat) {
    "MEP" -> Amber
    "Arsitektur" -> Teal
    "Struktur" -> Blue
    else -> Slate
}

/** Ikon dalam kotak membulat berwarna lembut. */
@Composable
fun IconTile(icon: ImageVector, tint: Color, dim: Int = 44) {
    Box(Modifier.size(dim.dp).clip(RoundedCornerShape((dim * 0.32f).dp)).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size((dim * 0.52f).dp))
    }
}

/** Info kecil berikon: tanggal, jumlah penawaran, kota, dll. */
@Composable
fun Meta(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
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

private val avatarPalette = listOf(
    listOf(Color(0xFF1F4FD8), Color(0xFF5B8CFF)), listOf(Color(0xFF0FA3A3), Color(0xFF4FD1C5)),
    listOf(Color(0xFFF59E0B), Color(0xFFFBBF24)), listOf(Color(0xFF7C3AED), Color(0xFFA78BFA)),
    listOf(Color(0xFFE5484D), Color(0xFFFF8A8E)),
)

/** Foto profil atau logo; tanpa foto tampil inisial berwarna. `square` = bentuk logo perusahaan. */
@Composable
fun Avatar(name: String, dim: Int = 44, url: String = "", square: Boolean = false) {
    val colors = avatarPalette[(name.hashCode() and 0x7fffffff) % avatarPalette.size]
    val shape = if (square) RoundedCornerShape((dim * 0.28f).dp) else CircleShape
    Box(
        Modifier.size(dim.dp).clip(shape).background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials(name), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (dim / 2.8f).sp)
        if (url.startsWith("https://")) {
            coil3.compose.AsyncImage(
                model = url, contentDescription = name, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

/** Avatar milik profil: pemberi kerja tampil sebagai logo kotak membulat. */
@Composable
fun ProfileAvatar(p: com.jasagambar.app.data.UserProfile, dim: Int = 44) =
    Avatar(p.shownName(), dim, p.photoUrl, square = p.role == com.jasagambar.app.data.ROLE_PEMBERI)

fun statusColor(status: String): Color = when (status) {
    "terbuka" -> Ok
    "menunggu_pembayaran" -> Amber
    "review", "revisi" -> Color(0xFF7C3AED)
    "dikerjakan" -> Blue
    "selesai" -> Teal
    "sengketa" -> Red
    else -> Slate
}

@Composable
fun StatusBadge(status: String) = Pill(Catalog.statusLabel[status] ?: status, statusColor(status), dot = true)

/** Label kapsul berwarna lembut. */
@Composable
fun Pill(text: String, color: Color, dot: Boolean = false) {
    Surface(color = color.copy(alpha = 0.12f), shape = RoundedCornerShape(50)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (dot) Box(Modifier.size(6.dp).clip(CircleShape).background(color))
            Text(text, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
fun Tag(text: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(50)) {
        Text(text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), maxLines = 1)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FileList(files: List<FileRef>, ctx: Context, onRemove: ((FileRef) -> Unit)? = null) {
    val (images, others) = files.partition { isImageFile(it.type, it.name) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (images.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            images.forEach { f -> Thumb(f.url, f.name, { openUrl(ctx, f.url) }, onRemove?.let { { it(f) } }) }
        }
        others.forEach { f ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                AssistChip(onClick = { openUrl(ctx, f.url) }, label = { Text(f.name.ifBlank { "File" }, maxLines = 1) }, modifier = Modifier.weight(1f, fill = false))
                if (onRemove != null) androidx.compose.material3.IconButton(onClick = { onRemove(f) }) { Icon(Icons.Rounded.Close, "Hapus") }
            }
        }
    }
}

/** File yang baru dipilih (belum diunggah): foto tampil sebagai gambar mini, file lain sebagai nama. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PickedFiles(uris: List<Uri>, onRemove: (Uri) -> Unit) {
    if (uris.isEmpty()) return
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val info = remember(uris) {
        uris.map { u ->
            val name = runCatching {
                ctx.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
            }.getOrNull() ?: u.lastPathSegment ?: "file"
            Triple(u, name, isImageFile(ctx.contentResolver.getType(u) ?: "", name))
        }
    }
    val (images, others) = info.partition { it.third }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (images.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            images.forEach { (u, name) -> Thumb(u, name, {}, { onRemove(u) }) }
        }
        others.forEach { (u, name) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Baru: $name", style = MaterialTheme.typography.bodySmall, maxLines = 1, modifier = Modifier.weight(1f))
                androidx.compose.material3.IconButton(onClick = { onRemove(u) }) { Icon(Icons.Rounded.Close, "Hapus") }
            }
        }
    }
}

fun isImageFile(type: String, name: String): Boolean =
    type.startsWith("image/") || name.substringAfterLast('.', "").lowercase() in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic")

/** Gambar mini 96 dp: ketuk untuk membuka, tombol silang untuk menghapus (opsional). [model] bisa URL atau Uri lokal. */
@Composable
fun Thumb(model: Any, name: String, onClick: () -> Unit, onRemove: (() -> Unit)? = null) {
    Box(Modifier.size(96.dp)) {
        coil3.compose.AsyncImage(
            model = model, contentDescription = name,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick),
        )
        if (onRemove != null) Surface(
            onClick = onRemove, shape = CircleShape, color = Color.Black.copy(alpha = 0.55f),
            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp),
        ) { Icon(Icons.Rounded.Close, "Hapus", tint = Color.White, modifier = Modifier.padding(4.dp)) }
    }
}

@Composable
fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
fun InfoBox(label: String, value: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), shape = RoundedCornerShape(16.dp), modifier = modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (icon != null) Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
fun Empty(text: String, icon: ImageVector = Icons.Rounded.Inbox) {
    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
        }
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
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
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Catalog.flow.forEachIndexed { i, (_, label) ->
            val done = status == "selesai" || i < idx
            val now = i == idx && status != "selesai"
            val color = when {
                done -> MaterialTheme.colorScheme.secondary
                now -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            }
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(color))
                Text(if (status == "revisi" && i == 3) "Revisi" else label, fontSize = 10.sp, maxLines = 2,
                    fontWeight = if (now) FontWeight.Bold else FontWeight.Normal,
                    color = if (now) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}
