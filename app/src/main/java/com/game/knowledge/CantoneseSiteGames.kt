package com.game.knowledge

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.TextButton
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import kotlin.random.Random

internal enum class CantoneseWebsiteGame(
    val title:String,
    val intro:String,
    val tint:Color
) {
    REPLY("对话小剧场","遇到不同情况，挑出合适的粤语短句。",Color(0xFFEEE8FF)),
    LISTEN("听一听","听提问，选回答。",Color(0xFFE0F1FF)),
    TASK("生活小任务","跟着目标，完成一段生活对话。",Color(0xFFFFE9D9)),
    TIME("听懂时间","听粤语报时，选出正确时间。",Color(0xFFFFF1D8))
}

// Save at each mistake and each completed step. Leaving a result screen starts the next
// group on return. Each dialogue region has its own cursor, including the first-try score.
private class PracticeCursor(private val prefs:SharedPreferences,private val key:String) {
    val seed=prefs.getInt("lessonSeed",0).takeIf {it!=0} ?: Random.nextInt(1,Int.MAX_VALUE).also {
        prefs.edit().putInt("lessonSeed",it).apply()
    }
    var batch by mutableIntStateOf(prefs.getInt("$key.batch",0).coerceAtLeast(0))
        private set
    var index by mutableIntStateOf(prefs.getInt("$key.index",0).coerceIn(0,2))
        private set
    var correct by mutableIntStateOf(prefs.getInt("$key.correct",0).coerceIn(0,index))
        private set
    private var missed=prefs.getBoolean("$key.missed",false)
    fun miss() {
        if(missed)return
        missed=true
        prefs.edit().putBoolean("$key.missed",true).apply()
    }
    fun next(current:Int,onCompleted:()->Unit) {
        if(index>=3 || index!=current)return
        if(!missed)correct++
        missed=false
        index++
        val done=index==3
        prefs.edit().putBoolean("$key.missed",false)
            .putInt("$key.batch",if(done)batch+1 else batch)
            .putInt("$key.index",if(done)0 else index)
            .putInt("$key.correct",if(done)0 else correct).apply()
        if(done)onCompleted()
    }
    fun again() {
        if(index!=3)return
        batch++
        index=0
        correct=0
    }
}

@Composable
private fun practicePreferences()=
    LocalContext.current.getSharedPreferences("cantonese_learning",Context.MODE_PRIVATE)

@Composable
private fun practiceCursor(key:String):PracticeCursor {
    val prefs=practicePreferences()
    return remember(key,prefs){PracticeCursor(prefs,"practice.$key")}
}

