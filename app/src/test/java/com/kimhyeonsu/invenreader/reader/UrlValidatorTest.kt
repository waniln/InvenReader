package com.kimhyeonsu.invenreader.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlValidatorTest {

    @Test
    fun `www 주소를 그대로 파싱한다`() {
        val result = UrlValidator.parse("https://www.inven.co.kr/board/lineagem/5019/775397")
        assertEquals(InvenUrl("lineagem", "5019", "775397"), result)
    }

    @Test
    fun `모바일 주소도 같은 게시판 정보로 파싱한다`() {
        val result = UrlValidator.parse("https://m.inven.co.kr/board/lineagem/5019/775397")
        assertEquals(InvenUrl("lineagem", "5019", "775397"), result)
    }

    @Test
    fun `www 없는 주소도 파싱한다`() {
        val result = UrlValidator.parse("https://inven.co.kr/board/maple/5974/7557113")
        assertEquals(InvenUrl("maple", "5974", "7557113"), result)
    }

    @Test
    fun `쿼리 문자열이 붙어도 정규화 결과에는 남지 않는다`() {
        val result = UrlValidator.parse("https://www.inven.co.kr/board/ib/6413/2584?iskin=webzine")
        assertEquals("https://m.inven.co.kr/board/ib/6413/2584", result?.normalized())
    }

    @Test
    fun `v2부터 정규화 결과는 모바일 주소를 기준으로 한다`() {
        val result = UrlValidator.parse("https://www.inven.co.kr/board/lineagem/5019/775397")
        assertEquals("https://m.inven.co.kr/board/lineagem/5019/775397", result?.normalized())
    }

    @Test
    fun `공유 텍스트에 제목과 URL이 섞여 있어도 URL만 뽑아낸다`() {
        val shared = "꼭 보세요 ㅋㅋ https://www.inven.co.kr/board/gta6/6358/1032 진짜 웃김"
        val result = UrlValidator.parse(shared)
        assertEquals(InvenUrl("gta6", "6358", "1032"), result)
    }

    @Test
    fun `인벤 주소가 아니면 null을 반환한다`() {
        assertNull(UrlValidator.parse("https://www.naver.com/"))
        assertNull(UrlValidator.parse("그냥 아무 텍스트"))
    }
}
