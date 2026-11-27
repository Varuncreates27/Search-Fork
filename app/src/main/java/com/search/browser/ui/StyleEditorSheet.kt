package com.search.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.Address
import com.search.browser.model.BrowserState
import com.search.browser.model.Tab

/**
 * Port of Search macOS SiteStyles.swift ("Your own style for a site", Arc Boosts-style):
 * Write CSS kept per domain and applied live on every page of that site.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleEditorSheet(
    browser: BrowserState,
    tab: Tab,
    onDismiss: () -> Unit
) {
    val palette = LocalSearchPalette.current
    val host = tab.address?.let { Address.host(it) } ?: "This site"
    var css by remember(tab.address) { mutableStateOf(browser.siteStyles.cssFor(tab.address)) }

    val presets = listOf(
        "Hide sticky bars" to "header, [style*='position: sticky'], [style*='position: fixed'] { position: static !important; }",
        "Serif reading" to "body, p, article { font-family: Georgia, serif !important; line-height: 1.7 !important; }",
        "Larger text" to "body { font-size: 118% !important; }",
        "Calm sepia" to "html, body { background: #f6f1e6 !important; color: #2a241d !important; }"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.ground,
        contentColor = palette.ink
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Site Style (CSS)", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = palette.ink)
                    Text(host, fontSize = 12.5.sp, color = palette.muted)
                }
                if (css.isNotBlank()) {
                    TextButton(onClick = {
                        css = ""
                        browser.saveSiteStyle(tab, "")
                    }) { Text("Clear", color = palette.muted) }
                }
                TextButton(onClick = {
                    browser.saveSiteStyle(tab, css)
                    onDismiss()
                }) { Text("Apply", fontWeight = FontWeight.SemiBold, color = palette.ink) }
            }

            // Quick CSS snippets
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (label, snippet) ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.wash)
                            .clickable {
                                css = if (css.isBlank()) snippet else "$css\n$snippet"
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(label, fontSize = 12.5.sp, color = palette.ink)
                    }
                }
            }

            // Monospace CSS editor
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.wash)
                    .padding(14.dp)
            ) {
                if (css.isEmpty()) {
                    Text(
                        text = "/* CSS applied on every page of $host */\nbody { ... }",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        color = palette.muted
                    )
                }
                BasicTextField(
                    value = css,
                    onValueChange = { css = it },
                    textStyle = TextStyle(
                        color = palette.ink,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 19.sp
                    ),
                    cursorBrush = SolidColor(palette.ink),
                    modifier = Modifier.fillMaxWidth().height(150.dp)
                )
            }

            Spacer(Modifier.height(2.dp))
            Text(
                "CSS only — Search never runs custom scripts on pages. Stored locally in styles.json.",
                fontSize = 12.sp,
                color = palette.muted
            )
        }
    }
}
