package com.kimhyeonsu.invenreader.layout

import org.junit.Assert.assertEquals
import org.junit.Test

class LayoutModeTest {

    @Test
    fun `일반 폰 좁은 화면은 컴팩트 배치`() {
        val mode = decideLayoutMode(isExpandedWidth = false, foldIsHalfOpened = false, foldIsHorizontal = false)
        assertEquals(LayoutMode.COMPACT, mode)
    }

    @Test
    fun `폴드를 완전히 펼치면(넓은 폭) 좌우 2단`() {
        val mode = decideLayoutMode(isExpandedWidth = true, foldIsHalfOpened = false, foldIsHorizontal = false)
        assertEquals(LayoutMode.TWO_PANE_ROW, mode)
    }

    @Test
    fun `세로 경첩으로 반쯤 접히면(책 자세) 좌우 2단`() {
        val mode = decideLayoutMode(isExpandedWidth = false, foldIsHalfOpened = true, foldIsHorizontal = false)
        assertEquals(LayoutMode.TWO_PANE_ROW, mode)
    }

    @Test
    fun `가로 경첩으로 반쯤 접히면(플렉스 모드) 상하 2단`() {
        val mode = decideLayoutMode(isExpandedWidth = false, foldIsHalfOpened = true, foldIsHorizontal = true)
        assertEquals(LayoutMode.TWO_PANE_COLUMN, mode)
    }

    @Test
    fun `반쯤 접힌 경첩 방향이 폭 조건보다 우선한다`() {
        val mode = decideLayoutMode(isExpandedWidth = true, foldIsHalfOpened = true, foldIsHorizontal = true)
        assertEquals(LayoutMode.TWO_PANE_COLUMN, mode)
    }
}
