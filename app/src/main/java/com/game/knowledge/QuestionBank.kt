package com.game.knowledge

import android.content.Context
import org.json.JSONArray
import kotlin.random.Random

data class KnowledgeQuestion(
    val id: String,
    val grade: Int,
    val domain: String,
    val topic: String,
    val kind: String,
    val stars: Int,
    val question: String,
    val answer: String,
    val options: List<String>,
    val explanation: String,
    val source: String,
    val extension: Boolean = false,
    val diagram: String = "",
    val family: String = ""
)

data class QuestionFilter(
    val grade: Int = 1, // -1: all grades, 1..6: matching curricular grade
    val domain: String = "全部",
    val topic: String = "全部",
    val kind: String = "全部",
    val includeExtension: Boolean = false
)

/**
 * Keep every child's chosen grade strict. Adding appropriate 1st and 2nd
 * grade literature is better than silently substituting older children's work.
 */
internal object QuestionFilterChoices {
    // Old "kind" values describe the source spreadsheet. All games use
    // the same choices, so a stale kind must never hide available lessons.
    fun restore(all: List<KnowledgeQuestion>, saved: QuestionFilter): QuestionFilter {
        val grade = saved.grade.takeIf { it == -1 || it in 1..6 } ?: 1
        val base = QuestionFilter(grade, includeExtension = saved.includeExtension)
        // Older settings allowed choosing a topic before choosing its domain.
        if (saved.domain == "全部") {
            if (saved.topic == "全部") return base
            val owners = KnowledgeBank.matching(all, base.copy(topic = saved.topic))
                .map { it.domain }.distinct()
            return if (owners.size == 1) base.copy(domain = owners.single(), topic = saved.topic)
                else base
        }
        if (saved.domain !in domains(all, base)) return base
        val scoped = base.copy(domain = saved.domain)
        return if (saved.topic in topics(all, scoped)) scoped.copy(topic = saved.topic) else scoped
    }

    fun summary(filter: QuestionFilter, count: Int, available: Int): String {
        val grade = if (filter.grade == -1) "小学全年级" else "${filter.grade}年级"
        val scope = listOfNotNull(grade, filter.domain.takeUnless { it == "全部" },
            filter.topic.takeUnless { it == "全部" },
            "含拓展".takeIf { filter.includeExtension })
        return scope.joinToString(" · ") + " · 每轮${minOf(available,count)}题"
    }

    /** Only categories with questions in the selected grade appear. */
    fun domains(all: List<KnowledgeQuestion>, filter: QuestionFilter): List<String> =
        all.asSequence().filter { filter.grade == -1 || it.grade == filter.grade }
            .filter { filter.includeExtension || !it.extension }
            .map { it.domain }.distinct().sorted().toList()

    /** Topics are narrowed only after an explicit domain and grade selection. */
    fun topics(all: List<KnowledgeQuestion>, filter: QuestionFilter): List<String> =
        all.asSequence()
            .filter { filter.grade == -1 || it.grade == filter.grade }
            .filter { filter.includeExtension || !it.extension }
            .filter { filter.domain == "全部" || it.domain == filter.domain }
            .map { it.topic }.distinct().sorted().toList()

    /**
     * Never broaden curricular grade silently. Unavailable domains are not
     * selectable; if only an old "kind" filter blocks this domain, reset kind.
     */
    fun selectDomain(
        all: List<KnowledgeQuestion>, filter: QuestionFilter, selected: String
    ): QuestionFilter {
        if (selected == "全部") return filter.copy(domain = "全部", topic = "全部")
        val existsInGrade = selected in domains(all, filter)
        if (!existsInGrade) return filter
        val candidate = filter.copy(domain = selected, topic = "全部")
        return if (KnowledgeBank.matching(all, candidate).isEmpty())
            candidate.copy(kind = "全部") else candidate
    }

    /** Old kind filters can exclude a new topic even though the topic exists. */
    fun selectTopic(
        all: List<KnowledgeQuestion>, filter: QuestionFilter, selected: String
    ): QuestionFilter {
        val candidate = filter.copy(topic = selected)
        return if (selected != "全部" &&
            KnowledgeBank.matching(all, candidate).isEmpty() &&
            KnowledgeBank.matching(all, candidate.copy(kind = "全部")).isNotEmpty()
        ) candidate.copy(kind = "全部") else candidate
    }
}

