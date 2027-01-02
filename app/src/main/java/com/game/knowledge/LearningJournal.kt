package com.game.knowledge

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

/** Dates are local calendar days. Repeating a card within one day never counts twice. */
internal data class Recall(val streak: Int, val day: Long) {
    fun next(correct: Boolean, today: Long) = when {
        !correct -> Recall(0, today)
        streak > 0 && day == today -> this
        else -> Recall((streak + 1).coerceAtMost(2), today)
    }

    fun due(today: Long) = streak == 0 || (streak == 1 && day < today)
}

internal class LearningJournal(
    private val prefs: SharedPreferences,
    val statsStore: LearningStatsStore? = null,
    val dailyGoal: DailyGoalTracker? = null
) {
    private val recalls = mutableStateMapOf<String, Recall>()
    private var read by mutableStateOf(prefs.getStringSet("readCards", null).orEmpty().toSet())
    private var stars by mutableStateOf(prefs.getStringSet("savedCards", null).orEmpty().toSet())
    var last by mutableStateOf(prefs.getString("lastCard", null))
        private set

    init {
        prefs.all.forEach { (key, value) ->
            if (key.startsWith("recall:") && value is Long) {
                recalls[key.removePrefix("recall:")] = Recall((value % 3L).toInt(), value / 3L)
            }
        }
    }

    fun opened(id: String) {
        last = id
        val edit = prefs.edit().putString("lastCard", id)
        if (id !in read) {
            read = read + id
            edit.putStringSet("readCards", read)
        }
        edit.apply()
        dailyGoal?.recordActivity()
    }

    fun answer(id: String, correct: Boolean, domain: String = "") {
        val today = LocalDate.now().toEpochDay()
        val state = (recalls[id] ?: Recall(0, today)).next(correct, today)
        recalls[id] = state
        prefs.edit().putLong("recall:$id", state.day * 3L + state.streak).apply()
        if (domain.isNotBlank()) statsStore?.recordAttempt(domain, correct)
        dailyGoal?.recordActivity(today)
    }

    fun learned(id: String) = id in read || id in recalls
    fun saved(id: String) = id in stars
    fun mastered(id: String) = recalls[id]?.streak == 2
    fun missed(id: String) = recalls[id]?.streak == 0
    fun due(id: String, today: Long) = recalls[id]?.due(today) == true
    fun toggle(id: String) {
        stars = if (saved(id)) stars - id else stars + id
        prefs.edit().putStringSet("savedCards", stars).apply()
    }
}

