package com.search.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.Address
import com.search.browser.model.BrowserState
import com.search.browser.model.Choice
import com.search.browser.model.Tab
import kotlin.math.roundToInt

/**
 * Port of Search-iOS SiteSheet (Site.swift):
 * "This site": Desktop version, Text size (A / 100% / A), Block ads toggle,
 * Hidden on this site (tap line to highlight/peek on page, Show, Hide Elements, Show All),
 * Camera & Microphone permissions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteSheet(
    browser: BrowserState,
    tab: Tab,
    onDismiss: () -> Unit
) {
    val palette = LocalSearchPalette.current
    @Suppress("UNUSED_VARIABLE")
    val siteVer = browser.sites.version
    @Suppress("UNUSED_VARIABLE")
    val shieldVer = browser.shield.version

    val url = tab.address
    val host = url?.let { Address.host(it) } ?: "This site"
    val sitePrefs = browser.sites.prefs(url)
    val blockingHere = browser.shield.isActiveFor(Address.rawHost(url))

    DisposableEffect(Unit) {
        onDispose {
            if (browser.peekedVeil != null) browser.unpeekVeil(tab)
        }
    }

    LiquidGlassSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = host,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss) { Text("Done", color = palette.ink) }
            }

            // General per-site section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.ink.copy(alpha = if (palette.isDark) 0.08f else 0.055f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Desktop version", fontSize = 15.sp, color = palette.ink, modifier = Modifier.weight(1f))
                    Switch(
                        checked = sitePrefs.desktop == true,
                        onCheckedChange = { browser.toggleDesktop(tab) }
                    )
                }
                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Text size", fontSize = 15.sp, color = palette.ink, modifier = Modifier.weight(1f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Text(
                            "A",
                            fontSize = 13.sp,
                            color = palette.ink,
                            modifier = Modifier.clickable { browser.stepZoom(tab, -1) }.padding(6.dp)
                        )
                        Text(
                            "${(tab.textZoom * 100).roundToInt()} %",
                            fontSize = 14.sp,
                            color = palette.muted,
                            modifier = Modifier.clickable { browser.stepZoom(tab, 0) }.padding(6.dp)
                        )
                        Text(
                            "A",
                            fontSize = 19.sp,
                            color = palette.ink,
                            modifier = Modifier.clickable { browser.stepZoom(tab, +1) }.padding(6.dp)
                        )
                    }
                }
                if (browser.shield.enabled) {
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Block ads & trackers", fontSize = 15.sp, color = palette.ink)
                            Text(
                                if (blockingHere) "${browser.shield.blockedCount} blocked · ${browser.shield.ruleCount} rules" else "Paused on this site",
                                fontSize = 12.sp,
                                color = palette.muted
                            )
                        }
                        Switch(
                            checked = blockingHere,
                            onCheckedChange = { browser.toggleShieldForSite(tab) }
                        )
                    }
                }
                if (!tab.isPrivate) {
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                    val duskHere = sitePrefs.duskOverride ?: browser.prefs.dusk
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Darken light page (Dusk)", fontSize = 15.sp, color = palette.ink, modifier = Modifier.weight(1f))
                        Switch(
                            checked = duskHere,
                            onCheckedChange = { browser.toggleDuskForSite(tab) }
                        )
                    }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Keep site awake", fontSize = 15.sp, color = palette.ink, modifier = Modifier.weight(1f))
                        Switch(
                            checked = sitePrefs.keepAwake == true,
                            onCheckedChange = { browser.toggleKeepAwake(tab) }
                        )
                    }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Always translate this site", fontSize = 15.sp, color = palette.ink, modifier = Modifier.weight(1f))
                        Switch(
                            checked = sitePrefs.alwaysTranslate == true,
                            onCheckedChange = { browser.toggleAlwaysTranslate(tab) }
                        )
                    }
                    HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                browser.styleEditorOpen = true
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Your own style (CSS)", fontSize = 15.sp, color = palette.ink, modifier = Modifier.weight(1f))
                        val hasCss = browser.siteStyles.cssFor(url).isNotBlank()
                        Text(if (hasCss) "Active" else "Edit", fontSize = 13.5.sp, color = palette.muted)
                    }
                }
            }

            // Hidden elements (Veils) section
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (sitePrefs.veils.isNotEmpty()) {
                    Text(
                        "HIDDEN ON THIS SITE",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.muted,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.ink.copy(alpha = if (palette.isDark) 0.08f else 0.055f))
                ) {
                    sitePrefs.veils.forEachIndexed { idx, veil ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { browser.peekVeil(veil, tab) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = veil.label,
                                    fontSize = 15.sp,
                                    color = palette.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!veil.note.isNullOrBlank()) {
                                    Text(veil.note, fontSize = 12.sp, color = palette.muted)
                                }
                            }
                            if (browser.peekedVeil == veil.selector) {
                                Icon(
                                    SearchIcons.Eye,
                                    contentDescription = "Showing",
                                    tint = palette.muted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            TextButton(onClick = { browser.restoreVeil(veil, tab) }) {
                                Text("Show", color = palette.ink)
                            }
                        }
                        HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { browser.startZap(tab) }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text("Hide Elements", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = palette.ink)
                    }
                    if (sitePrefs.veils.size > 1) {
                        HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { browser.restoreAllVeils(tab) }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Text("Show All", fontSize = 15.sp, color = palette.ink)
                        }
                    }
                }
                if (sitePrefs.veils.isNotEmpty()) {
                    Text(
                        "Touch a line to see it highlighted on the page.",
                        fontSize = 12.sp,
                        color = palette.muted,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }

            // Permissions section (Camera & Microphone)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.ink.copy(alpha = if (palette.isDark) 0.08f else 0.055f))
            ) {
                ChoiceRow(
                    title = "Camera",
                    current = sitePrefs.camera ?: Choice.ASK,
                    onPick = { c ->
                        browser.sites.change(url) { it.copy(camera = if (c == Choice.ASK) null else c) }
                    }
                )
                HorizontalDivider(color = palette.hairline, modifier = Modifier.padding(start = 16.dp))
                ChoiceRow(
                    title = "Microphone",
                    current = sitePrefs.microphone ?: Choice.ASK,
                    onPick = { c ->
                        browser.sites.change(url) { it.copy(microphone = if (c == Choice.ASK) null else c) }
                    }
                )
            }
        }
    }

    DuskWarningPopup(
        visible = browser.duskWarningVisible,
        onDismiss = { browser.dismissDuskWarning() }
    )
}

@Composable
private fun ChoiceRow(
    title: String,
    current: Choice,
    onPick: (Choice) -> Unit
) {
    val palette = LocalSearchPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 15.sp, color = palette.ink, modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Choice.entries.forEach { choice ->
                val active = choice == current
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) palette.ground else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { onPick(choice) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = choice.title,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) palette.ink else palette.muted
                    )
                }
            }
        }
    }
}
