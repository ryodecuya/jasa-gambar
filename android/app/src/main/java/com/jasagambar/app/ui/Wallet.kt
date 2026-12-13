package com.jasagambar.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.jasagambar.app.data.Bank
import com.jasagambar.app.data.Catalog
import com.jasagambar.app.data.PrivateInfo
import com.jasagambar.app.data.Repo
import com.jasagambar.app.data.rupiah
import kotlinx.coroutines.launch

/** Saldo pekerja: pembayaran proyek masuk ke sini, lalu ditarik ke rekening. */
@Composable
fun WalletSection(priv: PrivateInfo) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val wallet by remember { Repo.wallet() }.collectAsState(initial = null)
    val withdrawals by remember { Repo.withdrawals() }.collectAsState(initial = emptyList())
    var withdrawDlg by remember { mutableStateOf(false) }
    var bankDlg by remember { mutableStateOf(false) }
    val hasBank = priv.bankCode.isNotBlank() && priv.bankAccount.isNotBlank()

    Section("Saldo") {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF064E4E), Teal, Color(0xFF34C3B5))))
                .blueprintGrid()
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AccountBalanceWallet, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text("Saldo bisa ditarik", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                }
                Text(rupiah(wallet?.balance ?: 0), style = MaterialTheme.typography.headlineLarge, color = Color.White)
                Text("Total pendapatan ${rupiah(wallet?.totalEarned ?: 0)}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                    Button(
                        enabled = (wallet?.balance ?: 0) > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF064E4E), disabledContainerColor = Color.White.copy(alpha = 0.35f), disabledContentColor = Color.White),
                        onClick = { if (!hasBank) { toast(ctx, "Atur rekening pencairan dulu."); bankDlg = true } else withdrawDlg = true },
                    ) { Text("Tarik saldo") }
                    OutlinedButton(
                        onClick = { bankDlg = true },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    ) { Text(if (hasBank) "Ubah rekening" else "Atur rekening") }
                }
            }
        }
        Text(
            if (hasBank) "Rekening: ${priv.bankName} · ${priv.bankAccount} a.n. ${priv.bankHolder}"
            else "Pembayaran proyek masuk ke saldo ini setelah pemberi kerja menerima hasil. Atur rekening untuk menariknya.",
            style = MaterialTheme.typography.bodySmall,
        )
    }

    if (withdrawals.isNotEmpty()) {
        Section("Riwayat penarikan") {
            withdrawals.forEach { w ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconTile(Icons.Rounded.AccountBalance, Teal, 40)
                    Column(Modifier.weight(1f)) {
                        Text("${rupiah(w.amount)} ke ${w.bankName}", fontWeight = FontWeight.SemiBold)
                        Text("${Catalog.withdrawalLabel[w.status] ?: w.status} · ${waktu(w.createdAt)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (w.status == "diproses" || w.status == "perlu_dicek") {
                        TextButton(onClick = {
                            scope.launch { runCatching { Repo.refreshWithdrawal(w.id) }.onFailure { if (it !is kotlinx.coroutines.CancellationException) toast(ctx, errText(it)) } }
                        }) { Text("Perbarui") }
                    }
                }
            }
        }
    }

    if (withdrawDlg) WithdrawDialog(wallet?.balance ?: 0, priv) { withdrawDlg = false }
    if (bankDlg) BankDialog(priv) { bankDlg = false }
}

@Composable
private fun WithdrawDialog(balance: Long, priv: PrivateInfo, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var amount by remember { mutableStateOf(balance.toString()) }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("Tarik saldo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Saldo ${rupiah(balance)}. Dana dikirim ke ${priv.bankName} ${priv.bankAccount} a.n. ${priv.bankHolder}.")
                OutlinedTextField(amount, { amount = it.filter(Char::isDigit).take(11) }, label = { Text("Jumlah (Rp)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                if (busy) Text("Memproses…")
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                val a = amount.toLongOrNull() ?: 0
                if (a <= 0 || a > balance) { toast(ctx, "Jumlah tidak valid."); return@TextButton }
                busy = true
                scope.launch {
                    try {
                        val s = Repo.withdraw(a)
                        toast(ctx, when (s) {
                            "diproses" -> "Penarikan sedang ditransfer ke rekening Anda."
                            "menunggu" -> "Penarikan tercatat dan akan segera ditransfer."
                            else -> "Penarikan tercatat dan sedang dicek."
                        })
                        onClose()
                    } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; toast(ctx, errText(e)) }
                    busy = false
                }
            }) { Text("Tarik") }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = !busy) { Text("Batal") } },
    )
}

@Composable
private fun BankDialog(priv: PrivateInfo, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var banks by remember { mutableStateOf(Catalog.fallbackBanks) }
    LaunchedEffect(Unit) { runCatching { Repo.banks() }.onSuccess { if (it.isNotEmpty()) banks = it } }
    var bank by remember { mutableStateOf(Bank(priv.bankCode, priv.bankName)) }
    var acc by remember { mutableStateOf(priv.bankAccount) }
    var holder by remember { mutableStateOf(priv.bankHolder) }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("Rekening pencairan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Dropdown("Bank", bank.name.ifBlank { bank.code }, banks.map { it.name.ifBlank { it.code } }) { name ->
                    banks.firstOrNull { (it.name.ifBlank { it.code }) == name }?.let { bank = it }
                }
                OutlinedTextField(acc, { acc = it.filter(Char::isDigit).take(20) }, label = { Text("Nomor rekening") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(holder, { holder = it.take(100) }, label = { Text("Atas nama") }, singleLine = true)
                if (busy) Text("Memeriksa rekening…")
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                if (bank.code.isBlank() || acc.isBlank() || holder.isBlank()) { toast(ctx, "Lengkapi bank, nomor rekening, dan nama."); return@TextButton }
                busy = true
                scope.launch {
                    try {
                        val checked = Repo.validateBank(bank.code, acc)
                        val name = checked.ifBlank { holder.trim() }
                        Repo.savePrivate(priv.copy(bankCode = bank.code, bankName = bank.name.ifBlank { bank.code }, bankAccount = acc, bankHolder = name))
                        toast(ctx, if (checked.isNotBlank()) "Rekening terverifikasi a.n. $checked" else "Rekening tersimpan")
                        onClose()
                    } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; toast(ctx, errText(e)) }
                    busy = false
                }
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = !busy) { Text("Batal") } },
    )
}
