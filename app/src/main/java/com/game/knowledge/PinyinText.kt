package com.game.knowledge

import android.graphics.Canvas
import android.graphics.Paint
import android.icu.text.Transliterator
import android.os.Build
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.LineHeightSpan
import android.text.style.ReplacementSpan
import android.widget.TextView
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

/** Global opt-in ruby annotation, inherited by all screens and dialogs. */
val LocalShowPinyin = compositionLocalOf { false }

/** Pure guard; keep Latin, numbers, symbols and emoji unchanged. */
internal object PinyinPolicy {
    fun isHan(c: Char): Boolean =
        c.code in 0x3400..0x9FFF || c.code in 0xF900..0xFAFF

    fun hasHan(text: String): Boolean = text.any(::isHan)

    internal data class Glyph(val offset: Int, val value: String)
    fun glyphs(text: String): List<Glyph> {
        val result = ArrayList<Glyph>(text.length)
        var index = 0
        while (index < text.length) {
            val begin = index
            var code = Character.codePointAt(text, index)
            index += Character.charCount(code)
            while (index < text.length) {
                val next = Character.codePointAt(text, index)
                if (next in 0xFE00..0xFE0F || next in 0x1F3FB..0x1F3FF || next == 0x200D) {
                    index += Character.charCount(next)
                    if (next == 0x200D && index < text.length) {
                        code = Character.codePointAt(text, index)
                        index += Character.charCount(code)
                    }
                } else break
            }
            result.add(Glyph(begin, text.substring(begin, index)))
        }
        return result
    }

    fun isVisibleGlyph(value: String): Boolean = value.isNotBlank()

