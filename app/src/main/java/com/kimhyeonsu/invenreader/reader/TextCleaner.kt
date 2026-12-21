package com.kimhyeonsu.invenreader.reader

import com.kimhyeonsu.invenreader.settings.PronunciationEntry
import org.jsoup.Jsoup
import org.jsoup.nodes.TextNode

object TextCleaner {

    private const val IMAGE_TOKEN = "IMG"
    private val IMAGE_GROUP_REGEX = Regex(
        Regex.escape(IMAGE_TOKEN) + """(?:\s*""" + Regex.escape(IMAGE_TOKEN) + ")*",
    )
    private val REPEATED_CHAR_REGEX = Regex("""(\S)\1{2,}""")
    private val SENTENCE_BOUNDARY_REGEX = Regex("""(?<=[.?!~])\s+|\n+""")
    private const val MIN_SENTENCE_LENGTH = 10

    /**
     * 설계서 5.4·10.4 규칙: 광고/스크립트 제거, 태그 경계를 줄바꿈으로, 링크 치환, 반복 문자 축약.
     * 연속된 이미지는 낱개로 "(이미지)(이미지)"처럼 읽지 않고 "(이미지 n장)"으로 묶는다.
     */
    fun clean(bodyHtml: String, readImagePlaceholder: Boolean = true): String {
        val doc = Jsoup.parse(bodyHtml)
        doc.select("script, style, iframe").remove()

        doc.select("br").forEach { it.before(TextNode("\n")) }
        doc.select("p, div").forEach { it.appendChild(TextNode("\n")) }

        doc.select("img").forEach { img ->
            img.replaceWith(TextNode(if (readImagePlaceholder) IMAGE_TOKEN else ""))
        }
        doc.select("a[href]").forEach { link ->
            link.replaceWith(TextNode("링크"))
        }

        val rawText = (doc.body() ?: doc).wholeText()
        val groupedImages = IMAGE_GROUP_REGEX.replace(rawText) { match ->
            val count = match.value.split(IMAGE_TOKEN).size - 1
            if (count <= 1) "(이미지)" else "(이미지 ${count}장)"
        }
        val collapsedRepeats = REPEATED_CHAR_REGEX.replace(groupedImages) { it.groupValues[1].repeat(2) }

        return collapsedRepeats.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    /** 설계서 10.4 발음 치환 사전: 설정에서 등록한 줄임말·은어를 읽기 직전에 치환한다. */
    fun applyPronunciation(text: String, dictionary: List<PronunciationEntry>): String =
        dictionary.fold(text) { acc, entry -> acc.replace(entry.pattern, entry.replacement) }

    /** 설계서 5.5 규칙: 문장부호/줄바꿈 기준 분할, 짧은 조각 병합, 긴 문장은 쉼표 기준 재분할. */
    fun splitSentences(text: String, maxLength: Int = 200): List<String> {
        val rough = text.split(SENTENCE_BOUNDARY_REGEX)
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val merged = mutableListOf<String>()
        for (piece in rough) {
            val previous = merged.lastOrNull()
            if (previous != null && previous.length < MIN_SENTENCE_LENGTH) {
                merged[merged.lastIndex] = "$previous $piece"
            } else {
                merged.add(piece)
            }
        }

        return merged.flatMap { splitIfTooLong(it, maxLength) }
    }

    private fun splitIfTooLong(sentence: String, maxLength: Int): List<String> {
        if (sentence.length <= maxLength) return listOf(sentence)

        val chunks = mutableListOf<String>()
        for (part in sentence.split(",")) {
            val trimmedPart = part.trim()
            val last = chunks.lastOrNull()
            if (last != null && last.length + trimmedPart.length + 2 <= maxLength) {
                chunks[chunks.lastIndex] = "$last, $trimmedPart"
            } else {
                chunks.add(trimmedPart)
            }
        }
        return chunks
    }
}
