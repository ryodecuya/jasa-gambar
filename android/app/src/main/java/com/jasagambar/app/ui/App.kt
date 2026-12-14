package com.jasagambar.app.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedCard
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.jasagambar.app.data.Catalog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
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
import androidx.compose.runtime.collectAsState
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
import androidx.credentials.exceptions.NoCredentialException
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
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

internal const val PREF = "jasagambar"

fun savedRole(ctx: Context): String = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("role", "") ?: ""
fun saveRole(ctx: Context, role: String) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("role", role).apply()

/** Jumlah penawaran yang sudah dilihat per proyek (untuk angka di menu Pekerjaan). Disimpan di HP. */
object SeenOffers {
    val map = androidx.compose.runtime.mutableStateMapOf<String, Long>()
    private var loaded = false
    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        ctx.getSharedPreferences("seen_offers", Context.MODE_PRIVATE).all.forEach { (k, v) -> (v as? Long)?.let { map[k] = it } }
    }
    fun mark(ctx: Context, projectId: String, count: Long) {
        if (projectId.isBlank() || (map[projectId] ?: -1L) >= count) return
        map[projectId] = count
        ctx.getSharedPreferences("seen_offers", Context.MODE_PRIVATE).edit().putLong(projectId, count).apply()
    }
}

/** Proyek yang menunggu tindakan saya: dihitung untuk angka di menu Pekerjaan. */
fun needsAction(p: com.jasagambar.app.data.Project, pemberi: Boolean): Boolean =
    if (pemberi) p.status == "review" || p.status == "menunggu_pembayaran" || (p.status == "terbuka" && p.offerCount > (SeenOffers.map[p.id] ?: 0L))
    else p.status == "dikerjakan" || p.status == "revisi"

fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

/** Pesan galat yang mudah dibaca. */
fun errText(e: Throwable): String = e.message?.takeIf { it.isNotBlank() } ?: "Terjadi kesalahan. Coba lagi."

suspend fun signInWithGoogle(ctx: Context) {
    val clientId = ctx.getString(R.string.default_web_client_id)
    val manager = CredentialManager.create(ctx)
    // Utamakan lembar pilih akun Google; bila perangkat tidak menyediakannya, pakai opsi ID Google biasa.
    val result = try {
        manager.getCredential(ctx, GetCredentialRequest.Builder().addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build()).build())
    } catch (e: NoCredentialException) {
        val option = GetGoogleIdOption.Builder().setServerClientId(clientId).setFilterByAuthorizedAccounts(false).setAutoSelectEnabled(false).build()
        manager.getCredential(ctx, GetCredentialRequest.Builder().addCredentialOption(option).build())
    }
    val cred = result.credential
    if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val google = GoogleIdTokenCredential.createFrom(cred.data)
        FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(google.idToken, null)).await()
    } else error("Akun Google tidak dikenali")
}