    /** Context-sensitive polyphonic readings covering encyclopedia, poetry, and game UI. */
    val phraseOverrides: Map<String, List<String>> = mapOf(
        "音乐" to listOf("yīn", "yuè"),
        "快乐" to listOf("kuài", "lè"),
        "乐园" to listOf("lè", "yuán"),
        "长大" to listOf("zhǎng", "dà"),
        "长高" to listOf("zhǎng", "gāo"),
        "成长" to listOf("chéng", "zhǎng"),
        "特长" to listOf("tè", "cháng"),
        "长城" to listOf("cháng", "chéng"),
        "长方形" to listOf("cháng", "fāng", "xíng"),
        "长短" to listOf("cháng", "duǎn"),
        "长度" to listOf("cháng", "dù"),
        "银行" to listOf("yín", "háng"),
        "行长" to listOf("háng", "zhǎng"),
        "行走" to listOf("xíng", "zǒu"),
        "行程" to listOf("xíng", "chéng"),
        "行为" to listOf("xíng", "wéi"),
        "行动" to listOf("xíng", "dòng"),
        "重庆" to listOf("chóng", "qìng"),
        "重复" to listOf("chóng", "fù"),
        "重新" to listOf("chóng", "xīn"),
        "重练" to listOf("chóng", "liàn"),
        "重试" to listOf("chóng", "shì"),
        "重量" to listOf("zhòng", "liàng"),
        "重要" to listOf("zhòng", "yào"),
        "重阳" to listOf("chóng", "yáng"),
        "重击" to listOf("zhòng", "jī"),
        "睡觉" to listOf("shuì", "jiào"),
        "觉得" to listOf("jué", "de"),
        "感觉" to listOf("gǎn", "jué"),
        "朝阳" to listOf("zhāo", "yáng"),
        "朝代" to listOf("cháo", "dài"),
        "朝着" to listOf("cháo", "zhe"),
        "朝辞" to listOf("zhāo", "cí"),
        "数数" to listOf("shǔ", "shù"),
        "数一数" to listOf("shǔ", "yì", "shǔ"),
        "数字" to listOf("shù", "zì"),
        "数学" to listOf("shù", "xué"),
        "数量" to listOf("shù", "liàng"),
        "步数" to listOf("bù", "shù"),
        "步数卡" to listOf("bù", "shù", "kǎ"),
        "答案" to listOf("dá", "àn"),
        "答题" to listOf("dá", "tí"),
        "答对" to listOf("dá", "duì"),
        "答错" to listOf("dá", "cuò"),
        "回答" to listOf("huí", "dá"),
        "好学" to listOf("hào", "xué"),
        "爱好" to listOf("ài", "hào"),
        "方便" to listOf("fāng", "biàn"),
        "便宜" to listOf("pián", "yi"),
        "发现" to listOf("fā", "xiàn"),
        "头发" to listOf("tóu", "fa"),
        "地方" to listOf("dì", "fang"),
        "地上" to listOf("dì", "shang"),
        "地图" to listOf("dì", "tú"),
        "地标" to listOf("dì", "biāo"),
        "地点" to listOf("dì", "diǎn"),
        "地面" to listOf("dì", "miàn"),
        "落地" to listOf("luò", "dì"),
        "空地" to listOf("kòng", "dì"),
        "空格" to listOf("kòng", "gé"),
        "空中" to listOf("kōng", "zhōng"),
        "得分" to listOf("dé", "fēn"),
        "得到" to listOf("dé", "dào"),
        "挑战" to listOf("tiǎo", "zhàn"),
        "挑选" to listOf("tiāo", "xuǎn"),
        "选择" to listOf("xuǎn", "zé"),
        "切换" to listOf("qiē", "huàn"),
        "调整" to listOf("tiáo", "zhěng"),
        "关卡" to listOf("guān", "qiǎ"),
        "收藏" to listOf("shōu", "cáng"),
        "藏着" to listOf("cáng", "zhe"),
        "隐藏" to listOf("yǐn", "cáng"),
        "诗歌" to listOf("shī", "gē"),
        "古诗" to listOf("gǔ", "shī"),
        "角色" to listOf("jué", "sè"),
        "角落" to listOf("jiǎo", "luò"),
        "动物" to listOf("dòng", "wù"),
        "植物" to listOf("zhí", "wù"),
        "科学" to listOf("kē", "xué"),
        "科技" to listOf("kē", "jì"),
        "知识" to listOf("zhī", "shí"),
        "认识" to listOf("rèn", "shi"),
        "化石" to listOf("huà", "shí"),
        "石头" to listOf("shí", "tou"),
        "还有" to listOf("hái", "yǒu"),
        "还是" to listOf("hái", "shì"),
        "还能" to listOf("hái", "néng"),
        "还可" to listOf("hái", "kě"),
        "返还" to listOf("fǎn", "huán"),
        "退还" to listOf("tuì", "huán"),
        "一只" to listOf("yì", "zhī"),
        "两只" to listOf("liǎng", "zhī"),
        "三只" to listOf("sān", "zhī"),
        "一题" to listOf("yì", "tí"),
        "一轮" to listOf("yì", "lún"),
        "一张" to listOf("yì", "zhāng"),
        "一步" to listOf("yí", "bù"),
        "同一行" to listOf("tóng", "yì", "háng"),
        "两行" to listOf("liǎng", "háng"),
        "三行" to listOf("sān", "háng"),
        "灯笼" to listOf("dēng", "long"),
        "着火" to listOf("zháo", "huǒ"),
        "着急" to listOf("zháo", "jí"),
        "能量" to listOf("néng", "liàng"),
        "积累" to listOf("jī", "lěi"),
        "累积" to listOf("lěi", "jī"),
        "参与" to listOf("cān", "yù"),
        "参加" to listOf("cān", "jiā"),
        "干净" to listOf("gān", "jìng"),
        "干旱" to listOf("gān", "hàn"),
        "树立" to listOf("shù", "lì"),
        "朝向" to listOf("cháo", "xiàng"),
        "朝阳" to listOf("zhāo", "yáng"),
        "弹力" to listOf("tán", "lì"),
        "弹性" to listOf("tán", "xìng"),
        "种子" to listOf("zhǒng", "zi"),
        "播种" to listOf("bō", "zhòng"),
        "沉重" to listOf("chén", "zhòng"),
        "海洋" to listOf("hǎi", "yáng"),
        "降落" to listOf("jiàng", "luò"),
        "投降" to listOf("tóu", "xiáng"),
        "调节" to listOf("tiáo", "jié"),
        "温度" to listOf("wēn", "dù")
    )

    private val sortedOverrides = phraseOverrides.entries.sortedBy { it.key.length }

    /**
     * Apply contextual polyphonic corrections over a contiguous Han sequence.
     * Longer phrases override shorter ones; ordinals like 第一题 keep first-tone yī.
     */
    internal fun correctReadings(
        sequence: String,
        syllables: MutableList<String>,
        afterNumber: Boolean = false
    ) {
        sortedOverrides.forEach { (phrase, reading) ->
            var pos = sequence.indexOf(phrase)
            while (pos >= 0) {
                for (j in reading.indices) {
                    if (pos + j < syllables.size) syllables[pos + j] = reading[j]
                }
                if (pos > 0 && sequence[pos - 1] == '第' && phrase[0] == '一') {
                    syllables[pos] = "yī"
                }
                pos = sequence.indexOf(phrase, pos + phrase.length)
            }
        }
        if (afterNumber && sequence.startsWith("只") && syllables.isNotEmpty()) {
            syllables[0] = "zhī"
        }
        if (afterNumber && syllables.isNotEmpty() &&
            (sequence == "行" || sequence.startsWith("行前") || sequence.startsWith("行后"))
        ) {
            syllables[0] = "háng"
        }
    }
}

