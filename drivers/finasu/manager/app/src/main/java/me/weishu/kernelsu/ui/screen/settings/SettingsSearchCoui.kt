package me.weishu.kernelsu.ui.screen.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.itos.coui.search.SearchBar
import com.itos.coui.search.rememberCouiSearchBarState
import com.itos.coui.theme.CouiTheme
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.coui.ManagerNextIcon
import me.weishu.kernelsu.ui.component.coui.SearchWallpaperCanvas
import me.weishu.kernelsu.ui.component.coui.WallpaperSearchField
import me.weishu.kernelsu.ui.component.coui.SegmentedColumn
import me.weishu.kernelsu.ui.component.coui.SegmentedListItem
import me.weishu.kernelsu.ui.component.settings.SettingsCategory
import me.weishu.kernelsu.ui.screen.settings.search.SettingsSearchGroup
import me.weishu.kernelsu.ui.screen.settings.search.SettingsSearchResult
import me.weishu.kernelsu.ui.screen.settings.search.SettingsSearchTarget
import me.weishu.kernelsu.ui.screen.settings.search.rememberSettingsSearchEntries
import me.weishu.kernelsu.ui.screen.settings.search.settingsSearchGroups
import me.weishu.kernelsu.wallpaper.LocalFolkWallpaperTokens

private val MatchEmphasis = SpanStyle(fontWeight = FontWeight.SemiBold)

@Composable
fun SettingsSearchDialog(
    uiState: SettingsUiState,
    onDismiss: () -> Unit,
    onTarget: (SettingsSearchTarget) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val entries = rememberSettingsSearchEntries()
    val groups = settingsSearchGroups(query, uiState, entries)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val background = CouiTheme.colorScheme.background
        val wallpaper = LocalFolkWallpaperTokens.current
        val backdrop = rememberCouiBackdrop()
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(background)
                .imePadding(),
            topBar = {
                val searchModifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                            )
                        )
                        .padding(top = 8.dp, bottom = 4.dp)
                if (wallpaper != null) {
                    WallpaperSearchField(
                        modifier = searchModifier,
                        backdrop = backdrop,
                        material = wallpaper.raised,
                        expanded = true,
                        progress = 1f,
                        shadowProgress = 0f,
                        query = query,
                        onQueryChange = { query = it },
                        onExpandedChange = { if (!it) onDismiss() },
                        placeholder = stringResource(R.string.settings_search_hint),
                        cancelText = stringResource(android.R.string.cancel),
                        clearDescription = stringResource(R.string.close),
                    )
                } else SearchBar(
                    modifier = searchModifier,
                    state = rememberCouiSearchBarState(expanded = true),
                    query = query,
                    onQueryChange = { query = it },
                    onExpandedChange = { if (!it) onDismiss() },
                    placeholder = stringResource(R.string.settings_search_hint),
                    cancelText = stringResource(android.R.string.cancel),
                    clearDescription = stringResource(R.string.close),
                    backdrop = backdrop,
                )
            },
            containerColor = background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { padding ->
            Box(Modifier.fillMaxSize().couiBackdrop(backdrop).consumeWindowInsets(padding)) {
                if (wallpaper != null) SearchWallpaperCanvas(Modifier.matchParentSize())
                val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val contentPadding = PaddingValues(
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = bottomPadding + 8.dp,
                )
                if (query.isEmpty()) {
                    SearchShortcuts({ key -> onTarget(SettingsSearchTarget.Category(key)) }, contentPadding)
                } else {
                    SearchResults(
                        groups = groups,
                        onSelect = { entry -> onTarget(entry.target) },
                        contentPadding = contentPadding,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchShortcuts(
    onOpenCategory: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        item(key = "shortcuts") {
            SegmentedColumn(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
            ) {
                SettingsCategory.entries.forEach { category ->
                    item(key = category.key) {
                        val label = stringResource(category.titleRes)
                        SegmentedListItem(
                            onClick = { onOpenCategory(category.key) },
                            headlineContent = { Text(label) },
                            leadingContent = { Icon(category.icon, label) },
                            trailingContent = { ManagerNextIcon() },
                        )
                    }
                }
            }
        }
        item(key = "spacer") { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun SearchResults(
    groups: List<SettingsSearchGroup>,
    onSelect: (me.weishu.kernelsu.ui.screen.settings.search.SettingsSearchEntry) -> Unit,
    contentPadding: PaddingValues,
) {
    if (groups.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                Icons.Filled.SearchOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.settings_search_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
    ) {
        groups.forEach { group ->
            item(key = group.key) {
                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                    title = group.title,
                    content = group.results.map { result ->
                        {
                            SearchResultRow(result) { onSelect(result.entry.entry) }
                        }
                    },
                )
            }
        }
        item(key = "spacer") { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun SearchResultRow(result: SettingsSearchResult, onClick: () -> Unit) {
    val entry = result.entry
    SegmentedListItem(
        onClick = onClick,
        headlineContent = { Text(matchedText(entry.title, result.titleMatches)) },
        supportingContent = if (entry.summary.isNotEmpty()) {
            { Text(matchedText(entry.summary, result.summaryMatches)) }
        } else {
            null
        },
        leadingContent = { Icon(entry.entry.icon, entry.title) },
        trailingContent = { ManagerNextIcon() },
    )
}

private fun matchedText(text: String, ranges: List<IntRange>): AnnotatedString {
    if (ranges.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        ranges.forEach { range ->
            val start = range.first.coerceIn(0, text.length)
            val end = (range.last + 1).coerceIn(start, text.length)
            if (start < end) addStyle(MatchEmphasis, start, end)
        }
    }
}