suspend fun signOut(ctx: Context) {
    com.jasagambar.app.Push.unregister()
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

    var intro by remember { mutableStateOf(!introSeen(ctx)) }
    if (uid.isBlank() && intro) {
        FeatureIntro { markIntroSeen(ctx); intro = false }
        return
    }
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
    var emailLogin by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()),
    ) {
        Box(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                .background(heroBrush)
                .blueprintGrid()
        ) {
            Column(Modifier.statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 36.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Color.White.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Architecture, null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    Text(ctx.getString(R.string.app_name), color = Color.White, style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(8.dp))
                Text("Gambar teknik dikerjakan oleh orang yang tepat", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                Text("Hubungkan kontraktor dengan drafter dan engineer MEP, arsitektur, dan struktur. Dana aman di rekber sampai hasil diterima.",
                    color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Catalog.categories.forEach { c -> HeroChip(c, categoryIcon(c)) }
                }
            }
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 22.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Masuk sebagai apa?", style = MaterialTheme.typography.titleLarge)
            RoleCard(Icons.Rounded.Engineering, "Pekerja", "Drafter atau engineer yang mencari proyek, mengirim penawaran, dan menampilkan portofolio.", role == ROLE_PEKERJA) { onRole(ROLE_PEKERJA) }
            RoleCard(Icons.Rounded.Business, "Pemberi kerja", "Kontraktor, konsultan, atau perusahaan yang memasang proyek dan memilih pekerja.", role == ROLE_PEMBERI) { onRole(ROLE_PEMBERI) }
            Spacer(Modifier.height(4.dp))
            Button(
                enabled = role.isNotBlank() && !busy,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(18.dp),
                onClick = {
                    busy = true
                    scope.launch {
                        try { signInWithGoogle(ctx) }
                        catch (ce: GetCredentialCancellationException) {
                            // Kode 16 / "reauth" = akun dipilih tetapi Google menolak aplikasi ini (SHA-1 belum terdaftar).
                            val m = ce.message.orEmpty()
                            if (m.contains("[16]") || m.contains("reauth", true) || m.contains("developer", true))
                                toast(ctx, "Login Google ditolak: sidik jari SHA-1 aplikasi ini belum terdaftar di Firebase. ($m)")
                        }
                        catch (ne: NoCredentialException) {
                            toast(ctx, "Akun Google tidak bisa dipakai untuk aplikasi ini. Pastikan ada akun Google di perangkat dan SHA-1 aplikasi sudah terdaftar di Firebase.")
                        }
                        catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; toast(ctx, "Gagal masuk: ${errText(e)}") }
                        busy = false
                    }
                },
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                else Icon(Icons.AutoMirrored.Rounded.Login, null)
                Spacer(Modifier.width(10.dp))
                Text(if (busy) "Menghubungkan…" else if (role.isBlank()) "Pilih peran dulu" else "Masuk dengan Google", style = MaterialTheme.typography.titleMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                Text("Tanpa kata sandi. Akun dibuat dari akun Google Anda.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            androidx.compose.material3.TextButton(onClick = { emailLogin = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Masuk dengan email (akun peninjau)", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (emailLogin) EmailLoginDialog { emailLogin = false }
}

/** Login email + sandi untuk akun uji (peninjau Google Play). Akun dibuat manual di Firebase Console. */
@Composable
private fun EmailLoginDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("Masuk dengan email") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Khusus akun yang dibuat oleh tim JasaGambar, misalnya untuk peninjau aplikasi.", style = MaterialTheme.typography.bodySmall)
                androidx.compose.material3.OutlinedTextField(email, { email = it.trim() }, label = { Text("Email") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Email))
                androidx.compose.material3.OutlinedTextField(pass, { pass = it }, label = { Text("Sandi") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password))
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(enabled = !busy && email.isNotBlank() && pass.isNotBlank(), onClick = {
                busy = true
                scope.launch {
                    try {
                        FirebaseAuth.getInstance().signInWithEmailAndPassword(email, pass).await()
                        onClose()
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                        val code = (e as? com.google.firebase.auth.FirebaseAuthException)?.errorCode.orEmpty()
                        toast(ctx, when {
                            code == "ERROR_INVALID_CREDENTIAL" || code == "ERROR_WRONG_PASSWORD" || code == "ERROR_USER_NOT_FOUND" || code == "ERROR_INVALID_EMAIL" -> "Email atau sandi salah."
                            code == "ERROR_OPERATION_NOT_ALLOWED" -> "Login email belum diaktifkan di Firebase (Authentication > Sign-in method > Email/Password)."
                            else -> "Gagal masuk: ${errText(e)}"
                        })
                        busy = false
                    }
                }
            }) { Text(if (busy) "Masuk…" else "Masuk") }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onClose, enabled = !busy) { Text("Batal") } },
    )
}

@Composable
private fun HeroChip(text: String, icon: ImageVector) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp))
        Text(text, color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun RoleCard(icon: ImageVector, title: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surface),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) primary else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconTile(icon, primary, 48)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
                tint = if (selected) primary else MaterialTheme.colorScheme.outline,
            )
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
    const val INTRO = "intro"
    fun project(id: String) = "project/$id"
    fun post(edit: String = "") = "post?edit=$edit"
    fun talent(id: String) = "talent/$id"
    fun chat(other: String) = "chat/$other"
}