internal val LocalJournal = staticCompositionLocalOf<LearningJournal?> { null }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun JournalScreen(
    pool: List<KnowledgeQuestion>,
    summary: String,
    fullBank: List<KnowledgeQuestion> = pool,
    onBack: () -> Unit,
    onOpen: (List<KnowledgeQuestion>, Boolean) -> Unit
) {
    val journal = LocalJournal.current ?: return
    val feedback = LocalKidFeedback.current
    val today = LocalDate.now().toEpochDay()
    val missed = pool.filter { journal.missed(it.id) }
    val due = pool.filter { journal.due(it.id, today) }
    val saved = pool.filter { journal.saved(it.id) }
    val last = pool.firstOrNull { it.id == journal.last }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var statsVersion by remember { mutableIntStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TopLine("我的探索", onBack)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("复习与收藏", "勋章与统计", "百科搜索").forEachIndexed { idx, label ->
                SelectPill(label, tab == idx) { tab = idx }
            }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.widthIn(max = 760.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (tab) {
                    0 -> {
                        StoryCard(Modifier.fillMaxWidth(), PaleMint) {
                            TitleLine(summary, "这里只显示当前范围内的记录。换年级后，原有记录仍会保留。")
                            PinyinText(
                                "已探索 ${pool.count { journal.learned(it.id) }} / ${pool.size} 题",
                                color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Bold
                            )
                            PinyinText("在不同的两天连续答对，就会点亮掌握标记。", fontSize = 14.sp, color = Ink)
                            pool.groupBy { it.domain }.toSortedMap().forEach { (domain, items) ->
                                val n = items.count { journal.mastered(it.id) }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PinyinText(domain, color = Ink, fontSize = 14.sp)
                                    Box(Modifier.weight(1f).height(9.dp).clip(RoundedCornerShape(5.dp)).background(Color.White)) {
                                        Box(Modifier.fillMaxHeight().fillMaxWidth(n.toFloat() / items.size).background(Sea))
                                    }
                                    PinyinText("已掌握 $n/${items.size}", fontSize = 13.sp, color = Ink)
                                }
                            }
                        }
                        if (last != null) {
                            KidPill("接着看 · ${last.question}", {
                                onOpen(listOf(last) + (pool - last).filter { it.topic == last.topic }.shuffled(), false)
                            }, Modifier.fillMaxWidth())
                        }
                        StoryCard(Modifier.fillMaxWidth()) {
                            TitleLine("今日复习", "答错或跳过的题可以马上重练，答对一次的题留到明天再试。")
                            LargeAction(
                                if (due.isEmpty()) "今天没有待复习的题" else "复习一下（${due.size}）",
                                { onOpen(due.shuffled(), true) },
                                Modifier.fillMaxWidth(),
                                enabled = due.isNotEmpty()
                            )
                            if (missed.isNotEmpty()) {
                                KidPill("只练错题（${missed.size}）", { onOpen(missed.shuffled(), true) }, Modifier.fillMaxWidth())
                            }
                        }
                        StoryCard(Modifier.fillMaxWidth(), SoftBlue) {
                            TitleLine(
                                "收藏夹 · ${saved.size} 题",
                                if (saved.isEmpty()) "看完解析，点「收藏」就能把喜欢的题带回来。" else "点题目打开知识卡。"
                            )
                            if (saved.isNotEmpty()) {
                                KidPill("随机练习收藏题", { onOpen(saved.shuffled(), true) }, Modifier.fillMaxWidth())
                                var limit by remember { mutableIntStateOf(10) }
                                saved.take(limit).forEach { q ->
                                    KidLink(q.question, { onOpen(listOf(q), false) }, Modifier.fillMaxWidth())
                                }
                                if (saved.size > limit) KidLink("查看更多", { limit += 10 })
                            }
                        }
                    }
                    1 -> {
                        val badges = remember(fullBank, pool) { ExplorerBadges.compute(fullBank, journal) }
                        val totalMastered = badges.sumOf { it.mastered }
                        val totalExplored = badges.sumOf { it.explored }
                        val rank = ExplorerBadges.rankTitle(totalMastered, totalExplored)
                        StoryCard(Modifier.fillMaxWidth(), Color(0xFFFFF4DF)) {
                            TitleLine(rank, "累计探索 $totalExplored 题 · 已掌握 $totalMastered 题")
                            badges.chunked(2).forEach { pair ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pair.forEach { badge ->
                                        Column(
                                            Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                                .background(Color.White.copy(alpha = 0.85f))
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            PinyinText("${badge.tier.icon} ${badge.domain}", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Black)
                                            PinyinText("${badge.tier.label} · 掌握 ${badge.mastered}/${badge.total}", color = Sea, fontSize = 12.sp)
                                        }
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        val store = journal.statsStore
                        if (store != null) {
                            @Suppress("UNUSED_EXPRESSION")
                            statsVersion
                            val snapshot = store.snapshot()
                            StoryCard(Modifier.fillMaxWidth(), SoftBlue) {
                                TitleLine("📈 答题统计（仅本机）", "可随时关闭统计或清空记录，不影响收藏和徽章。")
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.8f))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PinyinText("记录练习统计", Modifier.weight(1f), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    Switch(
                                        checked = store.enabled,
                                        onCheckedChange = {
                                            feedback?.tap()
                                            store.setRecordingEnabled(it)
                                            statsVersion++
                                        },
                                        colors = SwitchDefaults.colors(checkedTrackColor = Ink, checkedThumbColor = Color.White)
                                    )
                                }
                                PinyinText(
                                    "累计作答 ${store.totalAttempts()} 题 · 正确率 ${store.overallAccuracyPercent()}% · 完成 ${store.totalRounds} 轮",
                                    color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold
                                )
                                snapshot.toSortedMap().forEach { (domain, stat) ->
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        PinyinText(domain, color = Ink, fontSize = 13.sp)
                                        Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color.White)) {
                                            Box(Modifier.fillMaxHeight().fillMaxWidth(stat.accuracyPercent / 100f).background(Sea))
                                        }
                                        PinyinText("${stat.accuracyPercent}%（${stat.attempts}）", color = Ink, fontSize = 12.sp)
                                    }
                                }
                                KidLink("清空统计记录", { confirmClear = true })
                            }
                        }
                    }
                    else -> {
                        var query by rememberSaveable { mutableStateOf("") }
                        var domainFilter by rememberSaveable { mutableStateOf("全部") }
                        val domains = remember(fullBank) { listOf("全部") + fullBank.map { it.domain }.distinct().sorted() }
                        val matches = remember(fullBank, query, domainFilter) {
                            val trimmed = query.trim()
                            fullBank.filter { q ->
                                (domainFilter == "全部" || q.domain == domainFilter) &&
                                    (trimmed.isEmpty() || q.question.contains(trimmed, true) ||
                                        q.topic.contains(trimmed, true) || q.answer.contains(trimmed, true))
                            }
                        }
                        var limit by remember(query, domainFilter) { mutableIntStateOf(15) }
                        StoryCard(Modifier.fillMaxWidth(), Color.White) {
                            TitleLine("🔍 离线百科搜索", "输入关键词翻阅 ${fullBank.size} 张知识卡，点击即可打开。")
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                placeholder = { PinyinText("搜动物、古诗、星球、城市…", color = Ink.copy(alpha = 0.5f)) }
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                domains.forEach { d ->
                                    SelectPill(d, domainFilter == d) { domainFilter = d }
                                }
                            }
                            PinyinText("找到 ${matches.size} 张知识卡", color = Sea, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            matches.take(limit).forEach { q ->
                                KidLink(
                                    "${q.grade}年级 · ${q.topic}：${q.question}",
                                    { onOpen(listOf(q), false) },
                                    Modifier.fillMaxWidth()
                                )
                            }
                            if (matches.size > limit) {
                                KidLink("查看更多（剩余 ${matches.size - limit} 张）", { limit += 15 })
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmClear) {
        KnowledgeDialog(onDismissRequest = { confirmClear = false }) {
            StoryCard(Modifier.fillMaxWidth(), PaleMint) {
                PinyinText("确认清空答题统计？", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Ink)
                PinyinText("清空后统计曲线和正确率将归零，收藏与徽章进度不受影响。", color = Ink, fontSize = 14.sp)
                LargeAction("取消", { confirmClear = false }, Modifier.fillMaxWidth(), Sea)
                KidPill("确认清空", {
                    journal.statsStore?.clearAll()
                    statsVersion++
                    confirmClear = false
                }, Modifier.fillMaxWidth(), color = Color(0xFFFFDBCA))
            }
        }
    }
}