@Composable
internal fun CantoneseWebsiteChoiceGameScreen(
    mode:CantoneseWebsiteGame,
    slow:Boolean,
    voice:CantoneseSpeaker,
    onCompleted:()->Unit,
    tabletLandscape:Boolean=false
) {
    val feedback=LocalKidFeedback.current
    val prefs=practicePreferences()
    var replyRegion by remember(mode){mutableStateOf(
        cantoneseReplyRegions.firstOrNull { it==prefs.getString("replyRegion",null) }
            ?: cantoneseReplyRegions.first()
    )}
    val cursor=practiceCursor(if(mode==CantoneseWebsiteGame.REPLY)"reply.$replyRegion" else mode.name)
    val batch=cursor.batch
    val index=cursor.index
    val source=remember(mode,replyRegion) {
        CantoneseSiteGameBank.questions(mode).filter {
            mode!=CantoneseWebsiteGame.REPLY || it.region==replyRegion
        }
    }
    val round=remember(mode,batch,replyRegion,source) {
        cantoneseRound(source,batch,cursor.seed,
            ordered=mode==CantoneseWebsiteGame.TASK || mode==CantoneseWebsiteGame.REPLY)
    }
    var selected by remember(mode,batch,replyRegion,index){mutableStateOf<String?>(null)}
    var mistakes by remember(mode,batch,replyRegion,index){mutableIntStateOf(0)}
    var showText by remember(mode,batch,replyRegion,index){mutableStateOf(false)}
    var audioUnavailable by remember(mode,batch,replyRegion,index){mutableStateOf(false)}
    val current=round.getOrNull(index)
    LaunchedEffect(mode,current?.id,batch,replyRegion){voice.stop()}
    StoryCard(if(tabletLandscape)Modifier.fillMaxSize() else Modifier.fillMaxWidth(),mode.tint) {
        Column(Modifier.fillMaxWidth().then(if(tabletLandscape)
            Modifier.weight(1f).verticalScroll(rememberScrollState()) else Modifier),
            verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text("${mode.title} · ${mode.intro}",color=Ink,fontSize=21.sp,
                fontWeight=FontWeight.Black)
            if(mode==CantoneseWebsiteGame.REPLY) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                    cantoneseReplyRegions.forEach {region->
                        KidPill(if(region==replyRegion)"✓ $region" else region,{
                            if(region!=replyRegion) {
                                replyRegion=region
                                prefs.edit().putString("replyRegion",region).apply()
                            }
                        },color=if(region==replyRegion)Color(0xFFDDF5E5) else Color.White)
                    }
                }

            }
            Text("第 ${batch%(source.size/3)+1}/${source.size/3} 组",color=Sea,fontWeight=FontWeight.Bold)
            if(mode==CantoneseWebsiteGame.TASK)
                Text("任务目标：${round.first().goal}",
                    color=Ink,fontSize=16.sp,fontWeight=FontWeight.Bold)
            if(current==null) {
                Text("🌟 这一轮完成啦！",color=Ink,fontSize=22.sp,
                    fontWeight=FontWeight.Black)
                Text("第一次就答对了 ${cursor.correct} / ${round.size} 题。",
                    color=Ink,fontSize=16.sp)
            } else {
                Text(if(mode==CantoneseWebsiteGame.TASK)
                    "第 ${index+1}/${round.size} 次对话" else "第 ${index+1}/${round.size} 题",
                    color=Sea,fontWeight=FontWeight.Bold)
                if(mode==CantoneseWebsiteGame.REPLY || mode==CantoneseWebsiteGame.TASK ||
                    !voice.ready || audioUnavailable || showText || selected!=null)
                    Text(current.prompt,color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold)
                if(voice.ready) {
                    KidPill(if(mode==CantoneseWebsiteGame.REPLY) "🔊 听粤语题目"
                        else "🔊 播放粤语提示",{
                        voice.stop()
                        if(!voice.speakText(current.prompt,slow)) audioUnavailable=true
                    },Modifier.fillMaxWidth())
                } else {
                    Text("暂时没有可用的粤语语音；先看文字练习。",
                        color=Color(0xFF934A2D),fontSize=13.sp)
                }
                if(voice.ready && !showText && !audioUnavailable && selected==null &&
                    mode in listOf(CantoneseWebsiteGame.LISTEN,CantoneseWebsiteGame.TIME))
                    TextButton(onClick={showText=true}) { Text("看文字提示",color=Sea) }
                if(audioUnavailable)
                    Text("语音暂不可用，可继续阅读文字作答。",color=Color(0xFF934A2D),
                        fontSize=13.sp)
                val options=remember(current.id,batch) {current.displayOptions(cursor.seed,batch)}
                val canPreview=mode!=CantoneseWebsiteGame.TIME && voice.ready
                options.chunked(if(canPreview || mode==CantoneseWebsiteGame.REPLY)1 else 2).forEachIndexed {row,pair->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                        pair.forEachIndexed {column,option->
                            val letter='A'+row*pair.size+column
                            val won=selected==current.answerId
                            val chosen=selected==option.id
                            val shade=when {
                                won && option.id==current.answerId -> Color(0xFFB9E8BD)
                                chosen -> Color(0xFFFFDDD0)
                                else -> Color.White
                            }
                            Row(Modifier.weight(1f).heightIn(min=58.dp)
                                .clip(RoundedCornerShape(17.dp)).background(shade),
                                verticalAlignment=Alignment.CenterVertically) {
                                Text("$letter  ${option.text}",color=Ink,fontSize=16.sp,
                                    fontWeight=FontWeight.Bold,
                                    modifier=Modifier.weight(1f).heightIn(min=56.dp)
                                        .clickable(enabled=!won,role=Role.Button) {
                                            voice.stop()
                                            if(mode==CantoneseWebsiteGame.REPLY &&
                                                !voice.speakText(option.text,slow)) audioUnavailable=true
                                            selected=option.id
                                            if(option.id==current.answerId) feedback?.success()
                                            else {
                                                cursor.miss()
                                                mistakes++
                                                feedback?.error()
                                            }
                                        }.padding(12.dp))
                                if(canPreview)TextButton(onClick={
                                    if(!voice.speakText(option.text,slow))audioUnavailable=true
                                },modifier=Modifier.heightIn(min=48.dp)) {
                                    Text("试听 $letter",color=Sea,fontWeight=FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                if(selected!=null && mode==CantoneseWebsiteGame.TIME) {
                    val time=current.answerId.toInt()
                    val label=options.first {it.id==current.answerId}.text
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        PracticeClock(time,label)
                        Text("短针看小时，长针看分钟。\n长针每走一个大格就是 5 分钟。\n$label",
                            color=Ink,fontSize=15.sp,modifier=Modifier.weight(1f))
                    }
                }
                if(selected==current.answerId)
                    Text("✅ 答对啦！${current.explanation}",color=Ink,fontSize=15.sp)
                else if(mistakes>0)
                    Text("再想一想。${current.explanation}",color=Ink,fontSize=15.sp)
            }
        }
        if(current==null) {
            LargeAction("🔁 再玩一轮",{
                voice.stop();cursor.again()
            },Modifier.fillMaxWidth())
        } else if(selected==current.answerId) {
            LargeAction(if(index==round.lastIndex)"🏅 完成这一轮" else "➡ 下一题",{
                voice.stop()
                cursor.next(index,onCompleted)
            },Modifier.fillMaxWidth())
        }
    }
}

@Composable
internal fun CantoneseSentenceGameScreen(
    slow:Boolean,
    voice:CantoneseSpeaker,
    onCompleted:()->Unit,
    tabletLandscape:Boolean=false
) {
    val feedback=LocalKidFeedback.current
    val cursor=practiceCursor("sentences")
    val batch=cursor.batch
    val index=cursor.index
    val round=remember(batch){cantoneseRound(CantoneseSiteGameBank.sentences,batch,cursor.seed)}
    var selected by remember(batch,index){mutableStateOf(emptyList<Int>())}
    var checked by remember(batch,index){mutableStateOf<Boolean?>(null)}
    val current=round.getOrNull(index)
    var revealSentence by remember(current?.id,batch){mutableStateOf(false)}
    val tileOrder=remember(current?.id,batch){current?.pieces?.indices?.shuffled(Random(cursor.seed+batch+index)).orEmpty()}
    LaunchedEffect(current?.id,batch){voice.stop()}
    StoryCard(if(tabletLandscape)Modifier.fillMaxSize() else Modifier.fillMaxWidth(),Color(0xFFE4F6EC)) {
        Column(Modifier.fillMaxWidth().then(if(tabletLandscape)
            Modifier.weight(1f).verticalScroll(rememberScrollState()) else Modifier),
            verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text("句子拼拼乐 · 第 ${batch%(CantoneseSiteGameBank.sentences.size/3)+1}/${CantoneseSiteGameBank.sentences.size/3} 组",color=Ink,fontSize=21.sp,
                fontWeight=FontWeight.Black)
            if(current==null) {
                Text("🌟 这一轮完成啦！",color=Ink,fontSize=22.sp,fontWeight=FontWeight.Black)
                Text("第一次就拼对了 ${cursor.correct} / ${round.size} 题。",color=Ink,fontSize=16.sp)
            } else {
                Text("第 ${index+1}/${round.size} 题",color=Sea,fontWeight=FontWeight.Bold)
                Text("按示范句的顺序点选下面的词块。",color=Ink,fontSize=16.sp)
                if(voice.ready)
                    KidPill("🔊 听示范句",{
                        if(!voice.speakText(current.answer,slow)) {
                            revealSentence=true
                            feedback?.error()
                        }
                    },Modifier.fillMaxWidth())
                else Text("粤语语音暂不可用，先看目标句：${current.answer}",
                    color=Color(0xFF934A2D),fontSize=14.sp)
                if(voice.ready && !revealSentence && checked!=true)
                    TextButton(onClick={revealSentence=true}) { Text("看示范句",color=Sea) }
                if(revealSentence)
                    Text("示范句：${current.answer}",color=Color(0xFF934A2D),fontSize=14.sp)
                Text("已选词块（点一下可放回）：",color=Ink,fontSize=14.sp,
                    fontWeight=FontWeight.Bold)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                    selected.forEach {pieceIndex->
                        KidPill(current.pieces[pieceIndex],{
                            if(checked!=true){selected=selected.filterNot {it==pieceIndex};checked=null}
                        })
                    }
                }
                Text("可选词块：",color=Ink,fontSize=14.sp,fontWeight=FontWeight.Bold)
                tileOrder.filterNot(selected::contains).chunked(3).forEach {row->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                        row.forEach {pieceIndex->
                            KidPill(current.pieces[pieceIndex],{
                                selected=selected+pieceIndex;checked=null
                            },Modifier.weight(1f))
                        }
                        repeat(3-row.size){Spacer(Modifier.weight(1f))}
                    }
                }
                when(checked) {
                    true -> Text("✅ 拼对啦！${current.answer}\n${current.explanation}",color=Ink,fontSize=15.sp,
                        fontWeight=FontWeight.Bold)
                    false -> Text("再试试。${current.explanation}\n点已选词块可以放回。",
                        color=Color(0xFF934A2D),fontSize=14.sp)
                    null -> Unit
                }
            }
        }
        if(current==null) {
            LargeAction("🔁 再拼一轮",{cursor.again()},Modifier.fillMaxWidth())
        } else if(checked==true) {
            LargeAction(if(index==round.lastIndex)"🏅 完成这一轮" else "➡ 下一题",{
                voice.stop()
                cursor.next(index,onCompleted)
            },Modifier.fillMaxWidth())
        } else {
            LargeAction("检查句子",{
                if(selected.size==current.pieces.size) {
                    val answer=selected.joinToString(""){current.pieces[it]}
                    checked=answer==current.answer
                    if(checked==true) {
                        feedback?.success()
                    } else {
                        cursor.miss();feedback?.error()
                    }
                }
            },Modifier.fillMaxWidth(),enabled=selected.size==current.pieces.size)
        }
    }
}

