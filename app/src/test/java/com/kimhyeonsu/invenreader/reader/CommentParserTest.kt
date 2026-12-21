package com.kimhyeonsu.invenreader.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentParserTest {

    private fun loadFixture(name: String): String =
        checkNotNull(javaClass.classLoader?.getResourceAsStream("samples/$name")) {
            "fixture not found: $name"
        }.bufferedReader(Charsets.UTF_8).readText()

    @Test
    fun `첫 응답에서 lastBlock과 최신 블록 댓글을 읽는다`() {
        val parsed = CommentParser.parse(loadFixture("comments_lineagem_first.json"))
        assertEquals(700, parsed.lastBlock)
        assertTrue(parsed.regular.isNotEmpty())
        assertTrue(parsed.best.isEmpty())
    }

    @Test
    fun `부모 댓글과 자기 자신의 번호가 같으면 최상위 댓글이다`() {
        val parsed = CommentParser.parse(loadFixture("comments_lineagem_first.json"))
        val top = parsed.regular.first()
        assertEquals(top.id, top.parentId)
        assertFalse(top.isReply)
    }

    @Test
    fun `부모 번호가 다르면 대댓글로 인식한다`() {
        val parsed = CommentParser.parse(loadFixture("comments_lineagem_block100.json"))
        val reply = parsed.regular.first { it.id != it.parentId }
        assertTrue(reply.isReply)
        assertTrue(parsed.regular.any { it.id == reply.parentId })
    }

    @Test
    fun `titles 파라미터로 채워 받은 블록도 동일하게 파싱된다`() {
        val parsed = CommentParser.parse(loadFixture("comments_lineagem_block100.json"))
        assertTrue(parsed.regular.size > 100)
    }

    @Test
    fun `베스트 댓글이 있는 응답에서는 best 리스트가 채워진다`() {
        val parsed = CommentParser.parse(loadFixture("comments_maple_with_best.json"))
        assertTrue(parsed.best.isNotEmpty())
        assertTrue(parsed.best.all { it.isBest })
        assertEquals(0, parsed.lastBlock)
    }

    @Test
    fun `댓글 본문의 HTML 엔티티는 읽을 수 있는 문자로 변환된다`() {
        val parsed = CommentParser.parse(loadFixture("comments_lineagem_first.json"))
        assertTrue(parsed.regular.none { it.text.contains("&amp;") })
    }

    @Test
    fun `이중 인코딩된 nbsp도 글자 그대로 남지 않고 공백으로 바뀐다`() {
        val parsed = CommentParser.parse(loadFixture("comments_lineagem_first.json"))
        val nonBreakingSpace = Char(0xA0)
        assertTrue(parsed.regular.none { it.text.contains("&nbsp;") })
        assertTrue(parsed.regular.none { it.text.contains(nonBreakingSpace) })
    }
}
