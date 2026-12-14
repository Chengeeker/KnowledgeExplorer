package com.game.knowledge

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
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
        !correct -> Recall(0,today)
        streak > 0 && day == today -> this
        else -> Recall((streak+1).coerceAtMost(2),today)
    }

    fun due(today:Long) = streak == 0 || (streak == 1 && day < today)
}

internal class LearningJournal(private val prefs: SharedPreferences) {
    private val recalls = mutableStateMapOf<String,Recall>()
    private var read by mutableStateOf(prefs.getStringSet("readCards",null).orEmpty().toSet())
    private var stars by mutableStateOf(prefs.getStringSet("savedCards",null).orEmpty().toSet())
    var last by mutableStateOf(prefs.getString("lastCard",null))
        private set

    init {
        prefs.all.forEach { (key,value) ->
            if (key.startsWith("recall:") && value is Long) {
                recalls[key.removePrefix("recall:")] = Recall((value%3L).toInt(),value/3L)
            }
        }
    }

    fun opened(id:String) {
        last = id
        val edit = prefs.edit().putString("lastCard",id)
        if(id !in read) {
            read = read+id
            edit.putStringSet("readCards",read)
        }
        edit.apply()
    }

    fun answer(id:String, correct:Boolean) {
        val today = LocalDate.now().toEpochDay()
        val state = (recalls[id] ?: Recall(0,today)).next(correct,today)
        recalls[id] = state
        prefs.edit().putLong("recall:$id",state.day*3L+state.streak).apply()
    }

    fun learned(id:String) = id in read || id in recalls
    fun saved(id:String) = id in stars
    fun mastered(id:String) = recalls[id]?.streak == 2
    fun missed(id:String) = recalls[id]?.streak == 0
    fun due(id:String, today:Long) = recalls[id]?.due(today) == true
    fun toggle(id:String) {
        stars = if (saved(id)) stars-id else stars+id
        prefs.edit().putStringSet("savedCards",stars).apply()
    }
}

internal val LocalJournal = staticCompositionLocalOf<LearningJournal?> { null }

@Composable
internal fun JournalScreen(pool:List<KnowledgeQuestion>, summary:String,
                           onBack:()->Unit, onOpen:(List<KnowledgeQuestion>,Boolean)->Unit) {
    val journal = LocalJournal.current ?: return
    val today = LocalDate.now().toEpochDay()
    val missed = pool.filter { journal.missed(it.id) }
    val due = pool.filter { journal.due(it.id,today) }
    val saved = pool.filter { journal.saved(it.id) }
    val last = pool.firstOrNull { it.id == journal.last }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        TopLine("我的探索",onBack)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Column(Modifier.widthIn(max=720.dp).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                StoryCard(Modifier.fillMaxWidth(),PaleMint) {
                    TitleLine(summary,"这里只显示当前范围内的记录。换年级后，原有记录仍会保留。")
                    PinyinText("已探索 ${pool.count { journal.learned(it.id) }} / ${pool.size} 题",
                        color=Ink,fontSize=21.sp,fontWeight=FontWeight.Bold)
                    PinyinText("在不同的两天连续答对，就会点亮掌握标记。",fontSize=14.sp,color=Ink)
                    pool.groupBy { it.domain }.toSortedMap().forEach { (domain,items) ->
                        val n=items.count { journal.mastered(it.id) }
                        Row(verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                            PinyinText(domain,color=Ink,fontSize=14.sp)
                            Box(Modifier.weight(1f).height(9.dp).clip(RoundedCornerShape(5.dp)).background(Color.White)) {
                                Box(Modifier.fillMaxHeight().fillMaxWidth(n.toFloat()/items.size).background(Sea))
                            }
                            PinyinText("已掌握 $n/${items.size}",fontSize=13.sp,color=Ink)
                        }
                    }
                }
                if(last!=null) KidPill("接着看 · ${last.question}",{
                    onOpen(listOf(last)+(pool-last).filter { it.topic==last.topic }.shuffled(),false)
                },Modifier.fillMaxWidth())
                StoryCard(Modifier.fillMaxWidth()) {
                    TitleLine("今日复习","答错或跳过的题可以马上重练，答对一次的题留到明天再试。")
                    LargeAction(if (due.isEmpty()) "今天没有待复习的题" else "复习一下（${due.size}）",
                        {onOpen(due.shuffled(),true)},Modifier.fillMaxWidth(),enabled=due.isNotEmpty())
                    if(missed.isNotEmpty()) KidPill("只练错题（${missed.size}）",
                        {onOpen(missed.shuffled(),true)},Modifier.fillMaxWidth())
                }
                StoryCard(Modifier.fillMaxWidth(),SoftBlue) {
                    TitleLine("收藏夹 · ${saved.size} 题",
                        if(saved.isEmpty()) "看完解析，点「收藏」就能把喜欢的题带回来。" else "点题目打开知识卡。")
                    if(saved.isNotEmpty()) {
                        KidPill("随机练习收藏题",{onOpen(saved.shuffled(),true)},Modifier.fillMaxWidth())
                        var limit by remember { mutableIntStateOf(10) }
                        saved.take(limit).forEach { q ->
                            KidLink(q.question,{onOpen(listOf(q),false)},Modifier.fillMaxWidth())
                        }
                        if (saved.size>limit) KidLink("查看更多",{limit+=10})
                    }
                }
            }
        }
    }
}
