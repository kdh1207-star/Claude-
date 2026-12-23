package com.minhwa.studio.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// 민화 안료에서 가져온 색: 쪽빛(indigo), 주홍(vermilion), 석록(green), 한지(paper)
private val Colors = lightColorScheme(
    primary = Color(0xFF23405F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6EF),
    onPrimaryContainer = Color(0xFF16293D),
    secondary = Color(0xFF3F6B50),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDEADF),
    onSecondaryContainer = Color(0xFF1F3B2A),
    tertiary = Color(0xFF9A3A22),
    tertiaryContainer = Color(0xFFFBE3C8),
    onTertiaryContainer = Color(0xFF5A2A10),
    background = Color(0xFFFBF7EE),
    onBackground = Color(0xFF2A2621),
    surface = Color(0xFFFBF7EE),
    onSurface = Color(0xFF2A2621),
    onSurfaceVariant = Color(0xFF5F574C),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF5EFE2),
    surfaceContainerHigh = Color(0xFFFFFCF6),
    surfaceContainerHighest = Color(0xFFEFE8D8),
    outline = Color(0xFF8D8373),
    outlineVariant = Color(0xFFDDD3C0),
    error = Color(0xFFB3261E),
)

// 부모님이 쓰시기 편하도록 기본보다 한 단계 크게.
private val base = Typography()
private val Type = Typography(
    headlineSmall = base.headlineSmall.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontSize = 23.sp, fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(fontSize = 18.sp, lineHeight = 26.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 16.sp, lineHeight = 23.sp),
    bodySmall = base.bodySmall.copy(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = base.labelLarge.copy(fontSize = 17.sp, lineHeight = 24.sp),
)

@Composable
fun StudioTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Colors, typography = Type, content = content)
