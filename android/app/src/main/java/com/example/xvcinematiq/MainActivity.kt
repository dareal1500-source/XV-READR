package com.example.xvcinematiq

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.xvcinematiq.domain.*
import com.example.xvcinematiq.ui.*

class XvApp : Application()

enum class Tab(val label: String, val icon: ImageVector, val tag: String, val ownerOnly: Boolean = false) {
    LIL_XV("Lil XV", Icons.Filled.SmartToy, "tab_lil_xv"),
    SUITES("Suites", Icons.Filled.Dashboard, "tab_suites"),
    ENGINE("Engine", Icons.Filled.Movie, "tab_engine"),
    MARKETING("Gameplan", Icons.Filled.Campaign, "tab_marketing"),
    LAUNCH("Launch", Icons.Filled.RocketLaunch, "tab_launch", ownerOnly = true),
    FORGE("Forge", Icons.Filled.Code, "tab_forge", ownerOnly = true),
    CHECKOUT("Checkout", Icons.Filled.ShoppingCart, "tab_checkout"),
    TREASURY("Treasury", Icons.Filled.AccountBalance, "tab_treasury"),
}

class MainActivity : ComponentActivity() {
    private val vm: XvViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { XvTheme { XvRoot(vm) } }
    }

    // Mi$ta1500 plays only while the app is on screen.
    override fun onStart() { super.onStart(); vm.setForeground(true) }
    override fun onStop() { vm.setForeground(false); super.onStop() }
}

@Composable
fun XvRoot(vm: XvViewModel) {
    val customer by vm.customer.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.clearMessage() } }

    Surface(Modifier.fillMaxSize().background(Xv.Obsidian), color = Xv.Obsidian) {
        if (customer == null) {
            RegistrationGate(vm)
        } else {
            var tab by rememberSaveable { mutableStateOf(Tab.SUITES) }
            var confirmPublic by remember { mutableStateOf(false) }
            var askOwner by remember { mutableStateOf(false) }
            val isOwner by vm.ownerUnlocked.collectAsStateWithLifecycle()
            val tabs = Tab.values().filter { !it.ownerOnly || isOwner }
            LaunchedEffect(isOwner) { if (tab !in tabs) tab = Tab.SUITES }
            val tabRequest by vm.tabRequest.collectAsStateWithLifecycle()
            LaunchedEffect(tabRequest) {
                tabRequest?.let { name -> Tab.values().firstOrNull { it.name == name && it in tabs }?.let { tab = it }; vm.consumeTabRequest() }
            }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth >= 700.dp
                Scaffold(
                    containerColor = Xv.Obsidian,
                    snackbarHost = { SnackbarHost(snackbar) },
                    topBar = { XvTopBar(settings.isPublicReleaseEnabled, onGoPublic = { confirmPublic = true }, onLock = vm::lockPrivate,
                        isOwner = isOwner, onCrestLongPress = { if (isOwner) vm.lockOwner() else askOwner = true }) },
                    bottomBar = { if (!wide) XvBottomBar(tab, tabs) { tab = it } },
                ) { pad ->
                    Row(Modifier.padding(pad).fillMaxSize()) {
                        if (wide) XvRail(tab, tabs) { tab = it }
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                                when (tab) {
                                    Tab.LIL_XV -> LilXvScreen(vm)
                                    Tab.LAUNCH -> LaunchScreen(vm)
                                    Tab.SUITES -> SuitesScreen(vm)
                                    Tab.ENGINE -> EngineScreen(vm)
                                    Tab.MARKETING -> GameplanScreen(vm)
                                    Tab.FORGE -> ForgeScreen(vm)
                                    Tab.CHECKOUT -> CheckoutScreen(vm)
                                    Tab.TREASURY -> TreasuryScreen(vm)
                                }
                                Spacer(Modifier.height(120.dp))
                            }
                            StatusPill(vm, Modifier.align(Alignment.BottomEnd).padding(12.dp))
                        }
                    }
                }
            }
            if (askOwner) OwnerUnlockDialog(vm, firstTime = settings.ownerPinHash.isEmpty()) { askOwner = false }
            if (confirmPublic) {
                AlertDialog(
                    onDismissRequest = { confirmPublic = false },
                    title = { Text("GO PUBLIC?") },
                    text = { Text("This turns on live posting, promo waves and Make.com webhooks. Staged items stay staged until you send them from Forge.") },
                    confirmButton = { GoldButton("GO PUBLIC", "confirm_go_public") { vm.goPublic(); confirmPublic = false } },
                    dismissButton = { BlueButton("Stay private", "cancel_go_public") { confirmPublic = false } },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun XvTopBar(isPublic: Boolean, onGoPublic: () -> Unit, onLock: () -> Unit, isOwner: Boolean = true, onCrestLongPress: () -> Unit = {}) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Xv.RoyalBlue),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.crest_xv_motion), contentDescription = "XV Cinematiq crest",
                    modifier = Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape).testTag("crest").pointerInput(Unit) { detectTapGestures(onLongPress = { onCrestLongPress() }) })
                Column {
                    Text("XV Cinematiq", color = Xv.GoldLight, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    Text("Powered by XV DYNO", fontSize = 11.sp, color = androidx.compose.ui.graphics.Color.White, maxLines = 1)
                }
            }
        },
        actions = {
            val state = ReleaseState(isPublic)
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 8.dp)) {
                Text(if (isPublic) state.badge else "PRIVATE • LAUNCH DEC 31", fontSize = 10.sp, maxLines = 1, color = if (isPublic) Xv.GoldLight else androidx.compose.ui.graphics.Color(0xFFFFB4AB))
                if (isOwner) {
                    if (isPublic) BlueButton("Lock Private", "lock_private", onClick = onLock)
                    else GoldButton("GO PUBLIC", "go_public", onClick = onGoPublic)
                }
            }
        },
    )
}

