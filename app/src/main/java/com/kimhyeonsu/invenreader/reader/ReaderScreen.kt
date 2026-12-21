package com.kimhyeonsu.invenreader.reader

import android.content.ClipboardManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kimhyeonsu.invenreader.tts.SentenceQueueController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(viewModel: ReaderViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        if (uiState.urlInput.isBlank()) {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            val clipText = clipboard?.primaryClip
                ?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)
                ?.text
                ?.toString()
            if (!clipText.isNullOrBlank() && UrlValidator.parse(clipText) != null) {
                viewModel.onUrlInputChanged(clipText)
            }
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("인벤 리더") }) },
        bottomBar = {
            if (uiState.sentences.isNotEmpty()) {
                PlaybackBar(
                    phase = uiState.playbackPhase,
                    hasComments = uiState.firstCommentIndex != null,
                    onPrevious = viewModel::previous,
                    onPlayPause = viewModel::togglePlayPause,
                    onNext = viewModel::next,
                    onStop = viewModel::stop,
                    onSkipToComments = viewModel::skipToComments,
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
        ) {
            UrlInputRow(
                value = uiState.urlInput,
                onValueChange = viewModel::onUrlInputChanged,
                onReadClick = viewModel::onReadClick,
            )

            Spacer(modifier = Modifier.height(12.dp))

            when (uiState.status) {
                ReaderUiState.Status.Loading -> LoadingRow()
                ReaderUiState.Status.Error -> Text(uiState.errorMessage ?: "오류가 발생했습니다")
                else -> Unit
            }

            if (uiState.sentences.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(uiState.articleTitle, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                SentenceList(
                    sentences = uiState.sentences,
                    currentIndex = uiState.currentIndex,
                    onSentenceClick = viewModel::seekToSentence,
                )
            }
        }
    }
}

@Composable
private fun LoadingRow() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("불러오는 중…")
    }
}

@Composable
private fun UrlInputRow(
    value: String,
    onValueChange: (String) -> Unit,
    onReadClick: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            placeholder = { Text("인벤 게시글 URL") },
        )
        Spacer(modifier = Modifier.width(8.dp))
        Button(onClick = onReadClick) { Text("읽기") }
    }
}

@Composable
private fun SentenceList(
    sentences: List<ReaderSentence>,
    currentIndex: Int,
    onSentenceClick: (Int) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(currentIndex) {
        if (currentIndex >= 0) {
            listState.animateScrollToItem(currentIndex)
        }
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        itemsIndexed(sentences) { index, sentence ->
            SentenceRow(
                sentence = sentence,
                highlighted = index == currentIndex,
                onClick = { onSentenceClick(index) },
            )
        }
    }
}

@Composable
private fun SentenceRow(
    sentence: ReaderSentence,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val backgroundColor = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    val startPadding = if (sentence.kind == ReaderSentence.Kind.REPLY) 32.dp else 16.dp

    Surface(
        color = backgroundColor,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Text(
            text = sentence.text,
            fontWeight = if (sentence.kind == ReaderSentence.Kind.COMMENT_INTRO) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(start = startPadding, end = 16.dp, top = 8.dp, bottom = 8.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaybackBar(
    phase: SentenceQueueController.Phase,
    hasComments: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit,
    onSkipToComments: () -> Unit,
) {
    BottomAppBar {
        TextButton(onClick = onPrevious) { Text("이전") }
        TextButton(onClick = onPlayPause) {
            Text(if (phase == SentenceQueueController.Phase.PLAYING) "일시정지" else "재생")
        }
        TextButton(onClick = onNext) { Text("다음") }
        TextButton(onClick = onStop) { Text("정지") }
        if (hasComments) {
            TextButton(onClick = onSkipToComments) { Text("댓글로") }
        }
    }
}
