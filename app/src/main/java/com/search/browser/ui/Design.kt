package com.search.browser.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.HomeWall
import com.search.browser.model.Look

/**
 * Search app-wide palette:
 * - Supports neutral Light / Dark monochrome (Search-iOS / macOS Design.swift)
 * - Supports pure #000000 Monochrome AMOLED mode (overrides wallpaper & space tinting)
 * - Supports "A colour per space" soft Space palettes (Rose, Sky, Sage, Sand, Lavender)
 * - Supports wallpaper-matched whole-app theming for every built-in painting & solid colour
 *   (Custom pictures intentionally keep the clean neutral palette).
 */
data class SearchPalette(
    val isDark: Boolean,
    val ground: Color,
    val ink: Color,
    val muted: Color,
    val faint: Color,
    val hairline: Color,
    val wash: Color,
    val pinLive: Color,
    val backdrop: Color,
    val glassFill: Color
)

private fun gray(white: Float, alpha: Float = 1f) = Color(white, white, white, alpha)

val LightSearchPalette = SearchPalette(
    isDark = false,
    ground = gray(1.00f),
    ink = gray(0.09f),
    muted = gray(0.55f),
    faint = gray(0.83f),
    hairline = gray(0.91f),
    wash = gray(0.937f),
    pinLive = gray(0.90f),
    backdrop = gray(0.86f),
    glassFill = gray(1.00f, 0.90f)
)

val DarkSearchPalette = SearchPalette(
    isDark = true,
    ground = gray(0.11f),
    ink = gray(0.93f),
    muted = gray(0.58f),
    faint = gray(0.32f),
    hairline = gray(0.20f),
    wash = gray(0.175f),
    pinLive = gray(0.21f),
    backdrop = gray(0.04f),
    glassFill = gray(0.14f, 0.92f)
)

/** True #000000 OLED monochrome palette — overrides wallpaper & space tinting across the entire app UI. */
val AmoledMonochromePalette = SearchPalette(
    isDark = true,
    ground = Color(0xFF000000),
    ink = Color(0xFFF5F5F5),
    muted = Color(0xFF969696),
    faint = Color(0xFF474747),
    hairline = Color(0xFF222222),
    wash = Color(0xFF101010),
    pinLive = Color(0xFF1A1A1A),
    backdrop = Color(0xFF000000),
    glassFill = Color(0xEB0A0A0A)
)

private fun buildTintedPalette(
    isDark: Boolean,
    ground: Color,
    backdrop: Color,
    wash: Color,
    pinLive: Color,
    hairline: Color,
    ink: Color,
    muted: Color
): SearchPalette = SearchPalette(
    isDark = isDark,
    ground = ground,
    ink = ink,
    muted = muted,
    faint = lerp(muted, ground, 0.45f),
    hairline = hairline,
    wash = wash,
    pinLive = pinLive,
    backdrop = backdrop,
    glassFill = lerp(ground, wash, 0.35f).copy(alpha = 0.92f)
)

/** Calm Space-tinted palettes matching Search's "A colour per space" (1=Blue, 2=Green, 3=Sand, 4=Rose, 5=Lavender). */
private fun spaceTintedPalette(colourIndex: Int, isDark: Boolean): SearchPalette? = when (colourIndex) {
    1 -> if (isDark) buildTintedPalette(true, Color(0xFF121A26), Color(0xFF0A1019), Color(0xFF1B283A), Color(0xFF23344A), Color(0xFF2C405A), Color(0xFFECF3FA), Color(0xFF8AA2BD))
    else buildTintedPalette(false, Color(0xFFF2F6FC), Color(0xFFDFEAFA), Color(0xFFE5EFFB), Color(0xFFD6E4F7), Color(0xFFC5D8F0), Color(0xFF152233), Color(0xFF566E8A))

    2 -> if (isDark) buildTintedPalette(true, Color(0xFF111D18), Color(0xFF09120E), Color(0xFF1A2D24), Color(0xFF223B30), Color(0xFF2B4A3C), Color(0xFFEBF6F0), Color(0xFF84AA9A))
    else buildTintedPalette(false, Color(0xFFF1F8F4), Color(0xFFDCEEE4), Color(0xFFE3F2EA), Color(0xFFD3E9DD), Color(0xFFC1DFCF), Color(0xFF14271E), Color(0xFF517565))

    3 -> if (isDark) buildTintedPalette(true, Color(0xFF211A13), Color(0xFF15100B), Color(0xFF30261C), Color(0xFF3E3124), Color(0xFF4E3E2D), Color(0xFFFAF3EA), Color(0xFFC2A78B))
    else buildTintedPalette(false, Color(0xFFFCF6EE), Color(0xFFF2E4D2), Color(0xFFF5EBDD), Color(0xFFECDDC9), Color(0xFFE2CEB4), Color(0xFF2D2115), Color(0xFF856B50))

    4 -> if (isDark) buildTintedPalette(true, Color(0xFF221418), Color(0xFF160B0E), Color(0xFF321E24), Color(0xFF40262E), Color(0xFF52313B), Color(0xFFFAEDF1), Color(0xFFC492A0))
    else buildTintedPalette(false, Color(0xFFFCF2F5), Color(0xFFF3DFE5), Color(0xFFF6E6EB), Color(0xFFEED7DE), Color(0xFFE4C5CE), Color(0xFF2F171E), Color(0xFF875B68))

    5 -> if (isDark) buildTintedPalette(true, Color(0xFF191526), Color(0xFF100C1A), Color(0xFF26203A), Color(0xFF312A4A), Color(0xFF3F365E), Color(0xFFF3EFFB), Color(0xFFA699C4))
    else buildTintedPalette(false, Color(0xFFF5F2FC), Color(0xFFE5DDF7), Color(0xFFECE6FA), Color(0xFFDFD6F5), Color(0xFFD1C5EE), Color(0xFF211A33), Color(0xFF6B5E8C))

    else -> null
}