@Composable
fun XvBottomBar(selected: Tab, tabs: List<Tab> = Tab.values().toList(), onSelect: (Tab) -> Unit) {
    NavigationBar(containerColor = Xv.RoyalBlue) {
        tabs.forEach { t ->
            NavigationBarItem(
                selected = t == selected, onClick = { onSelect(t) },
                icon = { Icon(t.icon, contentDescription = t.label) }, label = { Text(t.label, maxLines = 1, softWrap = false) },
                alwaysShowLabel = tabs.size <= 5,
                modifier = Modifier.testTag(t.tag),
                colors = NavigationBarItemDefaults.colors(selectedIconColor = Xv.Obsidian, indicatorColor = Xv.Gold, unselectedIconColor = Xv.GoldLight, unselectedTextColor = Xv.GoldLight, selectedTextColor = Xv.GoldLight),
            )
        }
    }
}

@Composable
fun XvRail(selected: Tab, tabs: List<Tab> = Tab.values().toList(), onSelect: (Tab) -> Unit) {
    NavigationRail(containerColor = Xv.RoyalBlue) {
        tabs.forEach { t ->
            NavigationRailItem(
                selected = t == selected, onClick = { onSelect(t) },
                icon = { Icon(t.icon, contentDescription = t.label) }, label = { Text(t.label) },
                modifier = Modifier.testTag(t.tag + "_rail"),
                colors = NavigationRailItemDefaults.colors(selectedIconColor = Xv.Obsidian, indicatorColor = Xv.Gold, unselectedIconColor = Xv.GoldLight, unselectedTextColor = Xv.GoldLight, selectedTextColor = Xv.GoldLight),
            )
        }
    }
}

@Composable
fun StatusPill(vm: XvViewModel, modifier: Modifier = Modifier) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val countdown by vm.restoreCountdown.collectAsStateWithLifecycle()
    val episodes by vm.episodes.collectAsStateWithLifecycle()
    val player = Mista1500Player(s.tier, s.mistaMuted, s.mistaTrack)
    val phase by vm.audioPhase.collectAsStateWithLifecycle()
    val playlist by vm.playlist.collectAsStateWithLifecycle()
    val track = playlist.getOrNull(player.indexIn(playlist.size))
    Column(
        modifier.background(Xv.RoyalBlue.copy(alpha = 0.92f), RoundedCornerShape(16.dp)).padding(10.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.crest_xv_motion), contentDescription = "Crowned elephant badge", modifier = Modifier.size(28.dp).clip(androidx.compose.foundation.shape.CircleShape))
            Spacer(Modifier.width(6.dp))
            Badge(s.tier.badge)
            Spacer(Modifier.width(6.dp))
            Text("Dominance ${episodes.firstOrNull()?.dominanceScore ?: 0}/99", color = Xv.GoldLight, fontSize = 12.sp)
        }
        Text("Memory restore in ${countdown}s", color = androidx.compose.ui.graphics.Color.White, fontSize = 11.sp)
        Row(
            Modifier.heightIn(min = 48.dp).clickable { vm.toggleMistaMute() }.testTag("mista_pill"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (phase == AudioPhase.PLAYING || phase == AudioPhase.BUFFERING) Icons.Filled.MusicNote else Icons.Filled.MusicOff,
                contentDescription = if (s.tier.isPaid) "Mute or unmute Mi\$ta1500 music" else "Mi\$ta1500 music", tint = Xv.Gold)
            Text(player.pillLabel(phase, track), color = Xv.GoldLight, fontSize = 12.sp, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 190.dp))
            IconButton(onClick = vm::nextMistaTrack, modifier = Modifier.testTag("mista_next")) {
                Icon(Icons.Filled.Shuffle, contentDescription = "Play a different Mi\$ta1500 song", tint = Xv.Gold)
            }
        }
        val spotify by vm.spotifyUrl.collectAsState()
        val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
        val videos by vm.youtube.collectAsState()
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            spotify?.let { link ->
                Text("Listen on Spotify ↗", color = Xv.Gold, fontSize = 12.sp,
                    modifier = Modifier.heightIn(min = 48.dp).clickable { runCatching { uriHandler.openUri(link) } }.padding(vertical = 14.dp).testTag("mista_spotify"))
            }
            if (videos.isNotEmpty()) {
                Text("Watch on YouTube ↗", color = Xv.Gold, fontSize = 12.sp,
                    modifier = Modifier.heightIn(min = 48.dp).clickable { runCatching { uriHandler.openUri(videos.random()) } }.padding(vertical = 14.dp).testTag("mista_youtube"))
            }
        }
    }
}

