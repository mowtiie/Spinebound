package com.mowtiie.spinebound.ui.settings

import android.content.res.Configuration
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.ui.components.AppBarTitle
import com.mowtiie.spinebound.ui.components.TooltipIconButton
import com.mowtiie.spinebound.ui.components.capWidth
import com.mowtiie.spinebound.ui.components.screenMargin
import com.mowtiie.spinebound.ui.theme.SpineboundTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Spinebound's own license, then those of what it includes.
private val LICENSE_ASSETS = listOf("LICENSE.txt", "THIRD_PARTY_NOTICES.txt")

// About 90 characters a line.
private val TEXT_MAX_WIDTH = 640.dp

// Only shows bundled files, so there is no ViewModel.
@Composable
fun LicenseRoute(onBackClick: () -> Unit, modifier: Modifier = Modifier) {
    val assets = LocalContext.current.assets
    val paragraphs by produceState(emptyList<String>()) {
        value = withContext(Dispatchers.IO) {
            LICENSE_ASSETS.flatMap { name ->
                assets.open(name).bufferedReader().use { it.readText() }.toParagraphs()
            }
        }
    }
    LicenseScreen(paragraphs, onBackClick, modifier)
}

// The file is wrapped and indented for a terminal; its lines are rejoined to wrap to the screen.
internal fun String.toParagraphs(): List<String> = replace("\r\n", "\n")
    .split(Regex("\n\\s*\n"))
    .map { paragraph -> paragraph.lines().joinToString(" ") { it.trim() }.trim() }
    .filter { it.isNotEmpty() }

@Composable
fun LicenseScreen(paragraphs: List<String>, onBackClick: () -> Unit, modifier: Modifier = Modifier) {
    val margin = screenMargin()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { AppBarTitle(stringResource(R.string.settings_license)) },
                navigationIcon = {
                    TooltipIconButton(
                        R.drawable.ic_arrow_back,
                        stringResource(R.string.navigate_back),
                        onClick = onBackClick
                    )
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = margin, vertical = 16.dp)
        ) {
            items(paragraphs) { paragraph ->
                Text(
                    text = paragraph,
                    modifier = Modifier.capWidth(TEXT_MAX_WIDTH).padding(bottom = 12.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Wide", widthDp = 1000)
@Composable
private fun LicenseScreenPreview() {
    SpineboundTheme(dynamicColor = false) {
        LicenseScreen(listOf("GNU GENERAL PUBLIC LICENSE", "Version 3, 29 June 2007"), onBackClick = {})
    }
}