private fun solidWallPalette(argb: Long): SearchPalette {
    val base = Color(argb)
    val dark = base.luminance() < 0.42f
    return if (dark) {
        buildTintedPalette(
            isDark = true,
            ground = lerp(base, Color.Black, 0.24f),
            backdrop = lerp(base, Color.Black, 0.52f),
            wash = lerp(base, Color.White, 0.08f),
            pinLive = lerp(base, Color.White, 0.14f),
            hairline = lerp(base, Color.White, 0.20f),
            ink = lerp(Color.White, base, 0.08f),
            muted = lerp(Color.White, base, 0.42f)
        )
    } else {
        buildTintedPalette(
            isDark = false,
            ground = lerp(base, Color.White, 0.36f),
            backdrop = lerp(base, Color.Black, 0.06f),
            wash = lerp(base, Color.Black, 0.04f),
            pinLive = lerp(base, Color.Black, 0.10f),
            hairline = lerp(base, Color.Black, 0.14f),
            ink = lerp(Color.Black, base, 0.16f),
            muted = lerp(Color.Black, base, 0.48f)
        )
    }
}

fun resolveSearchPalette(
    baseDark: Boolean,
    homeWall: HomeWall,
    wallColorArgb: Long,
    monochromeAmoled: Boolean,
    activeSpaceColourIndex: Int = 0,
    spaceColourEnabled: Boolean = true
): SearchPalette {
    if (monochromeAmoled) return AmoledMonochromePalette

    if (spaceColourEnabled && activeSpaceColourIndex > 0) {
        spaceTintedPalette(activeSpaceColourIndex, baseDark)?.let { return it }
    }

    return when (homeWall) {
        HomeWall.PLAIN, HomeWall.CUSTOM ->
            if (baseDark) DarkSearchPalette else LightSearchPalette

        HomeWall.SOLID -> solidWallPalette(wallColorArgb)

        HomeWall.OPEN_ROAD -> if (baseDark) {
            buildTintedPalette(true, Color(0xFF151C26), Color(0xFF0D1219), Color(0xFF1F2937), Color(0xFF283547), Color(0xFF314156), Color(0xFFEDF2F7), Color(0xFF91A3B8))
        } else {
            buildTintedPalette(false, Color(0xFFF3F6FA), Color(0xFFE1E9F2), Color(0xFFE6EDF5), Color(0xFFD8E3EF), Color(0xFFCBD8E6), Color(0xFF17222F), Color(0xFF5A6D82))
        }

        HomeWall.DESERT_HIGHWAY -> if (baseDark) {
            buildTintedPalette(true, Color(0xFF221718), Color(0xFF160E10), Color(0xFF312120), Color(0xFF3E2A27), Color(0xFF4F3530), Color(0xFFFAEDE6), Color(0xFFC29B8E))
        } else {
            buildTintedPalette(false, Color(0xFFFAF2EB), Color(0xFFEFDFD0), Color(0xFFF2E4D7), Color(0xFFE7D3C0), Color(0xFFDEC5AE), Color(0xFF2E1C17), Color(0xFF855E51))
        }

        HomeWall.COASTAL_CLIFFS -> if (baseDark) {
            buildTintedPalette(true, Color(0xFF121C24), Color(0xFF0A1117), Color(0xFF1B2B37), Color(0xFF233746), Color(0xFF2C4456), Color(0xFFEAF3F7), Color(0xFF86A6B5))
        } else {
            buildTintedPalette(false, Color(0xFFEEF5F7), Color(0xFFDCE9EE), Color(0xFFE1EEF2), Color(0xFFD1E3EA), Color(0xFFC1D8E0), Color(0xFF16262E), Color(0xFF53717E))
        }

        HomeWall.MOUNTAIN_LAKE -> if (baseDark) {
            buildTintedPalette(true, Color(0xFF121923), Color(0xFF0B1017), Color(0xFF1C2736), Color(0xFF253347), Color(0xFF2F4057), Color(0xFFECF2F8), Color(0xFF8B9EB5))
        } else {
            buildTintedPalette(false, Color(0xFFEFF4F9), Color(0xFFDDE7F0), Color(0xFFE2EBF4), Color(0xFFD4E1EE), Color(0xFFC4D5E6), Color(0xFF16212E), Color(0xFF586E85))
        }

        HomeWall.NORTHERN_LIGHTS -> buildTintedPalette(
            true, Color(0xFF0B141C), Color(0xFF060C12), Color(0xFF132430), Color(0xFF1B3240), Color(0xFF234152), Color(0xFFE6F7F2), Color(0xFF7BAEA3)
        )

        HomeWall.SATURN_RISE -> buildTintedPalette(
            true, Color(0xFF14121F), Color(0xFF0C0A14), Color(0xFF221E32), Color(0xFF2D2742), Color(0xFF3A3254), Color(0xFFF5EFF8), Color(0xFFA99BB8)
        )

        HomeWall.MONSOON_FOREST -> if (baseDark) {
            buildTintedPalette(true, Color(0xFF101B17), Color(0xFF09110E), Color(0xFF192B24), Color(0xFF213930), Color(0xFF2B483D), Color(0xFFEAF5F0), Color(0xFF84A89A))
        } else {
            buildTintedPalette(false, Color(0xFFEEF5F2), Color(0xFFDCEAE4), Color(0xFFE1EFE9), Color(0xFFD1E4DC), Color(0xFFC1D9CF), Color(0xFF15261F), Color(0xFF527366))
        }
    }
}

