package com.example.xvcinematiq

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.xvcinematiq.ui.Xv
import com.example.xvcinematiq.ui.XvTheme
import com.example.xvcinematiq.ui.LilXvScreen
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h2400dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun shoot(name: String, content: @androidx.compose.runtime.Composable (XvViewModel) -> Unit) {
        val vm = XvViewModel(ApplicationProvider.getApplicationContext())
        compose.setContent {
            XvTheme {
                Scaffold(containerColor = Xv.Obsidian, topBar = { XvTopBar(false, {}, {}) }, bottomBar = { XvBottomBar(Tab.ENGINE) {} }) { pad ->
                    Box(Modifier.padding(pad).fillMaxSize().background(Xv.Obsidian)) {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) { content(vm) }
                        StatusPill(vm, Modifier.align(androidx.compose.ui.Alignment.BottomEnd).padding(12.dp))
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test fun registration() {
        compose.setContent { XvTheme { RegistrationGate(XvViewModel(ApplicationProvider.getApplicationContext())) } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screenshots/0_registration.png")
    }
    @Test fun engine() = shoot("1_engine") { EngineScreen(it) }
    @Test fun gameplan() = shoot("2_gameplan") { GameplanScreen(it) }
    @Test fun forge() = shoot("3_forge") { ForgeScreen(it) }
    @Test fun checkout() = shoot("4_checkout") { CheckoutScreen(it) }
    @Test fun treasury() = shoot("5_treasury") { TreasuryScreen(it) }
    @Test fun lilXv() = shoot("7_lil_xv") { LilXvScreen(it) }
    @Test fun launch() = shoot("8_launch") { com.example.xvcinematiq.ui.LaunchScreen(it) }
    @Test fun render() = shoot("6_render") { RenderStudio(it, com.example.xvcinematiq.domain.LicenseTier.LITE_FREE) }
}
