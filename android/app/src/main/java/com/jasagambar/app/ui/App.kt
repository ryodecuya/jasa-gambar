package com.jasagambar.app.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.jasagambar.app.R
import com.jasagambar.app.data.ROLE_PEKERJA
import com.jasagambar.app.data.ROLE_PEMBERI
import com.jasagambar.app.data.Repo
import com.jasagambar.app.data.UserProfile
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val PREF = "jasagambar"

fun savedRole(ctx: Context): String = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("role", "") ?: ""
fun saveRole(ctx: Context, role: String) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("role", role).apply()

fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

/** Pesan galat yang mudah dibaca. */
fun errText(e: Throwable): String = e.message?.takeIf { it.isNotBlank() } ?: "Terjadi kesalahan. Coba lagi."

suspend fun signInWithGoogle(ctx: Context) {
    val option = GetSignInWithGoogleOption.Builder(ctx.getString(R.string.default_web_client_id)).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val result = CredentialManager.create(ctx).getCredential(ctx, request)
    val cred = result.credential
    if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val google = GoogleIdTokenCredential.createFrom(cred.data)
        FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(google.idToken, null)).await()
    } else error("Akun Google tidak dikenali")
}

suspend fun signOut(ctx: Context) {
    FirebaseAuth.getInstance().signOut()
    runCatching { CredentialManager.create(ctx).clearCredentialState(androidx.credentials.ClearCredentialStateRequest()) }
}

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    var uid by remember { mutableStateOf(Repo.uid) }
    DisposableEffect(Unit) {
        val l = FirebaseAuth.AuthStateListener { uid = it.currentUser?.uid ?: "" }
        FirebaseAuth.getInstance().addAuthStateListener(l)
        onDispose { FirebaseAuth.getInstance().removeAuthStateListener(l) }
    }
    var role by remember { mutableStateOf(savedRole(ctx)) }

    if (uid.isBlank()) {
        Welcome(role, onRole = { role = it; saveRole(ctx, it) })
        return
    }
    val state by produceState<Pair<Boolean, UserProfile?>>(false to null, uid) {
        Repo.profile(uid).collect { value = true to it }
    }
    val (loaded, profile) = state
    when {
        !loaded -> Loading()
        profile == null -> SetupProfile(role.ifBlank { ROLE_PEKERJA }, null) {}
        else -> key(profile.role) { MainNav(profile) }
    }
}

@Composable
fun Welcome(role: String, onRole: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Text(ctx.getString(R.string.app_name), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        Text("Gambar MEP, arsitektur, dan struktur dikerjakan oleh orang yang tepat", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text("Masuk sebagai apa?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
        RoleCard("Pekerja", "Drafter atau engineer yang mencari proyek gambar, mengirim penawaran, dan menampilkan portofolio.", role == ROLE_PEKERJA) { onRole(ROLE_PEKERJA) }
        RoleCard("Pemberi kerja", "Kontraktor, konsultan, atau perusahaan yang memasang proyek gambar dan memilih pekerja.", role == ROLE_PEMBERI) { onRole(ROLE_PEMBERI) }
        Button(
            enabled = role.isNotBlank() && !busy,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            onClick = {
                busy = true
                scope.launch {
                    try { signInWithGoogle(ctx) }
                    catch (ce: GetCredentialCancellationException) { /* dibatalkan pengguna */ }
                    catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; toast(ctx, "Gagal masuk: ${errText(e)}") }
                    busy = false
                }
            },
        ) { Text(if (busy) "Menghubungkan…" else "Masuk dengan Google") }
        Text("Akun dibuat otomatis memakai akun Google Anda, tanpa kata sandi.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun RoleCard(title: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
        ),
        border = if (selected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.secondary) else null,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(desc, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

object Routes {
    const val MAIN = "main"
    const val PROJECT = "project/{id}"
    const val POST = "post?edit={edit}"
    const val TALENT = "talent/{id}"
    const val CHAT = "chat/{other}"
    const val EDIT_PROFILE = "editProfile"
    fun project(id: String) = "project/$id"
    fun post(edit: String = "") = "post?edit=$edit"
    fun talent(id: String) = "talent/$id"
    fun chat(other: String) = "chat/$other"
}

@Composable
fun MainNav(me: UserProfile) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = Routes.MAIN) {
        composable(Routes.MAIN) { MainTabs(me, nav) }
        composable(Routes.PROJECT) { ProjectDetail(it.arguments?.getString("id") ?: "", me, nav) }
        composable(Routes.POST) { PostProject(it.arguments?.getString("edit") ?: "", me, nav) }
        composable(Routes.TALENT) { TalentDetail(it.arguments?.getString("id") ?: "", me, nav) }
        composable(Routes.CHAT) { ChatScreen(it.arguments?.getString("other") ?: "", me, nav) }
        composable(Routes.EDIT_PROFILE) { SetupProfile(me.role, me) { nav.popBackStack() } }
    }
}

@Composable
fun MainTabs(me: UserProfile, nav: NavHostController) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val pemberi = me.role == ROLE_PEMBERI
    val tabs = listOf(
        Triple(if (pemberi) "Proyek" else "Cari proyek", Icons.Filled.Home, 0),
        Triple("Talenta", Icons.Filled.Search, 1),
        Triple("Pekerjaan", Icons.AutoMirrored.Filled.List, 2),
        Triple("Pesan", Icons.Filled.Email, 3),
        Triple("Akun", Icons.Filled.Person, 4),
    )
    Scaffold(bottomBar = {
        NavigationBar {
            tabs.forEach { (label, icon, i) ->
                NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(icon, null) }, label = { Text(label, maxLines = 1) })
            }
        }
    }) { pad ->
        Column(Modifier.padding(pad)) {
            when (tab) {
                0 -> ProjectList(me, nav)
                1 -> TalentList(nav)
                2 -> MyWork(me, nav)
                3 -> ChatList(me, nav)
                else -> Account(me, nav)
            }
        }
    }
}

@Composable
fun BackBar(title: String, nav: NavHostController) {
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        androidx.compose.material3.IconButton(onClick = { nav.popBackStack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali")
        }
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
}

