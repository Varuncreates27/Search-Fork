package com.search.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.search.browser.BuildConfig
import com.search.browser.model.BrowserState
import com.search.browser.updater.AppUpdater
import com.search.browser.updater.ReleaseUpdate
import com.search.browser.updater.UpdateState

/**
 * In-app GitHub Release self-update dialog.
 * Displays release version, APK size, changelog notes, live download progress,
 * and one-tap installation directly inside Search.
 */
@Composable
fun UpdateDialog(browser: BrowserState) {
    val palette = LocalSearchPalette.current
    val state = browser.updateState

    val update: ReleaseUpdate? = when (state) {
        is UpdateState.Available -> state.update
        is UpdateState.Downloading -> state.update
        is UpdateState.ReadyToInstall -> state.update
        else -> null
    }
    if (!browser.updateDialogVisible || update == null) return

    val isDownloading = state is UpdateState.Downloading
    val isReady = state is UpdateState.ReadyToInstall

    Dialog(onDismissRequest = { if (!isDownloading) browser.dismissUpdateDialog() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(24.dp, RoundedCornerShape(26.dp))
                .clip(RoundedCornerShape(26.dp))
                .background(palette.ground)
                .border(0.75.dp, palette.hairline, RoundedCornerShape(26.dp))
                .padding(20.dp)
        ) {
            // Header with Search pill emblem + version badge
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.ink),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "S",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.ground
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Update available",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ink
                    )
                    val sizeText = AppUpdater.formatBytes(update.apkSizeBytes)
                    Text(
                        text = buildString {
                            append("v${BuildConfig.VERSION_NAME} → ${update.tagName}")
                            if (sizeText.isNotBlank()) append(" · $sizeText")
                        },
                        fontSize = 12.5.sp,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Changelog box
            val notes = update.changelog
                .replace(Regex("(?m)^#{1,6}\\s*"), "")
                .replace("**", "")
                .trim()
                .ifBlank { "New improvements, bug fixes, and performance updates from GitHub." }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp, max = 210.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.wash)
                    .border(0.5.dp, palette.hairline, RoundedCornerShape(14.dp))
                    .padding(12.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = notes,
                    fontSize = 13.sp,
                    lineHeight = 18.5.sp,
                    color = palette.ink
                )
            }

            // Download progress bar
            if (state is UpdateState.Downloading) {
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = palette.ink,
                    trackColor = palette.wash
                )
                Spacer(Modifier.height(6.dp))
                val pct = (state.progress * 100).toInt().coerceIn(0, 100)
                val dl = AppUpdater.formatBytes(state.downloadedBytes)
                val tot = AppUpdater.formatBytes(state.totalBytes)
                Text(
                    text = if (tot.isNotBlank()) "Downloading… $pct% ($dl / $tot)" else "Downloading… $pct%",
                    fontSize = 12.sp,
                    color = palette.muted
                )
            } else if (isReady) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "APK ready. Tap Install update to apply seamlessly.",
                    fontSize = 12.sp,
                    color = palette.muted
                )
            }

            Spacer(Modifier.height(16.dp))

            // Primary action button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isDownloading) palette.wash else palette.ink)
                    .clickable(enabled = !isDownloading) {
                        when (state) {
                            is UpdateState.ReadyToInstall -> browser.installReadyUpdate()
                            else -> browser.downloadAndInstallUpdate(update)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when {
                        isDownloading -> "Downloading update…"
                        isReady -> "Install update"
                        else -> "Update now"
                    },
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDownloading) palette.muted else palette.ground
                )
            }

            if (!isDownloading) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Skip ${update.tagName}",
                        fontSize = 13.sp,
                        color = palette.muted,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { browser.skipUpdate(update.tagName) }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                    Text(
                        text = "Later",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.ink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { browser.dismissUpdateDialog() }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}