@Composable
fun MainNav(me: UserProfile) {
    val nav = rememberNavController()
    Repo.viewerIsTest = me.test
    val ctx = LocalContext.current
    val tabRequest = androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(-1) }
    // Izin notifikasi (Android 13+) diminta sekali, lalu HP didaftarkan untuk menerima push.
    val askPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { }
    androidx.compose.runtime.LaunchedEffect(me.id) {
        SeenOffers.load(ctx)
        com.jasagambar.app.Push.register()
        val prefs = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        if (android.os.Build.VERSION.SDK_INT >= 33 && !prefs.getBoolean("asked_notif", false) &&
            androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            prefs.edit().putBoolean("asked_notif", true).apply()
            askPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    // Notifikasi yang diketuk: buka proyek, chat, atau tab terkait.
    val pending by com.jasagambar.app.Push.pendingRoute.collectAsState()
    androidx.compose.runtime.LaunchedEffect(pending) {
        val r = pending ?: return@LaunchedEffect
        com.jasagambar.app.Push.pendingRoute.value = null
        nav.popBackStack(Routes.MAIN, inclusive = false)
        if (r.startsWith("tab/")) tabRequest.intValue = r.removePrefix("tab/").toIntOrNull() ?: 0
        else nav.navigate(r)
    }
    NavHost(nav, startDestination = Routes.MAIN) {
        composable(Routes.MAIN) { MainTabs(me, nav, tabRequest) }
        composable(Routes.PROJECT) { ProjectDetail(it.arguments?.getString("id") ?: "", me, nav) }
        composable(Routes.POST) { PostProject(it.arguments?.getString("edit") ?: "", me, nav) }
        composable(Routes.TALENT) { TalentDetail(it.arguments?.getString("id") ?: "", me, nav) }
        composable(Routes.CHAT) { ChatScreen(it.arguments?.getString("other") ?: "", me, nav) }
        composable(Routes.EDIT_PROFILE) { SetupProfile(me.role, me) { nav.popBackStack() } }
        composable(Routes.INTRO) { FeatureIntro { nav.popBackStack() } }
    }
}

@Composable
fun MainTabs(me: UserProfile, nav: NavHostController, tabRequest: androidx.compose.runtime.MutableIntState? = null) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val pemberi = me.role == ROLE_PEMBERI
    val req = tabRequest?.intValue ?: -1
    androidx.compose.runtime.LaunchedEffect(req) { if (req >= 0) { tab = req; tabRequest?.intValue = -1 } }
    // Angka (badge) di menu: pesan belum dibaca dan proyek yang menunggu tindakan.
    val chats by remember { Repo.chats() }.collectAsState(initial = emptyList())
    // Pesan baru yang sudah sampai ke HP ini: pengirim melihat centang dua.
    androidx.compose.runtime.LaunchedEffect(chats) { chats.filter { it.undeliveredFor(Repo.uid) }.forEach { Repo.markDelivered(it.id, it.lastAt) } }
    val work by remember { if (pemberi) Repo.myProjects() else Repo.assignedProjects() }.collectAsState(initial = emptyList())
    val badges = mapOf(
        2 to work.count { needsAction(it, pemberi) },
        3 to chats.count { it.unreadFor(Repo.uid) },
    )
    val tabs = listOf(
        Triple(if (pemberi) "Proyek" else "Cari", Icons.Rounded.Home, 0),
        Triple("Talenta", Icons.Rounded.PersonSearch, 1),
        Triple("Pekerjaan", Icons.Rounded.Work, 2),
        Triple("Pesan", Icons.Rounded.Forum, 3),
        Triple("Akun", Icons.Rounded.AccountCircle, 4),
    )
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp, modifier = Modifier.shadow(16.dp)) {
                tabs.forEach { (label, icon, i) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = {
                            val n = badges[i] ?: 0
                            androidx.compose.material3.BadgedBox(badge = {
                                if (n > 0) androidx.compose.material3.Badge { Text(if (n > 99) "99+" else n.toString()) }
                            }) { Icon(icon, null) }
                        },
                        label = { Text(label, maxLines = 1, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Medium) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary, selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).then(if (tab <= 1) Modifier else Modifier.statusBarsPadding())) {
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
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledTonalIconButton(onClick = { nav.popBackStack() }) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali")
        }
        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1)
    }
}
