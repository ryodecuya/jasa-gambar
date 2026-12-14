package com.jasagambar.app.ui

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Satu kabupaten/kota beserta provinsinya, dari assets/kota.txt (514 kab/kota, 38 provinsi). */
data class Kota(val name: String, val province: String)

object Kotas {
    @Volatile private var cache: List<Kota>? = null
    fun all(ctx: Context): List<Kota> = cache ?: ctx.assets.open("kota.txt").bufferedReader().useLines { lines ->
        lines.mapNotNull { l -> l.split('|').takeIf { it.size == 2 }?.let { Kota(it[0], it[1]) } }.toList()
    }.also { cache = it }
}

/** Kolom kota: diketuk membuka daftar kab/kota se-Indonesia yang bisa dicari (nama kota atau provinsi). */
@Composable
fun CityField(value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value, {}, readOnly = true, singleLine = true,
            label = { Text("Kota / kabupaten") },
            placeholder = { Text("Pilih kota") },
            leadingIcon = { Icon(Icons.Rounded.LocationOn, null) },
            trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) },
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.matchParentSize().clickable { open = true })
    }
    if (open) CityDialog(value, onClose = { open = false }) { onChange(it); open = false }
}

@Composable
private fun CityDialog(current: String, onClose: () -> Unit, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    val all = remember { Kotas.all(ctx) }
    var q by remember { mutableStateOf("") }
    val words = q.trim().lowercase().split(' ').filter { it.isNotBlank() }
    val list = if (words.isEmpty()) all else all.filter { k ->
        val hay = (k.name + " " + k.province).lowercase()
        words.all { it in hay }
    }.sortedBy { k -> if (k.name.lowercase().removePrefix("kota ").removePrefix("kab. ").startsWith(words.first())) 0 else 1 }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Pilih kota") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchBox(q, { q = it }, "Cari kota atau provinsi")
                Text("${list.size} kab/kota", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                    items(list, key = { it.name + it.province }) { k ->
                        Column(Modifier.fillMaxWidth().clickable { onPick(k.name) }.padding(vertical = 10.dp, horizontal = 4.dp)) {
                            Text(k.name, fontWeight = if (k.name == current) FontWeight.Bold else FontWeight.Normal,
                                color = if (k.name == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                            Text(k.province, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Tutup") } },
        dismissButton = if (current.isNotBlank()) ({ TextButton(onClick = { onPick("") }) { Text("Kosongkan") } }) else null,
    )
}
