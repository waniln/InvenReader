package com.kimhyeonsu.invenreader.reader

import com.kimhyeonsu.invenreader.settings.PronunciationEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextCleanerTest {

    @Test
    fun `스크립트와 스타일은 제거된다`() {
        val html = "<div>본문<script>alert(1)</script><style>.a{color:red}</style></div>"
        val cleaned = TextCleaner.clean(html)
        assertFalse(cleaned.contains("alert"))
        assertFalse(cleaned.contains("color:red"))
        assertEquals("본문", cleaned)
    }

    @Test
    fun `이미지는 설정에 따라 이미지 표시 또는 생략된다`() {
        val html = "<div>사진 보세요<img src='a.png'>끝</div>"
        assertEquals("사진 보세요(이미지)끝", TextCleaner.clean(html, readImagePlaceholder = true))
        assertEquals("사진 보세요끝", TextCleaner.clean(html, readImagePlaceholder = false))
    }

    @Test
    fun `연속된 이미지는 낱개가 아니라 n장으로 묶인다`() {
        val html = "<div>스샷 모음<img src='a.png'><img src='b.png'><img src='c.png'>끝</div>"
        assertEquals("스샷 모음(이미지 3장)끝", TextCleaner.clean(html))
    }

    @Test
    fun `이미지가 하나면 n장이 아니라 그냥 이미지로 읽는다`() {
        val html = "<div>사진<img src='a.png'>끝</div>"
        assertEquals("사진(이미지)끝", TextCleaner.clean(html))
    }

    @Test
    fun `떨어져 있는 이미지는 따로 묶지 않는다`() {
        val html = "<div>사진1<img src='a.png'>설명<img src='b.png'>사진2</div>"
        assertEquals("사진1(이미지)설명(이미지)사진2", TextCleaner.clean(html))
    }

    @Test
    fun `발음 사전에 등록한 표현은 읽기 전에 치환된다`() {
        val dictionary = listOf(
            PronunciationEntry("ㅇㅈ", "인정"),
            PronunciationEntry("ㄹㅇ", "레알"),
        )
        val result = TextCleaner.applyPronunciation("ㅇㅈ 이거 ㄹㅇ 맞음", dictionary)
        assertEquals("인정 이거 레알 맞음", result)
    }

    @Test
    fun `링크는 링크라는 단어로 치환된다`() {
        val html = "<div>참고: <a href='https://example.com'>https://example.com</a></div>"
        assertEquals("참고: 링크", TextCleaner.clean(html))
    }

    @Test
    fun `같은 글자 반복은 2글자로 줄어든다`() {
        val html = "<div>ㅋㅋㅋㅋㅋ 진짜 웃기다 ㅠㅠㅠㅠ</div>"
        assertEquals("ㅋㅋ 진짜 웃기다 ㅠㅠ", TextCleaner.clean(html))
    }

    @Test
    fun `블록 요소 경계는 줄바꿈으로 분리되고 빈 줄은 사라진다`() {
        val html = "<div>첫 줄</div><div></div><p>둘째 줄</p>"
        assertEquals("첫 줄\n둘째 줄", TextCleaner.clean(html))
    }

    @Test
    fun `10자 미만 조각은 앞 문장과 합쳐진다`() {
        val sentences = TextCleaner.splitSentences("오늘 날씨 좋다. ㅋㅋ. 내일은 비가 온다고 한다.")
        assertEquals(listOf("오늘 날씨 좋다. ㅋㅋ.", "내일은 비가 온다고 한다."), sentences)
    }

    @Test
    fun `최대 길이를 넘는 문장은 쉼표 기준으로 다시 나뉜다`() {
        val longSentence = (1..5).joinToString(", ") { "매우 긴 구절 번호 $it" } + "."
        val sentences = TextCleaner.splitSentences(longSentence, maxLength = 30)
        assertEquals(3, sentences.size)
        assertTrue(sentences.all { it.length <= 30 })
    }
}