/**
 * Android ICU Han-Latin adds tone marks and, for many phrases, uses contextual
 * readings. Works completely offline with no extra runtime dependencies.
 */
internal object PinyinRomanizer {
    private val transformer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        if (Build.VERSION.SDK_INT < 29) null
        else runCatching {
            val ids = Transliterator.getAvailableIDs().toList()
            when {
                "Han-Latin" in ids -> Transliterator.getInstance("Han-Latin")
                "Any-Latin" in ids -> Transliterator.getInstance("Any-Latin")
                else -> null
            }
        }.getOrNull()
    }
    private val cache = object : LinkedHashMap<String, List<String?>>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<String?>>) =
            size > 160
    }

    @Synchronized
    fun readings(text: String): List<String?> {
        cache[text]?.let { return it }
        val values = MutableList<String?>(text.length) { null }
        val engine = transformer
        var start = 0
        while (start < text.length) {
            if (!PinyinPolicy.isHan(text[start])) {
                start++
                continue
            }
            var end = start + 1
            while (end < text.length && PinyinPolicy.isHan(text[end])) end++
            val piece = text.substring(start, end)
            val phrase = if (engine != null) runCatching { engine.transliterate(piece) }.getOrNull().orEmpty() else ""
            val tokens = phrase.trim().split(Regex("\\s+")).filter(String::isNotBlank)
            val syllables = if (tokens.size == piece.length) {
                tokens.map { it.lowercase() }.toMutableList()
            } else {
                piece.map { ch ->
                    val single = if (engine != null) {
                        runCatching { engine.transliterate(ch.toString()) }.getOrNull()?.trim()
                    } else null
                    single?.lowercase().orEmpty()
                }.toMutableList()
            }
            var before = start - 1
            while (before >= 0 && text[before].isWhitespace()) before--
            PinyinPolicy.correctReadings(piece, syllables, before >= 0 && text[before].isDigit())
            for (k in piece.indices) {
                val s = syllables[k]
                if (s.isNotBlank() && s.none(PinyinPolicy::isHan)) {
                    values[start + k] = s
                }
            }
            start = end
        }
        cache[text] = values
        return values
    }

    fun indexedReadings(text: String): List<Pair<Int, String>> {
        val list = readings(text)
        val result = ArrayList<Pair<Int, String>>()
        list.forEachIndexed { idx, value ->
            if (!value.isNullOrBlank()) result.add(idx to value)
        }
        return result
    }
}

/**
 * Reserve ruby space for the ENTIRE line, including numerals and punctuation,
 * so digits, Latin letters, and Han characters share one exact baseline.
 */
private class PinyinLineHeightSpan(private val reservePx: Int) : LineHeightSpan {
    override fun chooseHeight(
        text: CharSequence, start: Int, end: Int,
        spanstartv: Int, v: Int, fm: Paint.FontMetricsInt
    ) {
        fm.ascent -= reservePx
        fm.top -= reservePx
    }
}

/**
 * Draw one condensed tonal-pinyin reading directly above the Han character
 * without widening the character's layout advance.
 */
private class PinyinSpan(
    private val ruby: String,
    private val rubySizePx: Float
) : ReplacementSpan() {
    override fun getSize(
        paint: Paint, text: CharSequence, start: Int,
        end: Int, fm: Paint.FontMetricsInt?
    ): Int = kotlin.math.ceil(paint.measureText(text, start, end).toDouble())
        .toInt().coerceAtLeast(1)

    override fun draw(
        canvas: Canvas, text: CharSequence, start: Int, end: Int,
        x: Float, top: Int, y: Int, bottom: Int, paint: Paint
    ) {
        val oldSize = paint.textSize
        val oldScale = paint.textScaleX
        val oldColor = paint.color
        val oldAscent = paint.fontMetrics.ascent
        val han = text.subSequence(start, end).toString()
        val hanWidth = paint.measureText(han)
        val advance = getSize(paint, text, start, end, null).toFloat()
        val centerX = x + advance / 2f
        canvas.drawText(han, centerX - hanWidth / 2f, y.toFloat(), paint)

        paint.textSize = rubySizePx
        paint.textScaleX = 1f
        val readingWidth = paint.measureText(ruby)
        paint.textScaleX = PinyinGlyphLayout.scaleFor(readingWidth, advance)
        val renderedWidth = paint.measureText(ruby)
        canvas.drawText(ruby, centerX - renderedWidth / 2f, y + oldAscent - oldSize * .04f, paint)
        paint.textSize = oldSize
        paint.textScaleX = oldScale
        paint.color = oldColor
    }
}

