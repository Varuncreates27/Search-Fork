package com.search.browser.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.search.browser.model.BrowserState
import com.search.browser.model.Tab

@Composable
fun FindBar(
    browser: BrowserState,
    tab: Tab,
    modifier: Modifier = Modifier
) {
    val palette = LocalSearchPalette.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .height(50.dp)
            .shadow(14.dp, RoundedCornerShape(25.dp))
            .searchGlass(palette, RoundedCornerShape(25.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (browser.findQuery.isEmpty()) {
                Text("Find on page", fontSize = 15.sp, color = palette.muted)
            }
            BasicTextField(
                value = browser.findQuery,
                onValueChange = { browser.updateFindQuery(it) },
                singleLine = true,
                textStyle = TextStyle(color = palette.ink, fontSize = 15.sp),
                cursorBrush = SolidColor(palette.ink),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
            )
        }

        if (browser.findQuery.isNotEmpty()) {
            val label = if (tab.findTotalMatches > 0) "${tab.findActiveIndex + 1}/${tab.findTotalMatches}" else "0/0"
            Text(label, fontSize = 13.sp, color = palette.muted)
            Spacer(Modifier.width(6.dp))
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable(enabled = tab.findTotalMatches > 0) { browser.findNext(false) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.KeyboardArrowUp,
                contentDescription = "Previous",
                tint = if (tab.findTotalMatches > 0) palette.ink else palette.faint
            )
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable(enabled = tab.findTotalMatches > 0) { browser.findNext(true) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Next",
                tint = if (tab.findTotalMatches > 0) palette.ink else palette.faint
            )
        }
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable { browser.closeFind() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.ink, modifier = Modifier.size(18.dp))
        }
    }
}
