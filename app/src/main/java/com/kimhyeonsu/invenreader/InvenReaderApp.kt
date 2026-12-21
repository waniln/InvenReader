package com.kimhyeonsu.invenreader

import android.app.Activity
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.window.layout.FoldingFeature
import com.kimhyeonsu.invenreader.browse.BrowseScreen
import com.kimhyeonsu.invenreader.layout.LayoutMode
import com.kimhyeonsu.invenreader.layout.decideLayoutMode
import com.kimhyeonsu.invenreader.layout.rememberFoldingFeature
import com.kimhyeonsu.invenreader.reader.ReaderScreen
import com.kimhyeonsu.invenreader.reader.ReaderUiState
import com.kimhyeonsu.invenreader.reader.ReaderViewModel
import com.kimhyeonsu.invenreader.settings.SettingsScreen
import com.kimhyeonsu.invenreader.settings.SettingsViewModel

private enum class AppTab { BROWSE, READ, SETTINGS }
private enum class RightPane { READ, SETTINGS }

/**
 * 설계서 10.5·"회전 대응" 배치. 화면 폭(WindowSizeClass)과 접힘 상태(FoldingFeature)를
 * 보고 컴팩트(폰, 하단 탭) / 좌우 2단(폴드 펼침·책 자세) / 상하 2단(플렉스 모드) 중 고른다.
 *
 * 둘러보기(WebView)·읽기·설정 화면은 movableContentOf로 감싸서, 배치가 바뀌어도
 * (회전·접힘 변화) 같은 Composable 인스턴스가 트리에서 자리만 옮기고 다시 만들어지지
 * 않는다 — 그래야 WebView 탐색 기록·스크롤 위치가 배치 전환에도 그대로 남는다.
 */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun InvenReaderApp(readerViewModel: ReaderViewModel, activity: Activity) {
    val settingsViewModel: SettingsViewModel = viewModel()

    var selectedTab by remember { mutableStateOf(AppTab.BROWSE) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBackInBrowser by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedTab == AppTab.BROWSE && canGoBackInBrowser) {
        webView?.goBack()
    }

    // 공유로 받은 글도(설계서 7.3) 읽기 탭으로 자동 전환해서 보여준다.
    val uiState by readerViewModel.uiState.collectAsState()
    LaunchedEffect(uiState.status) {
        if (uiState.status == ReaderUiState.Status.Loading) {
            selectedTab = AppTab.READ
        }
    }

    val startUrl by settingsViewModel.startUrl.collectAsState()
    val favorites by settingsViewModel.favorites.collectAsState()

    val browseContent = remember {
        movableContentOf {
            BrowseScreen(
                startUrl = startUrl,
                favorites = favorites,
                onAddFavorite = { url, title -> settingsViewModel.addFavorite(url, title) },
                onWebViewCreated = { webView = it },
                onCanGoBackChanged = { canGoBackInBrowser = it },
                onReadArticle = { invenUrl ->
                    readerViewModel.openArticle(invenUrl)
                    selectedTab = AppTab.READ
                },
            )
        }
    }
    val readContent = remember {
        movableContentOf { ReaderScreen(viewModel = readerViewModel) }
    }
    val settingsContent = remember {
        movableContentOf { SettingsScreen(viewModel = settingsViewModel) }
    }

    val windowSizeClass = calculateWindowSizeClass(activity)
    val foldingFeature = rememberFoldingFeature(activity)
    val layoutMode = decideLayoutMode(
        isExpandedWidth = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded,
        foldIsHalfOpened = foldingFeature?.state == FoldingFeature.State.HALF_OPENED,
        foldIsHorizontal = foldingFeature?.orientation == FoldingFeature.Orientation.HORIZONTAL,
    )

    when (layoutMode) {
        LayoutMode.COMPACT -> CompactLayout(
            selectedTab = selectedTab,
            onTabSelected = { selectedTab = it },
            browseContent = browseContent,
            readContent = readContent,
            settingsContent = settingsContent,
        )
        LayoutMode.TWO_PANE_ROW -> TwoPaneLayout(
            stacked = false,
            browseContent = browseContent,
            readContent = readContent,
            settingsContent = settingsContent,
        )
        LayoutMode.TWO_PANE_COLUMN -> TwoPaneLayout(
            stacked = true,
            browseContent = browseContent,
            readContent = readContent,
            settingsContent = settingsContent,
        )
    }
}

/** 일반 폰·접은 폴드·펼친 플립 — 하단 탭으로 둘러보기/읽기/설정을 전환한다. */
@Composable
private fun CompactLayout(
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    browseContent: @Composable () -> Unit,
    readContent: @Composable () -> Unit,
    settingsContent: @Composable () -> Unit,
) {
    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == AppTab.BROWSE,
                    onClick = { onTabSelected(AppTab.BROWSE) },
                    icon = {},
                    label = { Text("둘러보기") },
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.READ,
                    onClick = { onTabSelected(AppTab.READ) },
                    icon = {},
                    label = { Text("읽기") },
                )
                NavigationBarItem(
                    selected = selectedTab == AppTab.SETTINGS,
                    onClick = { onTabSelected(AppTab.SETTINGS) },
                    icon = {},
                    label = { Text("설정") },
                )
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            browseContent()

            if (selectedTab == AppTab.READ) {
                Surface(modifier = Modifier.fillMaxSize()) { readContent() }
            }
            if (selectedTab == AppTab.SETTINGS) {
                Surface(modifier = Modifier.fillMaxSize()) { settingsContent() }
            }
        }
    }
}

/**
 * 폴드 펼침·책 자세(좌우) / 플렉스 모드(상하) — 둘러보기는 한쪽에 항상 떠 있고,
 * 반대쪽에서 읽기·설정을 작은 탭으로 고른다. "재생 버튼 크게" 같은 세부 크기 조정은
 * 실제 폴드·플립 실기기로 다듬을 몫이라 여기서는 분할 방향만 경첩에 맞춘다.
 */
@Composable
private fun TwoPaneLayout(
    stacked: Boolean,
    browseContent: @Composable () -> Unit,
    readContent: @Composable () -> Unit,
    settingsContent: @Composable () -> Unit,
) {
    var rightPane by remember { mutableStateOf(RightPane.READ) }

    val browsePane: @Composable () -> Unit = { Box(Modifier.fillMaxSize()) { browseContent() } }
    val otherPane: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            TabRow(selectedTabIndex = if (rightPane == RightPane.READ) 0 else 1) {
                Tab(
                    selected = rightPane == RightPane.READ,
                    onClick = { rightPane = RightPane.READ },
                    text = { Text("읽기") },
                )
                Tab(
                    selected = rightPane == RightPane.SETTINGS,
                    onClick = { rightPane = RightPane.SETTINGS },
                    text = { Text("설정") },
                )
            }
            Box(Modifier.weight(1f)) {
                if (rightPane == RightPane.READ) readContent() else settingsContent()
            }
        }
    }

    if (stacked) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { browsePane() }
            Box(Modifier.weight(1f)) { otherPane() }
        }
    } else {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { browsePane() }
            Box(Modifier.weight(1f)) { otherPane() }
        }
    }
}