private fun rubyText(source: String, reservePx: Int, rubySizePx: Float): CharSequence {
    val output = SpannableStringBuilder(source)
    if (source.isNotEmpty()) {
        output.setSpan(
            PinyinLineHeightSpan(reservePx), 0, source.length,
            Spanned.SPAN_INCLUSIVE_INCLUSIVE
        )
    }
    PinyinRomanizer.indexedReadings(source).forEach { (index, ruby) ->
        output.setSpan(PinyinSpan(ruby, rubySizePx), index, index + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    return output
}

/**
 * Shared text entry point. When off, renders the exact Material 3 Text layout.
 * When on (Android 10+), renders via native TextView with PinyinLineHeightSpan
 * and PinyinSpan so Han spacing stays natural and baselines align perfectly.
 */
@Composable
fun PinyinText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current
) {
    val show = LocalShowPinyin.current
    val density = LocalDensity.current
    val resolvedColor = if (color != Color.Unspecified) color
    else if (style.color != Color.Unspecified) style.color else LocalContentColor.current
    val resolvedSize = if (fontSize.isSpecified) fontSize
    else if (style.fontSize.isSpecified) style.fontSize else 16.sp
    val textPx = with(density) { resolvedSize.toPx() }
    val spans = if (show && PinyinPolicy.hasHan(text) && Build.VERSION.SDK_INT >= 29) {
        remember(text) { PinyinRomanizer.indexedReadings(text) }
    } else emptyList()
    if (!show || spans.isEmpty()) {
        MaterialText(
            text = text, modifier = modifier, color = color, fontSize = fontSize,
            fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = fontFamily,
            letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign,
            lineHeight = lineHeight, overflow = overflow, softWrap = softWrap,
            maxLines = maxLines, minLines = minLines, onTextLayout = onTextLayout, style = style
        )
        return
    }
    val rubySizePx = with(density) {
        PinyinGlyphLayout.annotationSizePx(textPx, 7.sp.toPx(), 10.sp.toPx())
    }
    val rubyReserve = kotlin.math.ceil(rubySizePx * 1.3f).toInt()
    val ruby = remember(text, rubyReserve, rubySizePx) {
        rubyText(text, rubyReserve, rubySizePx)
    }
    AndroidView(
        factory = { ctx ->
            TextView(ctx).apply {
                includeFontPadding = false
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
            }
        },
        modifier = modifier,
        update = { view ->
            view.text = ruby
            view.setTextColor(resolvedColor.toArgb())
            view.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, textPx)
            val bold = (fontWeight?.weight ?: style.fontWeight?.weight ?: 400) >= 600
            val italic = (fontStyle ?: style.fontStyle) == FontStyle.Italic
            view.setTypeface(
                null,
                (if (bold) android.graphics.Typeface.BOLD else 0) or
                    (if (italic) android.graphics.Typeface.ITALIC else 0)
            )
            view.setSingleLine(!softWrap)
            if (softWrap && style.lineBreak == LineBreak.Heading) {
                view.breakStrategy = android.text.Layout.BREAK_STRATEGY_BALANCED
            }
            view.maxLines = maxLines.coerceAtLeast(1)
            view.minLines = minLines.coerceAtLeast(1)
            view.ellipsize = if (overflow == TextOverflow.Ellipsis) TextUtils.TruncateAt.END else null
            view.gravity = android.view.Gravity.CENTER_VERTICAL or when (textAlign) {
                TextAlign.Center -> android.view.Gravity.CENTER_HORIZONTAL
                TextAlign.End, TextAlign.Right -> android.view.Gravity.END
                else -> android.view.Gravity.START
            }
            view.textAlignment = when (textAlign) {
                TextAlign.Center -> android.view.View.TEXT_ALIGNMENT_CENTER
                TextAlign.End, TextAlign.Right -> android.view.View.TEXT_ALIGNMENT_VIEW_END
                else -> android.view.View.TEXT_ALIGNMENT_VIEW_START
            }
            if (lineHeight.isSpecified) {
                val linePx = with(density) { lineHeight.toPx() }
                view.setLineSpacing((linePx - textPx * 1.3f).coerceAtLeast(0f), 1f)
            } else view.setLineSpacing(0f, 1f)
        }
    )
}