/** Accent swatch colour used in the Settings wallpaper picker. */
fun wallPreviewColor(wall: HomeWall, isDark: Boolean, solidColorArgb: Long): Color = when (wall) {
    HomeWall.PLAIN -> if (isDark) Color(0xFF2C2C2C) else Color(0xFFE2E2E2)
    HomeWall.OPEN_ROAD -> Color(0xFF3E5570)
    HomeWall.DESERT_HIGHWAY -> Color(0xFFB86B4B)
    HomeWall.COASTAL_CLIFFS -> Color(0xFF3A657A)
    HomeWall.MOUNTAIN_LAKE -> Color(0xFF374C66)
    HomeWall.NORTHERN_LIGHTS -> Color(0xFF279A7B)
    HomeWall.SATURN_RISE -> Color(0xFF5B4A80)
    HomeWall.MONSOON_FOREST -> Color(0xFF2D6652)
    HomeWall.SOLID -> Color(solidColorArgb)
    HomeWall.CUSTOM -> if (isDark) Color(0xFF555555) else Color(0xFFA8A8A8)
}

val LocalSearchPalette = staticCompositionLocalOf { LightSearchPalette }
val LocalFaviconsAsLetters = staticCompositionLocalOf { false }

object Metrics {
    val pill = 48.dp
    val sidebarWidth = 264.dp
    val sidebarRailWidth = 58.dp
}