object KnowledgeBank {
    fun load(context: Context): List<KnowledgeQuestion> {
        val text = context.assets.open("questions.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val arr = JSONArray(text)
        return (0 until arr.length()).map { i ->
            val q = arr.getJSONObject(i)
            val opt = q.getJSONArray("options")
            KnowledgeQuestion(
                q.getString("id"), q.getInt("grade"), q.getString("domain"),
                q.getString("topic"), q.getString("kind"), q.getInt("stars"),
                q.getString("question"), q.getString("answer"),
                (0 until opt.length()).map { opt.getString(it) },
                q.getString("explanation"), q.optString("source", ""),
                q.optBoolean("extension"), q.optString("diagram"), q.optString("family")
            )
        }
    }
    fun matching(questions: List<KnowledgeQuestion>, filter: QuestionFilter): List<KnowledgeQuestion> =
        questions.filter { q ->
            (filter.grade == -1 || q.grade == filter.grade) &&
            (filter.includeExtension || !q.extension) &&
            (filter.domain == "全部" || q.domain == filter.domain) &&
            (filter.topic == "全部" || q.topic == filter.topic) &&
            (filter.kind == "全部" || q.kind == filter.kind)
        }
    /** In 0.1.x the latest batch was stored in display order. The first ID now
     * denotes the last card dealt so replaying a small topic can avoid it. */
    internal fun recentIds(ids: List<String>, legacyBatchSize: Int = 0): Set<String> {
        val n = legacyBatchSize.coerceIn(0, ids.size)
        return (ids.take(n).asReversed() + ids.drop(n)).toSet()
    }

    /** Prefer unseen questions across adjacent rounds while preserving no repeats inside one. */
    fun round(
        questions: List<KnowledgeQuestion>, filter: QuestionFilter, count: Int,
        random: Random = Random.Default, avoidIds: Set<String> = emptySet()
    ): List<KnowledgeQuestion> {
        val pool = matching(questions,filter)
        // Rotate through skills before showing another version of the same exercise.
        // Choose within the recent bucket by age when the whole topic has been seen.
        val age = avoidIds.withIndex().associate { it.value to it.index }
        val (recent,fresh) = pool.partition { it.id in avoidIds }
        val skills = mutableMapOf<String,Int>()
        val limit = count.coerceAtLeast(1)
        fun spaced(items:List<KnowledgeQuestion>):List<KnowledgeQuestion> {
            return items.map { q ->
                val key = q.family.ifEmpty { q.id }
                val position = skills.getOrDefault(key,0)
                skills[key] = position+1
                position to q
            }.sortedBy { it.first }.map { it.second }
        }
        val first = spaced(fresh.shuffled(random)).take(limit)
        if(first.size==limit) return first
        // Pick the oldest batch before randomising its display order. Otherwise
        // a whole-topic round repeats forever in the same or reversed order.
        val batch = recent.sortedByDescending { age[it.id] }.take(limit-first.size)
        val replay = batch.shuffled(random).toMutableList()
        if (first.isEmpty() && replay.size > 1 && replay.first().id == avoidIds.firstOrNull()) {
            replay.add(replay.removeAt(0))
        }
        return first + spaced(replay)
    }
}

object DuelRules {
    val speedLabels = listOf("慢速","适中","快速","极速")
    fun reactionMs(level: Int, random: Random = Random.Default): Long {
        val (min, max) = when (level.coerceIn(0,3)) {
            0 -> 6000L to 8000L
            1 -> 4000L to 6000L
            2 -> 2500L to 4000L
            else -> 1500L to 2500L
        }
        return random.nextLong(min,max + 1)
    }
    fun aiAccuracy(level: Int): Double = when (level.coerceIn(0, 3)) {
        0 -> 0.72
        1 -> 0.84
        2 -> 0.92
        else -> 0.97
    }
    fun pickAiAnswer(question: KnowledgeQuestion, level: Int, random: Random = Random.Default): String {
        if (random.nextDouble() < aiAccuracy(level)) return question.answer
        val distractors = question.options.filter { it != question.answer }
        return if (distractors.isEmpty()) question.answer else distractors.random(random)
    }
    fun winnerByAccuracy(left: Int, right: Int, leftMs: Long, rightMs: Long): Int = when {
        left > right -> 0
        right > left -> 1
        leftMs < rightMs -> 0
        rightMs < leftMs -> 1
        else -> -1
    }
}

fun pictureFor(question: KnowledgeQuestion): String {
    // Never inspect the answer: illustrations are shown before children reveal it.
    val haystack = question.question + question.topic
    val specific = listOf(
        "眼睛" to "👀", "鼻子" to "👃", "耳朵" to "👂", "牙齿" to "🦷",
        "蜻蜓" to "🔍", "鳄鱼" to "🐊", "火星" to "🔭",
        "蝴蝶" to "🦋", "青蛙" to "🐸", "蜗牛" to "🐌",
        "蚂蚁" to "🐜", "蜜蜂" to "🐝", "熊猫" to "🐼", "老虎" to "🐯",
        "狮子" to "🦁", "鲸" to "🐳", "海豚" to "🐬", "企鹅" to "🐧",
        "乌龟" to "🐢", "章鱼" to "🐙", "鱼" to "🐟", "鸟" to "🐦",
        "猴子" to "🐒", "兔" to "🐇", "猫" to "🐱", "狗" to "🐶",
        "蛇" to "🐍", "恐龙" to "🦕", "植物" to "🌿", "花" to "🌷",
        "向日葵" to "🌻", "松树" to "🌲", "竹" to "🎋", "水稻" to "🌾",
        "月亮" to "🌙", "太阳" to "☀️", "地球" to "🌍",
        "星" to "✨", "云" to "☁️", "彩虹" to "🌈", "雨" to "🌧️",
        "雪" to "❄️", "风" to "🌬️", "火山" to "🌋", "山" to "⛰️",
        "海洋" to "🌊", "河流" to "🏞️", "沙漠" to "🏜️",
        "中国" to "🇨🇳", "地图" to "🗺️", "地理" to "🧭",
        "足球" to "⚽", "篮球" to "🏀", "游泳" to "🏊", "音乐" to "🎵",
        "绘画" to "🎨", "汉字" to "🖌️", "诗" to "📜",
        "电脑" to "💻", "网络" to "🌐", "机器人" to "🤖", "电" to "💡",
        "交通" to "🚦", "火车" to "🚂", "汽车" to "🚗",
        "安全" to "🛟", "环保" to "♻️", "垃圾" to "🗑️",
        "数学" to "🧩", "法" to "⚖️", "历史" to "🏛️"
    )
    return specific.firstOrNull { haystack.contains(it.first) }?.second ?: when(question.domain) {
        "自然科学" -> "🔬"
        "地理" -> "🗺️"
        "传统文化", "历史文化" -> "🏮"
        "逻辑与数学" -> "🧠"
        "语文文学" -> "📚"
        "艺术体育" -> "🎨"
        "信息科技" -> "💻"
        "环境保护" -> "🌱"
        "安全与健康" -> "🩺"
        "社会与法治" -> "⚖️"
        else -> "🧭"
    }
}
