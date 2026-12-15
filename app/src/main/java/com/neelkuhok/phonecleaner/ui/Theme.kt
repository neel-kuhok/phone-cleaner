package com.neelkuhok.phonecleaner.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Light, fresh, premium palette
val BgSoft = Color(0xFFFAFCF7)
val BgCard = Color(0xFFFFFFFF)
val GlassWhite = Color(0xCCFFFFFF)
val Teal = Color(0xFF12C2A0)
val TealDeep = Color(0xFF0A9E85)
val Violet = Color(0xFF5B8DEF)
val Sky = Color(0xFF38BDF8)
val Amber = Color(0xFFFF9F43)
val Rose = Color(0xFFFF7A66)
val Mint = Color(0xFF2ED573)
val TextMain = Color(0xFF17233F)
val TextDim = Color(0xFF6B7A99)
val StrokeSoft = Color(0xFFE3E9F7)

val HeroGradient = Brush.linearGradient(listOf(Teal, Sky, Violet))
val SunsetGradient = Brush.linearGradient(listOf(Amber, Rose, Violet))
val PageGradient = Brush.verticalGradient(
    listOf(Color(0xFFE3F7F0), Color(0xFFEAF2FF), Color(0xFFFFF0E9), BgSoft))
val GlowGradient = Brush.radialGradient(
    listOf(Teal.copy(alpha = 0.20f), Color.Transparent))

private val scheme = lightColorScheme(
    primary = TealDeep,
    secondary = Violet,
    tertiary = Rose,
    background = BgSoft,
    surface = BgCard,
    onBackground = TextMain,
    onSurface = TextMain,
    onPrimary = Color.White,
    outline = StrokeSoft,
)

private val typography = Typography(
    headlineLarge = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp, color = TextMain),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TextMain),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextMain),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextMain),
    bodyLarge = TextStyle(fontSize = 16.sp, color = TextMain),
    bodyMedium = TextStyle(fontSize = 14.sp, color = TextDim),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun PhoneCleanerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