@Composable
fun SearchTheme(
    look: Look,
    homeWall: HomeWall = HomeWall.PLAIN,
    wallColorArgb: Long = 0xFF1E293BL,
    monochromeAmoled: Boolean = false,
    activeSpaceColourIndex: Int = 0,
    spaceColourEnabled: Boolean = true,
    faviconsAsLetters: Boolean = false,
    content: @Composable (Boolean) -> Unit
) {
    val baseDark = when (look) {
        Look.SYSTEM -> isSystemInDarkTheme()
        Look.LIGHT -> false
        Look.DARK -> true
    }
    val palette = remember(
        baseDark,
        homeWall,
        wallColorArgb,
        monochromeAmoled,
        activeSpaceColourIndex,
        spaceColourEnabled
    ) {
        resolveSearchPalette(
            baseDark = baseDark,
            homeWall = homeWall,
            wallColorArgb = wallColorArgb,
            monochromeAmoled = monochromeAmoled,
            activeSpaceColourIndex = activeSpaceColourIndex,
            spaceColourEnabled = spaceColourEnabled
        )
    }
    val effectiveDark = palette.isDark

    val colorScheme = if (effectiveDark) {
        darkColorScheme(
            background = palette.ground,
            surface = palette.ground,
            surfaceVariant = palette.wash,
            surfaceContainerLowest = palette.backdrop,
            surfaceContainerLow = palette.ground,
            surfaceContainer = palette.wash,
            surfaceContainerHigh = palette.wash,
            surfaceContainerHighest = palette.pinLive,
            primary = palette.ink,
            onPrimary = palette.ground,
            secondary = palette.muted,
            onSecondary = palette.ground,
            secondaryContainer = palette.pinLive,
            onSecondaryContainer = palette.ink,
            onBackground = palette.ink,
            onSurface = palette.ink,
            onSurfaceVariant = palette.muted,
            outline = palette.hairline,
            outlineVariant = palette.hairline
        )
    } else {
        lightColorScheme(
            background = palette.ground,
            surface = palette.ground,
            surfaceVariant = palette.wash,
            surfaceContainerLowest = palette.backdrop,
            surfaceContainerLow = palette.ground,
            surfaceContainer = palette.wash,
            surfaceContainerHigh = palette.wash,
            surfaceContainerHighest = palette.pinLive,
            primary = palette.ink,
            onPrimary = palette.ground,
            secondary = palette.muted,
            onSecondary = palette.ground,
            secondaryContainer = palette.pinLive,
            onSecondaryContainer = palette.ink,
            onBackground = palette.ink,
            onSurface = palette.ink,
            onSurfaceVariant = palette.muted,
            outline = palette.hairline,
            outlineVariant = palette.hairline
        )
    }

    CompositionLocalProvider(
        LocalSearchPalette provides palette,
        LocalFaviconsAsLetters provides faviconsAsLetters
    ) {
        MaterialTheme(colorScheme = colorScheme) {
            content(effectiveDark)
        }
    }
}

fun Modifier.searchGlass(palette: SearchPalette, shape: Shape): Modifier =
    this
        .clip(shape)
        .background(palette.glassFill, shape)
        .border(
            width = 0.85.dp,
            color = if (palette.isDark) Color.White.copy(alpha = 0.14f) else palette.hairline.copy(alpha = 0.9f),
            shape = shape
        )

/**
 * Small 4-second floating warning panel shown when Dusk ("Darken light pages") is enabled.
 * Rendered via Compose Popup so it floats cleanly above ModalBottomSheet (Settings / SiteSheet) too.
 */
@Composable
fun DuskWarningPopup(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    if (!visible) return
    val palette = LocalSearchPalette.current
    Popup(
        alignment = Alignment.TopCenter,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .shadow(16.dp, RoundedCornerShape(18.dp), ambientColor = palette.ink.copy(alpha = 0.18f))
                    .searchGlass(palette, RoundedCornerShape(18.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF59E0B))
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Dusk enabled",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ink
                    )
                    Text(
                        text = "Darkening light pages may alter or invert colors on some websites. Turn it off anytime in Settings or This site.",
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = palette.muted
                    )
                }
            }
        }
    }
}

/**
 * Crisp, optically centered tab favicon or monochrome typographic letter tile.
 * Automatically switches to uniform letter badges when "Favicons as letters" is enabled.
 */
@Composable
fun TabMark(
    icon: Bitmap?,
    letter: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalSearchPalette.current
    val lettersOnly = LocalFaviconsAsLetters.current
    val shape = RoundedCornerShape((size.value * 0.28f).coerceAtLeast(4f).dp)

    if (!lettersOnly && icon != null && !icon.isRecycled) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(palette.wash.copy(alpha = 0.65f)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = icon.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(size * 0.76f)
                    .clip(RoundedCornerShape((size.value * 0.16f).coerceAtLeast(2f).dp))
            )
        }
    } else {
        val fontSp = (size.value * 0.48f).coerceIn(9f, 20f).sp
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(palette.wash)
                .border(0.5.dp, palette.hairline, shape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = letter.uppercase(),
                style = TextStyle(
                    fontSize = fontSp,
                    lineHeight = fontSp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    textAlign = TextAlign.Center,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                maxLines = 1
            )
        }
    }
}
