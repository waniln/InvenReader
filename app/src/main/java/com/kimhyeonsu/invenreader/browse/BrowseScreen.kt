package com.kimhyeonsu.invenreader.browse

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.kimhyeonsu.invenreader.reader.InvenUrl
import com.kimhyeonsu.invenreader.reader.UrlValidator
import com.kimhyeonsu.invenreader.settings.FavoriteBoard

/**
 * 설계서 10.3항 "앱 안 둘러보기". 열린 페이지에서 제목·본문을 JS로 긁어내는 대신,
 * URL만 감지해서 기존 1~2단계에서 검증된 ArticleFetcher/InvenParser 경로(ReaderViewModel)로
 * 그대로 넘긴다 — 로그인 없이 보는 공개 게시판이라 굳이 페이지 내용을 따로 긁을 필요가 없다.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowseScreen(
    startUrl: String,
    favorites: List<FavoriteBoard>,
    onAddFavorite: (url: String, title: String) -> Unit,
    onWebViewCreated: (WebView) -> Unit,
    onCanGoBackChanged: (Boolean) -> Unit,
    onReadArticle: (InvenUrl) -> Unit,
) {
    var currentArticle by remember { mutableStateOf<InvenUrl?>(null) }
    var currentUrl by remember { mutableStateOf<String?>(null) }
    var currentTitle by remember { mutableStateOf<String?>(null) }
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (favorites.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                items(favorites) { favorite ->
                    AssistChip(
                        onClick = { webViewInstance?.loadUrl(favorite.url) },
                        label = { Text(favorite.name) },
                    )
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = object : WebViewClient() {
                            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                                currentArticle = url?.let(UrlValidator::parse)
                                currentUrl = url
                                onCanGoBackChanged(view.canGoBack())
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onReceivedTitle(view: WebView, title: String?) {
                                currentTitle = title
                            }
                        }
                        loadUrl(startUrl)
                        webViewInstance = this
                        onWebViewCreated(this)
                    }
                },
            )

            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val url = currentUrl
                if (url != null && url.contains("inven.co.kr")) {
                    ExtendedFloatingActionButton(
                        onClick = { onAddFavorite(url, currentTitle ?: url) },
                    ) { Text("즐겨찾기 추가") }
                }

                currentArticle?.let { invenUrl ->
                    ExtendedFloatingActionButton(
                        onClick = { onReadArticle(invenUrl) },
                    ) { Text("이 글 읽기") }
                }
            }
        }
    }
}
