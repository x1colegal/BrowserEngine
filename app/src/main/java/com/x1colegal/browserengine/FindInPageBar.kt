package com.x1colegal.browserengine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.mozilla.geckoview.GeckoSession

@Composable
internal fun FindInPageBar(session: GeckoSession, close: () -> Unit) {
    val finder = remember(session) { session.finder }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var query by remember { mutableStateOf("") }
    var match by remember { mutableStateOf<GeckoSession.FinderResult?>(null) }
    var generation by remember { mutableIntStateOf(0) }

    fun find(text: String?, direction: Int) {
        val request = ++generation
        finder.find(text, direction).accept({ result ->
            if (request == generation) match = result
        }, {})
    }

    fun step(direction: Int) {
        keyboard?.hide()
        if (match?.found == true) find(null, direction)
    }

    DisposableEffect(finder) {
        finder.setDisplayFlags(GeckoSession.FINDER_DISPLAY_HIGHLIGHT_ALL)
        onDispose {
            generation++
            if (session.isOpen) finder.clear()
        }
    }
    LaunchedEffect(focusRequester) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    LaunchedEffect(query) {
        if (query.isEmpty()) {
            finder.clear()
        } else {
            delay(90)
            find(query, GeckoSession.FINDER_FIND_FORWARD)
        }
    }

    Surface(shadowElevation = 2.dp) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            TextField(
                value = query,
                onValueChange = {
                    generation++
                    match = null
                    query = it
                },
                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                placeholder = { Text("Find in page", maxLines = 1) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { step(GeckoSession.FINDER_FIND_FORWARD) })
            )
            match?.let { result ->
                val current = result.current.coerceAtLeast(0)
                val total = result.total.coerceAtLeast(0)
                if (result.total >= 0 || !result.found) {
                    Text(
                        "$current/$total",
                        modifier = Modifier.padding(horizontal = 4.dp).semantics {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = if (total == 0) "No matches" else "Match $current of $total"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            IconButton(enabled = match?.found == true, onClick = { step(GeckoSession.FINDER_FIND_BACKWARDS) }) {
                Icon(Icons.Default.KeyboardArrowUp, "Previous match")
            }
            IconButton(enabled = match?.found == true, onClick = { step(GeckoSession.FINDER_FIND_FORWARD) }) {
                Icon(Icons.Default.KeyboardArrowDown, "Next match")
            }
            IconButton(onClick = {
                keyboard?.hide()
                close()
            }) {
                Icon(Icons.Default.Close, "Close find in page")
            }
        }
    }
}
