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

enum class Tab(val label: String, val icon: ImageVector, val tag: String) {
    ENGINE("Engine", Icons.Filled.Movie, "tab_engine"),
    MARKETING("Gameplan", Icons.Filled.Campaign, "tab_marketing"),
    FORGE("Forge", Icons.Filled.Code, "tab_forge"),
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
            var tab by rememberSaveable { mutableStateOf(Tab.ENGINE) }
            var confirmPublic by remember { mutableStateOf(false) }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth >= 700.dp
                Scaffold(
                    containerColor = Xv.Obsidian,
                    snackbarHost = { SnackbarHost(snackbar) },
                    topBar = { XvTopBar(settings.isPublicReleaseEnabled, onGoPublic = { confirmPublic = true }, onLock = vm::lockPrivate) },
                    bottomBar = { if (!wide) XvBottomBar(tab) { tab = it } },
                ) { pad ->
                    Row(Modifier.padding(pad).fillMaxSize()) {
                        if (wide) XvRail(tab) { tab = it }
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                                when (tab) {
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
fun XvTopBar(isPublic: Boolean, onGoPublic: () -> Unit, onLock: () -> Unit) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Xv.RoyalBlue),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_crowned_elephant), contentDescription = "XV Cinematiq crest", modifier = Modifier.size(36.dp))
                Column {
                    Text("XV Cinematiq", color = Xv.GoldLight, fontWeight = FontWeight.Bold)
                    Text("Powered by XV DYNO • XV Industries LLC", fontSize = 11.sp, color = androidx.compose.ui.graphics.Color.White)
                }
            }
        },
        actions = {
            val state = ReleaseState(isPublic)
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(end = 8.dp)) {
                Text(state.badge, fontSize = 10.sp, color = if (isPublic) Xv.GoldLight else androidx.compose.ui.graphics.Color(0xFFFFB4AB))
                if (isPublic) BlueButton("Lock Private", "lock_private", onClick = onLock)
                else GoldButton("GO PUBLIC", "go_public", onClick = onGoPublic)
            }
        },
    )
}

@Composable
fun XvBottomBar(selected: Tab, onSelect: (Tab) -> Unit) {
    NavigationBar(containerColor = Xv.RoyalBlue) {
        Tab.values().forEach { t ->
            NavigationBarItem(
                selected = t == selected, onClick = { onSelect(t) },
                icon = { Icon(t.icon, contentDescription = t.label) }, label = { Text(t.label) },
                modifier = Modifier.testTag(t.tag),
                colors = NavigationBarItemDefaults.colors(selectedIconColor = Xv.Obsidian, indicatorColor = Xv.Gold, unselectedIconColor = Xv.GoldLight, unselectedTextColor = Xv.GoldLight, selectedTextColor = Xv.GoldLight),
            )
        }
    }
}

@Composable
fun XvRail(selected: Tab, onSelect: (Tab) -> Unit) {
    NavigationRail(containerColor = Xv.RoyalBlue) {
        Tab.values().forEach { t ->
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
    Column(
        modifier.background(Xv.RoyalBlue.copy(alpha = 0.92f), RoundedCornerShape(16.dp)).padding(10.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.ic_crowned_elephant), contentDescription = "Crowned elephant badge", modifier = Modifier.size(28.dp))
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
            Icon(if (player.isPlaying) Icons.Filled.MusicNote else Icons.Filled.MusicOff, contentDescription = "Toggle Mi\$ta1500 audio", tint = Xv.Gold)
            Text(player.pillLabel, color = Xv.GoldLight, fontSize = 12.sp)
            IconButton(onClick = vm::nextMistaTrack, modifier = Modifier.testTag("mista_next")) {
                Icon(Icons.Filled.Shuffle, contentDescription = "Shuffle next Mi\$ta1500 track", tint = Xv.Gold)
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
        Image(painterResource(R.drawable.ic_crowned_elephant), contentDescription = "XV Cinematiq crest", modifier = Modifier.size(96.dp))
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
            Spacer(Modifier.height(10.dp))
            GoldButton("Enter the Studio", "reg_submit", Modifier.fillMaxWidth()) {
                vm.register(RegistrationForm(name, address, dob, email, consent, allowSale), region.ifBlank { "unknown" }) { errors = it }
            }
        }
    }
}
