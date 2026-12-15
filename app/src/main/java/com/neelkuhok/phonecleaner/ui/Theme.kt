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

// Light, fresh, premium palette — leaf-green mascot theme (own colours)
val BgSoft = Color(0xFFF7FBF2)
val BgCard = Color(0xFFFFFFFF)
val GlassWhite = Color(0xE6FFFFFF)
val Teal = Color(0xFF12C2A0)
val TealDeep = Color(0xFF0A9E85)
val Leaf = Color(0xFF35C759)
val LeafDeep = Color(0xFF1FA84F)
val Lime = Color(0xFF8FE388)
val Violet = Color(0xFF5B8DEF)
val Sky = Color(0xFF38BDF8)
val Amber = Color(0xFFFF9F43)
val Rose = Color(0xFFFF7A66)
val Mint = Color(0xFF2ED573)
val TextMain = Color(0xFF14302B)
val TextDim = Color(0xFF5F7A72)
val StrokeSoft = Color(0xFFDDEEE2)

val HeroGradient = Brush.linearGradient(listOf(Lime, Leaf, Teal))
val SunsetGradient = Brush.linearGradient(listOf(Amber, Rose, Violet))
val PageGradient = Brush.verticalGradient(
    listOf(Color(0xFFE4F7E4), Color(0xFFF2FAEC), Color(0xFFFFF6E8), BgSoft))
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
