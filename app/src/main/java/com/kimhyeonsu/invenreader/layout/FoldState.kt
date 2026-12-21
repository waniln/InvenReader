package com.kimhyeonsu.invenreader.layout

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

/** 지금 접힘 상태(FoldingFeature)를 구독한다. 접히지 않은 기기는 항상 null. */
@Composable
fun rememberFoldingFeature(activity: Activity): FoldingFeature? {
    var foldingFeature by remember { mutableStateOf<FoldingFeature?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(activity, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            WindowInfoTracker.getOrCreate(activity)
                .windowLayoutInfo(activity)
                .collect { layoutInfo ->
                    foldingFeature = layoutInfo.displayFeatures
                        .filterIsInstance<FoldingFeature>()
                        .firstOrNull()
                }
        }
    }

    return foldingFeature
}
