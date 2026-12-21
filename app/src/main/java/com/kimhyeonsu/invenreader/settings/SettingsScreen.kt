package com.kimhyeonsu.invenreader.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val startUrl by viewModel.startUrl.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val dictionary by viewModel.pronunciationDictionary.collectAsState()

    var startUrlInput by remember(startUrl) { mutableStateOf(startUrl) }
    var patternInput by remember { mutableStateOf("") }
    var replacementInput by remember { mutableStateOf("") }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text("둘러보기 시작 페이지", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = startUrlInput,
                    onValueChange = { startUrlInput = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = { viewModel.setStartUrl(startUrlInput) }) { Text("저장") }
            }

            Spacer(Modifier.height(24.dp))
            Text("즐겨찾기 게시판", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "둘러보기 화면에서 [즐겨찾기 추가]를 누르면 여기 등록돼요.",
                style = MaterialTheme.typography.bodySmall,
            )
        }

        items(favorites) { favorite ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(favorite.name)
                    Text(favorite.url, style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { viewModel.removeFavorite(favorite.url) }) { Text("삭제") }
            }
        }

        item {
            Spacer(Modifier.height(24.dp))
            Text("발음 치환 사전", style = MaterialTheme.typography.titleMedium)
            Text("예: ㅇㅈ → 인정", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = patternInput,
                    onValueChange = { patternInput = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("바꿀 말") },
                )
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = replacementInput,
                    onValueChange = { replacementInput = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("읽을 말") },
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (patternInput.isNotBlank()) {
                            viewModel.addPronunciationEntry(patternInput, replacementInput)
                            patternInput = ""
                            replacementInput = ""
                        }
                    },
                ) { Text("추가") }
            }
        }

        items(dictionary) { entry ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${entry.pattern} → ${entry.replacement}", modifier = Modifier.weight(1f))
                TextButton(onClick = { viewModel.removePronunciationEntry(entry.pattern) }) { Text("삭제") }
            }
        }

        item {
            Spacer(Modifier.height(24.dp))
            Text(
                "버전 ${appVersionName()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 설계서 10.6 "버전 표시": 배포마다 올라가는 versionName을 그대로 보여준다. */
@Composable
private fun appVersionName(): String {
    val context = LocalContext.current
    return remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "알 수 없음"
    }
}