@Composable
internal fun CantonesePriceGameScreen(
    slow:Boolean,
    voice:CantoneseSpeaker,
    onCompleted:()->Unit,
    tabletLandscape:Boolean=false
) {
    val feedback=LocalKidFeedback.current
    val cursor=practiceCursor("prices")
    val batch=cursor.batch
    val index=cursor.index
    val round=remember(batch){cantoneseRound(CantoneseSiteGameBank.prices,batch,cursor.seed)}
    var showText by remember(batch,index){mutableStateOf(false)}
    var amount by remember(batch,index){mutableStateOf("")}
    var message by remember(batch,index){mutableStateOf<String?>(null)}
    val current=round.getOrNull(index)
    LaunchedEffect(current?.id,batch){voice.stop()}
    StoryCard(if(tabletLandscape)Modifier.fillMaxSize() else Modifier.fillMaxWidth(),Color(0xFFE5F8EC)) {
        Column(Modifier.fillMaxWidth().then(if(tabletLandscape)
            Modifier.weight(1f).verticalScroll(rememberScrollState()) else Modifier),
            verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text("听听多少钱 · 第 ${batch%(CantoneseSiteGameBank.prices.size/3)+1}/${CantoneseSiteGameBank.prices.size/3} 组",color=Ink,fontSize=21.sp,
                fontWeight=FontWeight.Black)
            if(current==null) {
                Text("🌟 这一轮完成啦！",color=Ink,fontSize=22.sp,fontWeight=FontWeight.Black)
                Text("第一次就答对了 ${cursor.correct} / ${round.size} 题。",color=Ink,fontSize=16.sp)
            } else {
                Text("第 ${index+1}/${round.size} 题",color=Sea,fontWeight=FontWeight.Bold)
                Text("听清楚价格后，输入金额（例如 23 或 23.50）。",
                    color=Ink,fontSize=16.sp)
                if(voice.ready) {
                    KidPill("🔊 播放价格",{
                        if(!voice.speakText(current.prompt,slow)) {
                            showText=true
                        }
                    },Modifier.fillMaxWidth())
                } else {
                    Text("粤语语音暂不可用，先看文字练习：${current.prompt}",
                        color=Color(0xFF934A2D),fontSize=14.sp)
                }
                if(voice.ready) {
                    if(showText || message?.startsWith("✅")==true)Text(current.prompt,color=Ink,fontSize=16.sp)
                    else TextButton(onClick={showText=true}) { Text("看文字提示",color=Sea) }
                }
                OutlinedTextField(value=amount,readOnly=message?.startsWith("✅")==true,onValueChange={value->
                    if(value.length<=10 && value.matches(Regex("[0-9]*([.,][0-9]{0,2})?")))
                        amount=value
                    message=null
                },modifier=Modifier.fillMaxWidth(),singleLine=true,
                    label={Text("金额")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
                if(message?.startsWith("✅")==true) {
                    val price=current.amountMinorUnits
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                        listOf("元（蚊）" to price/100,"角（毫）" to price/10%10,"分" to price%10)
                            .forEach { (unit,digit)->
                                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                                    Text(unit,color=Ink,fontSize=14.sp)
                                    Text(digit.toString(),color=Sea,fontSize=23.sp,fontWeight=FontWeight.Bold)
                                }
                            }
                    }
                }
                message?.let {Text(it,color=if(it.startsWith("✅"))Sea else Color(0xFF934A2D),
                    fontSize=14.sp,fontWeight=FontWeight.Bold)}
            }
        }
        if(current==null) {
            LargeAction("🔁 再听一轮",{cursor.again()},Modifier.fillMaxWidth())
        } else if(message?.startsWith("✅")==true) {
            LargeAction(if(index==round.lastIndex)"🏅 完成这一轮" else "➡ 下一题",{
                voice.stop()
                cursor.next(index,onCompleted)
            },Modifier.fillMaxWidth())
        } else {
            LargeAction("核对金额",{
                val entered=amountToMinorUnits(amount)
                when {
                    entered==null -> message="请输入有效金额，例如 23 或 23.50。"
                    entered==current.amountMinorUnits -> {
                        message="✅ 答对啦！价格是 ${formatAmount(entered)} 元。\n${current.explanation}"
                        feedback?.success()
                    }
                    else -> {
                        cursor.miss()
                        message="再试试。${current.explanation}"
                        feedback?.error()
                    }
                }
            },Modifier.fillMaxWidth(),enabled=amount.isNotBlank())
        }
    }
}

