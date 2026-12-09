package com.example.xvcinematiq.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Xv {
    val RoyalBlue = Color(0xFF0D2B7A)
    val RoyalBlueBright = Color(0xFF1E56D9)
    val Gold = Color(0xFFD4AF37)
    val GoldLight = Color(0xFFF5D061)
    val Obsidian = Color(0xFF060A14)
    val Glass = Color(0x331E56D9)
    val GoldGradient = Brush.linearGradient(listOf(Gold, GoldLight, Gold))
    val BlueGradient = Brush.verticalGradient(listOf(RoyalBlueBright, RoyalBlue, Obsidian))
}

private val scheme = darkColorScheme(
    primary = Xv.Gold, onPrimary = Xv.Obsidian, secondary = Xv.RoyalBlueBright, onSecondary = Color.White,
    tertiary = Xv.GoldLight, background = Xv.Obsidian, onBackground = Color.White,
    surface = Color(0xFF0B1226), onSurface = Color.White, surfaceVariant = Xv.RoyalBlue, onSurfaceVariant = Color(0xFFDDE4FF),
    outline = Xv.Gold,
)

@Composable
fun XvTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = scheme, content = content)

@Composable
fun GlassCard(modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Xv.Glass),
        border = BorderStroke(1.dp, Xv.Gold.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.padding(14.dp)) {
            if (title != null) {
                Text(title, color = Xv.GoldLight, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
            }
            content()
        }
    }
}

@Composable
fun GoldButton(text: String, tag: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp).testTag(tag),
        colors = ButtonDefaults.buttonColors(containerColor = Xv.Gold, contentColor = Xv.Obsidian),
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
fun BlueButton(text: String, tag: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick, enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp).testTag(tag),
        border = BorderStroke(1.dp, Xv.GoldLight),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Xv.GoldLight),
    ) { Text(text) }
}

@Composable
fun XvField(value: String, onChange: (String) -> Unit, label: String, tag: String, modifier: Modifier = Modifier,
            error: String? = null, number: Boolean = false, singleLine: Boolean = true) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        isError = error != null, supportingText = error?.let { { Text(it) } },
        singleLine = singleLine,
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
        modifier = modifier.fillMaxWidth().testTag(tag),
    )
}

@Composable
fun Label(text: String, color: Color = Color(0xFFDDE4FF)) = Text(text, color = color, fontSize = 14.sp)

@Composable
fun Badge(text: String, modifier: Modifier = Modifier) = Box(
    modifier.background(Xv.GoldGradient, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp),
) { Text(text, color = Xv.Obsidian, fontWeight = FontWeight.Bold, fontSize = 12.sp) }

fun parseUsd(text: String): com.example.xvcinematiq.domain.Cents? =
    runCatching { com.example.xvcinematiq.domain.Cents.ofUsd(text.trim().removePrefix("$")) }.getOrNull()?.takeIf { it.value >= 0 }
