package com.game.knowledge

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/** Only mounted once the solution is visible. Text and narration remain self-contained. */
@Composable
internal fun LessonExplanation(q:KnowledgeQuestion) {
    val journal = LocalJournal.current
    if (q.extension) PinyinText("课外拓展 · 了解一下就好",color=Ink,fontSize=14.sp)
    PinyinText(q.explanation,fontSize=17.sp,color=Ink,lineHeight=26.sp)
    if (q.diagram.isNotBlank()) {
        val fields = remember(q.diagram) { q.diagram.split(':') }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SoftBlue).padding(12.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
            if (fields.first()=="path") {
                PinyinText(fields.drop(1).joinToString("  →  "),fontWeight=FontWeight.Bold,color=Ink,fontSize=17.sp)
            } else {
                val values = fields.drop(1).mapNotNull { it.toIntOrNull() }
                if (values.size >= 2) NumberPicture(fields.first(),values)
            }
        }
    }
    if (journal!=null) {
        val feedback = LocalKidFeedback.current
        KidLink(if(journal.saved(q.id)) "★ 已收藏 · 点此取消" else "☆ 收藏这张知识卡",
            {
                feedback?.cue(KnowledgeCue.BOOKMARK)
                journal.toggle(q.id)
            },Modifier.heightIn(min=48.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NumberPicture(type:String, values:List<Int>) {
    val a=values[0]
    val b=values[1]
    when (type) {
        "clock" -> FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            values.forEachIndexed { index, value ->
                val time=String.format(Locale.ROOT,"%02d:%02d",value/60,value%60)
                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    PracticeClock(value,time)
                    PinyinText((if(index==0) "开始 " else "结束 ")+time,color=Ink,fontSize=14.sp)
                }
            }
        }
        "steps" -> PinyinText(values.joinToString(" → "),fontSize=18.sp,color=Ink,fontWeight=FontWeight.Bold)
        "chart" -> {
            val n=values.maxOrNull() ?: 1
            values.forEachIndexed { index,value ->
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    PinyinText("第${index+1}天",color=Ink,fontSize=13.sp)
                    Box(Modifier.weight(1f)) {
                        Box(Modifier.fillMaxWidth(value.toFloat()/n).height(14.dp).background(Sea))
                    }
                    PinyinText(value.toString(),color=Ink,fontSize=14.sp)
                }
            }
        }
        "fraction","bar" -> {
            val caption=if(type=="fraction") "平均分成 $b 份，涂色 $a 份" else "剩下 $a 份，拿走 $b 份"
            val parts=if(type=="fraction") b else a+b
            Canvas(Modifier.fillMaxWidth().height(36.dp).semantics{ contentDescription=caption }) {
                val w=size.width/parts
                for(i in 0 until parts) {
                    drawRect(if(i<a) Sea else Color.White,Offset(i*w,0f),
                        androidx.compose.ui.geometry.Size(w*.92f,size.height))
                }
            }
            PinyinText(caption,color=Ink,fontSize=14.sp)
        }
        "dots","grid" -> {
            val grid=type=="grid"
            val cols=if(grid) a else maxOf(a,b)
            val rows=if(grid) b else 2
            val caption=if(grid) "每行 $a 个，共 $b 行" else "上面 $a 个，下面 $b 个"
            Canvas(Modifier.fillMaxWidth().height((rows*20).dp).semantics{contentDescription=caption}) {
                val step=minOf(size.width/cols,size.height/rows)
                val left=(size.width-(cols-1)*step)/2
                for(y in 0 until rows) {
                    val n=if(grid || y==0) a else b
                    for(x in 0 until n)
                        drawCircle(if(y%2==0) Ink else Sea,step*.36f,
                            Offset(left+x*step, (y+.5f)*step))
                }
            }
            PinyinText(caption,color=Ink,fontSize=14.sp)
        }
    }
}

@Composable
internal fun RoundReview(questions:List<KnowledgeQuestion>) {
    var show by remember {mutableStateOf(false)}
    KidPill("查看本轮解析",{show=true},Modifier.fillMaxWidth())
    if (show) KnowledgeDialog(onDismissRequest={show=false}) {
        StoryCard(Modifier.fillMaxWidth().fillMaxHeight(.9f)) {
            TopLine("本轮解析",{show=false})
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(10.dp)) {
                questions.forEachIndexed { i,q ->
                    PinyinText("${i+1}. ${q.question}",color=Ink,fontSize=17.sp,fontWeight=FontWeight.Bold)
                    PinyinText("答案 · ${q.answer}",color=Ink,fontSize=16.sp,fontWeight=FontWeight.Bold)
                    LessonExplanation(q)
                }
            }
        }
    }
}