@Composable
internal fun PracticeClock(minutes:Int,label:String) {
    val paint=remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color=Ink.toArgb()
            textAlign=android.graphics.Paint.Align.CENTER
            isFakeBoldText=true
        }
    }
    Canvas(Modifier.size(118.dp).semantics {contentDescription="钟面显示 $label"}) {
        val radius=size.minDimension/2
        fun point(turn:Double,length:Float):Offset {
            val angle=turn*2*Math.PI
            return center+Offset(kotlin.math.sin(angle).toFloat(),-kotlin.math.cos(angle).toFloat())*(radius*length)
        }
        drawCircle(Sea,radius)
        drawCircle(Color.White,radius*0.96f)
        paint.textSize=radius*0.23f
        for(mark in 1..12) {
            val position=point(mark/12.0,0.77f)
            drawContext.canvas.nativeCanvas.drawText(mark.toString(),position.x,
                position.y-(paint.ascent()+paint.descent())/2,paint)
        }
        drawLine(Ink,center,point(minutes/720.0,0.42f),radius*0.085f,cap=StrokeCap.Round)
        drawLine(Sea,center,point(minutes/60.0,0.64f),radius*0.045f,cap=StrokeCap.Round)
        drawCircle(Ink,radius*0.065f)
    }
}

internal fun amountToMinorUnits(value:String):Long? {
    val normalized=value.trim().replace(',','.')
    if(!normalized.matches(Regex("[0-9]+(\\.[0-9]{1,2})?")))return null
    return runCatching {BigDecimal(normalized).movePointRight(2).longValueExact()}.getOrNull()
}
