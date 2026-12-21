package com.kimhyeonsu.invenreader.layout

enum class LayoutMode { COMPACT, TWO_PANE_ROW, TWO_PANE_COLUMN }

/**
 * 설계서 10.5·"회전 대응" 규칙을 그대로 옮긴 순수 함수: "반쯤 접힘이면 경첩 방향으로
 * 나누고, 아니면 화면 폭으로 고른다". android.window/material3 타입에 기대지 않아
 * JVM 단위 테스트로 전부 검증한다 — 실제 WindowSizeClass/FoldingFeature 값은
 * 호출부(Composable)에서 이 세 개의 불리언으로 바꿔 넘긴다.
 */
fun decideLayoutMode(
    isExpandedWidth: Boolean,
    foldIsHalfOpened: Boolean,
    foldIsHorizontal: Boolean,
): LayoutMode = when {
    foldIsHalfOpened && foldIsHorizontal -> LayoutMode.TWO_PANE_COLUMN
    foldIsHalfOpened -> LayoutMode.TWO_PANE_ROW
    isExpandedWidth -> LayoutMode.TWO_PANE_ROW
    else -> LayoutMode.COMPACT
}
