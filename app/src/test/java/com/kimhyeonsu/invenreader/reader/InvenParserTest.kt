package com.kimhyeonsu.invenreader.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InvenParserTest {

    private fun loadSample(name: String): String =
        checkNotNull(javaClass.classLoader?.getResourceAsStream("samples/$name")) {
            "fixture not found: $name"
        }.bufferedReader(Charsets.UTF_8).readText()

    private val normalBoardSamples = listOf(
        "sample_black_freeboard.html",
        "sample_diablo4.html",
        "sample_gta6.html",
        "sample_lineageclassic.html",
        "sample_lineagem.html",
        "sample_lostark_freeboard.html",
        "sample_maple.html",
        "sample_mapleidle.html",
        "sample_nte.html",
        "sample_sol.html",
    )

    @Test
    fun `모든 일반 게시판 샘플 10개에서 제목과 본문을 찾는다`() {
        for (sample in normalBoardSamples) {
            val article = InvenParser.parse(loadSample(sample))
            assertTrue("$sample: title blank", article.title.isNotBlank())
            assertTrue("$sample: body blank", article.bodyHtml.isNotBlank())
            assertFalse("$sample: should not fall back to og summary", article.isFallbackBody)
        }
    }

    @Test
    fun `갤러리형 게시판은 og 제목으로 대체되지만 본문은 powerbbsContent에서 찾는다`() {
        val gallerySamples = listOf("sample_black_gallery.html", "sample_lostark_gallery.html")
        for (sample in gallerySamples) {
            val article = InvenParser.parse(loadSample(sample))
            assertTrue("$sample: title blank", article.title.isNotBlank())
            assertTrue("$sample: body blank", article.bodyHtml.isNotBlank())
            assertFalse("$sample: body should come from powerbbsContent, not og fallback", article.isFallbackBody)
        }
    }

    private val mobileLostarkSamples = listOf(
        "sample_mobile_lostark_notice.html",
        "sample_mobile_lostark_patch.html",
        "sample_mobile_lostark_general1.html",
        "sample_mobile_lostark_general2.html",
        "sample_mobile_lostark_gallery.html",
        "sample_mobile_lostark_free1.html",
        "sample_mobile_lostark_free2.html",
        "sample_mobile_lostark_free3.html",
    )

    @Test
    fun `v2 모바일 로스트아크 샘플 8개에서 제목과 본문을 찾는다`() {
        for (sample in mobileLostarkSamples) {
            val article = InvenParser.parse(loadSample(sample))
            assertTrue("$sample: title blank", article.title.isNotBlank())
            assertTrue("$sample: body blank", article.bodyHtml.isNotBlank())
            assertFalse("$sample: should not fall back to og summary", article.isFallbackBody)
        }
    }

    @Test
    fun `모바일 샘플 제목은 articleSubject에서 그대로 뽑힌다`() {
        val article = InvenParser.parse(loadSample("sample_mobile_lostark_free1.html"))
        assertTrue(article.title.contains("바람남 멜주"))
    }

    @Test
    fun `디아블로4 샘플 제목이 실제 글 제목과 일치한다`() {
        val article = InvenParser.parse(loadSample("sample_diablo4.html"))
        assertTrue(article.title.contains("메피런"))
    }

    @Test
    fun `리니지M 샘플 제목이 실제 글 제목과 일치한다`() {
        val article = InvenParser.parse(loadSample("sample_lineagem.html"))
        assertTrue(article.title.contains("인장 이벤트"))
    }

    @Test
    fun `본문도 og 메타태그도 없으면 og description으로 대체하고 fallback 플래그를 켠다`() {
        val html = """
            <html>
            <head>
                <meta property="og:title" content="제목만 있는 글" />
                <meta property="og:description" content="요약 설명입니다" />
            </head>
            <body></body>
            </html>
        """.trimIndent()

        val article = InvenParser.parse(html)
        assertEquals("제목만 있는 글", article.title)
        assertEquals("요약 설명입니다", article.bodyHtml)
        assertTrue(article.isFallbackBody)
    }
}
