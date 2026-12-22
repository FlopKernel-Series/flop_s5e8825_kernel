package me.weishu.kernelsu.ui.screen.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.model.UiSkin
import me.weishu.kernelsu.ui.LocalUiSkin
import me.weishu.kernelsu.ui.component.coui.ManagerPageScaffold
import me.weishu.kernelsu.ui.component.coui.rememberManagerOverscrollEffect
import me.weishu.kernelsu.ui.component.coui.TopBarBackButton as CouiTopBarBackButton
import me.weishu.kernelsu.ui.component.material.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.material.TopBarBackButton
import me.weishu.kernelsu.ui.component.material.expressiveTopAppBarColors
import me.weishu.kernelsu.ui.component.settings.SettingsCategory
import me.weishu.kernelsu.ui.component.settings.SettingsContentMaxWidth
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.viewmodel.SettingsViewModel

/**
 * A pushed screen for one settings category, opened from the hub's category grid. Shares the
 * secondary-screen scaffold used by Font/About and the same [SettingsViewModel] actions builder.
 */
@Composable
fun CategorySettingsScreen(categoryKey: String) {
    val navigator = LocalNavigator.current
    val category = SettingsCategory.fromKey(categoryKey)
    val viewModel = viewModel<SettingsViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val actions = rememberSettingsActions(navigator, viewModel)
    LaunchedEffect(Unit) { viewModel.ensureLoaded() }
    var initialResumeHandled by rememberSaveable { mutableStateOf(false) }
    val activity = LocalActivity.current
    LifecycleResumeEffect(Unit, activity ?: LocalLifecycleOwner.current) {
        if (initialResumeHandled) viewModel.refresh()
        initialResumeHandled = true
        onPauseOrDispose { }
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val title = stringResource(category?.titleRes ?: R.string.settings)
    val appearance = category == SettingsCategory.APPEARANCE

    if (LocalUiSkin.current == UiSkin.COUI) {
        val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 8.dp
        ManagerPageScaffold(
            title = title,
            navigationIcon = { CouiTopBarBackButton(onClick = { navigator.pop() }) },
            lazyContent = if (appearance) { modifier, padding ->
                val listPadding = remember(padding, bottomPadding) {
                    object : PaddingValues by padding {
                        override fun calculateBottomPadding() = padding.calculateBottomPadding() + bottomPadding
                    }
                }
                LazyColumn(
                    modifier = modifier,
                    contentPadding = listPadding,
                    overscrollEffect = rememberManagerOverscrollEffect(),
                ) {
                    appearanceCategoryContent(uiState, actions)
                }
            } else null,
        ) { contentModifier ->
            Column(modifier = contentModifier) {
                CategoryContent(category, uiState, actions)
                Spacer(Modifier.height(bottomPadding))
            }
        }
        return
    }

    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title) },
                navigationIcon = { TopBarBackButton(onClick = { navigator.pop() }) },
                colors = expressiveTopAppBarColors(),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        val page = Modifier.fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .padding(innerPadding)
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = SettingsContentMaxWidth)
        if (appearance) {
            LazyColumn(page, contentPadding = PaddingValues(vertical = 8.dp)) {
                appearanceCategoryContent(uiState, actions)
            }
            return@ExpressiveScaffold
        }
        Column(page.verticalScroll(rememberScrollState())) {
            Spacer(modifier = Modifier.height(8.dp))
            CategoryContent(category, uiState, actions)
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CategoryContent(
    category: SettingsCategory?,
    uiState: SettingsUiState,
    actions: SettingsScreenActions,
) {
    when (category) {
        SettingsCategory.GENERAL -> GeneralCategoryContent(uiState, actions)
        SettingsCategory.BEHAVIOR -> BehaviorCategoryContent(uiState, actions)
        SettingsCategory.FUNCTION -> FunctionCategoryContent(uiState, actions)
        SettingsCategory.SECURITY -> SecurityCategoryContent(uiState, actions)
        SettingsCategory.AUTHENTICATION -> AuthenticationSettingsContent()
        SettingsCategory.MULTIMEDIA -> MultimediaCategoryContent()
        SettingsCategory.BACKUP -> BackupSettingsContent()
        SettingsCategory.APPEARANCE, null -> Unit
    }
}