@Composable
fun RegistrationGate(vm: XvViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var dob by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var region by rememberSaveable { mutableStateOf("") }
    var consent by rememberSaveable { mutableStateOf(false) }
    var allowSale by rememberSaveable { mutableStateOf(false) }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    Column(
        Modifier.fillMaxSize().background(Xv.BlueGradient).verticalScroll(rememberScrollState()).systemBarsPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(R.drawable.logo_xv_ecosystem), contentDescription = "XV Ecosystem logo", modifier = Modifier.size(180.dp).clip(RoundedCornerShape(24.dp)))
        Text("XV Cinematiq", color = Xv.GoldLight, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Create your studio account (18+)", color = androidx.compose.ui.graphics.Color.White)
        GlassCard(title = "Customer Registration") {
            XvField(name, { name = it }, "Full legal name", "reg_name", error = errors["name"])
            XvField(address, { address = it }, "Street address", "reg_address", error = errors["address"])
            XvField(dob, { dob = it }, "Date of birth (MM/DD/YYYY)", "reg_dob", error = errors["dob"])
            XvField(email, { email = it }, "Email", "reg_email", error = errors["email"])
            XvField(region, { region = it }, "State / region (for analytics)", "reg_region")
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
                Checkbox(consent, { consent = it }, modifier = Modifier.testTag("reg_consent"))
                Label("I'm 18+ and accept the Terms (incl. the Lite 40/50/10 revenue split) and Privacy Policy, and agree to analytics.")
            }
            errors["consent"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
                Checkbox(allowSale, { allowSale = it }, modifier = Modifier.testTag("reg_allow_sale"))
                Label("Allow XV Industries to share my email with ad partners. Leave unchecked for \"Do not sell or share my info\".")
            }
            Label("Your address and birth date are only used to verify your account and are never sold.", Xv.GoldLight)
            var showPolicy by remember { mutableStateOf(false) }
            BlueButton("Read Terms & Privacy Policy", "reg_policy", Modifier.fillMaxWidth()) { showPolicy = true }
            if (showPolicy) PolicyDialog { showPolicy = false }
            Spacer(Modifier.height(10.dp))
            GoldButton("Enter the Studio", "reg_submit", Modifier.fillMaxWidth()) {
                vm.register(RegistrationForm(name, address, dob, email, consent, allowSale), region.ifBlank { "unknown" }) { errors = it }
            }
        }
    }
}

@Composable
fun OwnerUnlockDialog(vm: XvViewModel, firstTime: Boolean, onDone: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(if (firstTime) "Set Owner Passcode" else "Owner Motherboard") },
        text = {
            Column {
                if (firstTime) Label("Choose a passcode (6+ digits). Only you will use it to open the owner controls.")
                OutlinedTextField(pin, { pin = it.filter(Char::isDigit) }, label = { Text("Passcode") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
                    isError = error != null, supportingText = error?.let { { Text(it) } }, modifier = Modifier.testTag("owner_pin"))
            }
        },
        confirmButton = { GoldButton("Unlock", "owner_unlock") { vm.unlockOwner(pin) { e -> if (e == null) onDone() else error = e } } },
        dismissButton = { BlueButton("Cancel", "owner_cancel", onClick = onDone) },
    )
}

@Composable
fun PolicyDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Privacy Policy") },
        text = {
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { ctx -> android.webkit.WebView(ctx).apply {
                    settings.javaScriptEnabled = false
                    loadUrl("file:///android_asset/privacy_policy.html")
                } },
                modifier = Modifier.fillMaxWidth().height(420.dp).testTag("policy_webview"),
            )
        },
        confirmButton = { GoldButton("Close", "policy_close", onClick = onClose) },
    )
}
