package com.game.knowledge

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.FlowRow

/** All modes read the same saved question scope; no mode-specific setup screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnowledgeSettings(
    all: List<KnowledgeQuestion>, filter: QuestionFilter, count: Int,
    withAi: Boolean, duelMode: String, aiLevel: Int,
    autoRead: Boolean, haptics: Boolean, pcmVoice:Boolean,showPinyin:Boolean,
    musicEnabled: Boolean, musicVolume: Int, soundEffects: Boolean,
    voiceReady: Boolean, voiceStatus: String,
    onFilter: (QuestionFilter) -> Unit, onCount: (Int) -> Unit,
    onWithAi: (Boolean) -> Unit, onDuelMode: (String) -> Unit, onAiLevel: (Int) -> Unit,
    onShowPinyin:(Boolean)->Unit,
    onAutoRead: (Boolean) -> Unit, onHaptics: (Boolean) -> Unit,
    onPcmVoice:(Boolean)->Unit,
    onMusicEnabled:(Boolean)->Unit,onMusicVolume:(Int)->Unit,onSoundEffects:(Boolean)->Unit,
    onVoicePreview: () -> Unit, onBack: () -> Unit
) {
    val feedback = LocalKidFeedback.current
    val available = remember(all,filter) { KnowledgeBank.matching(all, filter).size }
    AdaptiveMenuBox { maxWidth, maxHeight ->
        val wide = maxWidth >= 740.dp && maxWidth > maxHeight
        Column(Modifier.fillMaxSize().padding(horizontal=if(wide) 23.dp else 15.dp,vertical=13.dp)) {
            TopLine("⚙️ 探险设置",onBack)
            Spacer(Modifier.height(10.dp))
            if (wide) {
                Row(Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1.1f).verticalScroll(rememberScrollState())) {
                        QuestionSettings(all,filter,count,available,onFilter,onCount)
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        DuelSettings(withAi,duelMode,aiLevel,onWithAi,onDuelMode,onAiLevel)
                        Spacer(Modifier.height(12.dp))
                        InteractionSettings(autoRead,haptics,pcmVoice,showPinyin,musicEnabled,musicVolume,soundEffects,
                            voiceReady,voiceStatus,onAutoRead,onHaptics,onPcmVoice,onShowPinyin,
                            onMusicEnabled,onMusicVolume,onSoundEffects,onVoicePreview)
                        Spacer(Modifier.height(12.dp))
                        GameAppInfo { feedback?.tap() }
                    }
                }
            } else {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    QuestionSettings(all,filter,count,available,onFilter,onCount)
                    DuelSettings(withAi,duelMode,aiLevel,onWithAi,onDuelMode,onAiLevel)
                    InteractionSettings(autoRead,haptics,pcmVoice,showPinyin,musicEnabled,musicVolume,soundEffects,
                        voiceReady,voiceStatus,onAutoRead,onHaptics,onPcmVoice,onShowPinyin,
                        onMusicEnabled,onMusicVolume,onSoundEffects,onVoicePreview)
                    GameAppInfo { feedback?.tap() }
                }
            }
            Spacer(Modifier.height(10.dp))
            LargeAction("完成 · 每轮${minOf(count,available)}题",onBack,Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionSettings(
    all:List<KnowledgeQuestion>,filter:QuestionFilter,count:Int,available:Int,
    onFilter:(QuestionFilter)->Unit,onCount:(Int)->Unit
) {
    val gradePool = remember(all,filter.grade) {
        all.filter { filter.grade == -1 || it.grade == filter.grade }
    }
    val pool = remember(gradePool,filter.includeExtension) {
        gradePool.filter { filter.includeExtension || !it.extension }
    }
    val subjects = remember(pool) { pool.groupingBy { it.domain }.eachCount().toSortedMap() }
    val topics = remember(pool,filter.domain) {
        pool.filter { it.domain == filter.domain }.groupingBy { it.topic }.eachCount().toSortedMap()
    }
    val topicPanel = remember { BringIntoViewRequester() }
    var revealTopics by remember { mutableStateOf(false) }
    StoryCard(Modifier.fillMaxWidth(),PaleMint) {
        TitleLine("学习年级","课堂、闯关和对决只出所选年级的题。")
        FlowRow(horizontalArrangement=Arrangement.spacedBy(7.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            ((1..6).toList()+(-1)).forEach { grade ->
                ScopeChoice(if (grade == -1) "小学全年级" else "${grade}年级", filter.grade == grade) {
                    if (grade != filter.grade) onFilter(QuestionFilter(grade))
                }
            }
        }
        if (gradePool.any { it.extension }) {
            val feedback=LocalKidFeedback.current
            SettingToggle("加入拓展题","少量课外见闻，关闭后只练基础题。",filter.includeExtension) {
                feedback?.tap()
                onFilter(filter.copy(includeExtension=it))
            }
        }
        TitleLine("知识领域","选定领域后，还可以挑选主题。")
        FlowRow(horizontalArrangement=Arrangement.spacedBy(7.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            ScopeChoice("全部（${pool.size}）",filter.domain=="全部") {
                onFilter(filter.copy(domain="全部",topic="全部"))
            }
            subjects.forEach { (name, size) ->
                ScopeChoice("$name（$size）",filter.domain==name) {
                    if (name != filter.domain) {
                        revealTopics = true
                        onFilter(filter.copy(domain=name,topic="全部"))
                    }
                }
            }
        }
        if (topics.size > 1) {
            Column(Modifier.fillMaxWidth().bringIntoViewRequester(topicPanel).padding(bottom=4.dp),
                verticalArrangement=Arrangement.spacedBy(6.dp)) {
                TitleLine("${filter.domain} · 细分主题")
                FlowRow(horizontalArrangement=Arrangement.spacedBy(7.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    ScopeChoice("全部",filter.topic=="全部") { onFilter(filter.copy(topic="全部")) }
                    topics.forEach { (name,size) ->
                        ScopeChoice("$name（$size）",filter.topic==name) { onFilter(filter.copy(topic=name)) }
                    }
                }
            }
        }
        LaunchedEffect(filter.domain) {
            if (revealTopics && topics.size>1) {
                withFrameNanos { }
                topicPanel.bringIntoView()
            }
            revealTopics = false
        }
        TitleLine("每轮题数")
        FlowRow(horizontalArrangement=Arrangement.spacedBy(7.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            listOf(5,10,20,30).forEach { n ->
                ScopeChoice("${n}题",count==n) {onCount(n)}
            }
        }
        PinyinText(if (available < count) "这个范围共有 ${available} 题，本轮全部练习，不重复、不跨年级。"
            else "共 ${available} 题，每轮抽 ${count} 题，优先出没见过的题。",
            color=Ink,fontSize=14.sp,fontWeight=FontWeight.Bold)
        if (filter.domain!="全部" || filter.includeExtension)
            KidLink("恢复当前年级范围的基础题",{ onFilter(QuestionFilter(filter.grade)) })
        val previewPool = remember(pool, filter.domain, filter.topic) {
            KnowledgeBank.matching(pool, filter)
        }
        if (previewPool.isNotEmpty()) {
            var showPreview by remember { mutableStateOf(false) }
            var sampleOffset by remember(previewPool) { mutableIntStateOf(0) }
            val sample = previewPool[sampleOffset % previewPool.size]
            KidLink(if (showPreview) "▾ 收起例题预览" else "▸ 👀 预览一道例题", {
                showPreview = !showPreview
            })
            if (showPreview) {
                StoryCard(Modifier.fillMaxWidth(), Color.White) {
                    PinyinText("${sample.grade}年级 · ${sample.domain} · ${sample.topic}",
                        color = Sea, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    PinyinText(sample.question, color = Ink, fontSize = 15.sp,
                        fontWeight = FontWeight.Black, lineHeight = 22.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        sample.options.forEachIndexed { idx, opt ->
                            PinyinText("${'A' + idx}. $opt", color = Ink.copy(alpha = .85f), fontSize = 13.sp)
                        }
                    }
                    if (previewPool.size > 1) {
                        KidLink("↻ 换一道", { sampleOffset = (sampleOffset + 1) % previewPool.size })
                    }
                }
            }
        }
    }
}

@Composable
private fun ScopeChoice(label:String, selected:Boolean, onClick:()->Unit) {
    val feedback = LocalKidFeedback.current
    FilterChip(selected=selected,onClick={feedback?.tap();onClick()},
        modifier=Modifier.heightIn(min=48.dp),
        colors=FilterChipDefaults.filterChipColors(containerColor=Color.White,selectedContainerColor=Yellow),
        label={ PinyinText(if(selected) "✓ $label" else label,color=Ink,fontSize=14.sp,
            fontWeight=if(selected) FontWeight.Bold else FontWeight.Medium) })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DuelSettings(
    withAi:Boolean,duelMode:String,aiLevel:Int,
    onWithAi:(Boolean)->Unit,onDuelMode:(String)->Unit,onAiLevel:(Int)->Unit
) {
    StoryCard(Modifier.fillMaxWidth(),SoftBlue) {
        TitleLine("⚔️ 对决专属设置","只影响「知识对决」，不会改变科普与闯关。")
        TitleLine("🎮 对手")
        FlowRow(horizontalArrangement=Arrangement.spacedBy(7.dp)) {
            SelectPill("👫 双人同屏",!withAi) {onWithAi(false)}
            SelectPill("🤖 与 AI 对战",withAi) {onWithAi(true)}
        }
        TitleLine("🏁 比赛规则")
        FlowRow(horizontalArrangement=Arrangement.spacedBy(7.dp)) {
            listOf("速度优先","正确率优先").forEach { mode ->
                SelectPill(mode,duelMode==mode) {onDuelMode(mode)}
            }
        }
        PinyinText(if(duelMode=="速度优先")
            "同一道题抢答；先答对的一方得分。"
            else "分别完成同一组题；答对数量优先，同分比较总用时。",
            color=Ink,fontSize=13.sp)
        if(withAi) {
            TitleLine("🤖 AI 反应速度","调整 AI 的答题反应时间，不代表题目更难。")
            FlowRow(horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                DuelRules.speedLabels.forEachIndexed {i,s->
                    SelectPill(s,aiLevel==i) {onAiLevel(i)}
                }
            }
        } else PinyinText("双人对决将切换横屏，孩子分别坐在平板两端。",
            fontSize=13.sp,color=Ink)
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun InteractionSettings(
    autoRead:Boolean,haptics:Boolean,pcmVoice:Boolean,showPinyin:Boolean,
    musicEnabled:Boolean,musicVolume:Int,soundEffects:Boolean,
    voiceReady:Boolean,voiceStatus:String,
    onAutoRead:(Boolean)->Unit,onHaptics:(Boolean)->Unit,
    onPcmVoice:(Boolean)->Unit,onShowPinyin:(Boolean)->Unit,
    onMusicEnabled:(Boolean)->Unit,onMusicVolume:(Int)->Unit,onSoundEffects:(Boolean)->Unit,
    onVoicePreview:()->Unit
) {
    val feedback=LocalKidFeedback.current
    StoryCard(Modifier.fillMaxWidth(),Color(0xFFFFF4DF)) {
        TitleLine("🔤 汉字拼音")
        SettingToggle("显示拼音","开启后，游戏界面的汉字上方显示带声调的拼音；关闭时保持原有文字排版。",showPinyin) {
            feedback?.tap()
            onShowPinyin(it)
        }
        PinyinText(if(showPinyin) "示例：春眠不觉晓" else "示例：春眠不觉晓",
            fontSize=16.sp,color=Ink,fontWeight=FontWeight.Bold)
        TitleLine("🎵 声音与触感")
        SettingToggle("🎼 背景音乐","沿用数学星球原创旋律，朗读时暂停、结束后恢复",musicEnabled) {
            feedback?.tap()
            onMusicEnabled(it)
        }
        if(musicEnabled) {
            PinyinText("🎚️ 音乐音量 ${musicVolume}%",color=Ink,fontSize=14.sp,
                fontWeight=FontWeight.Bold)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                listOf(0,25,50,75,100).forEach { volume ->
                    SelectPill("${volume}%",musicVolume==volume) {onMusicVolume(volume)}
                }
            }
        }
        SettingToggle("🎶 互动音效","轻触、答对、答错有不同的短音效",soundEffects) {
            feedback?.tap()
            onSoundEffects(it)
        }
        SettingToggle("📳 触摸震动","轻触、答对与答错使用不同震感",haptics) {
            feedback?.tap()
            onHaptics(it)
        }
        SettingToggle("🔊 自动朗读题目","使用设备支持的中文语音引擎",autoRead) {
            feedback?.tap()
            onAutoRead(it)
        }
        SettingToggle("🎤 PCM 缓冲朗读","平板推荐：先合成语音，再用 48 kHz 缓冲播放；关闭则改用系统直接朗读",pcmVoice) {
            feedback?.tap()
            onPcmVoice(it)
        }
        PinyinText(voiceStatus,color=Ink.copy(alpha=.78f),fontSize=13.sp)
        KidLink(if(voiceReady) "▶ 试听中文语音" else "设备中文语音不可用",
            onVoicePreview,enabled=voiceReady)
    }
}

@Composable
private fun SettingToggle(title:String,desc:String,selected:Boolean,onChange:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clip(RoundedCornerShape(15.dp))
            .background(Color.White.copy(alpha=.72f))
            .toggleable(value=selected,role=Role.Switch,onValueChange=onChange)
            .padding(horizontal=13.dp,vertical=12.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            PinyinText(title,color=Ink,fontSize=16.sp,fontWeight=FontWeight.Black)
            PinyinText(desc,color=Ink.copy(alpha=.72f),fontSize=12.sp)
        }
        Switch(checked=selected,onCheckedChange=null,
            colors=SwitchDefaults.colors(checkedTrackColor=Ink,checkedThumbColor=Color.White))
    }
}

@Composable
private fun GameAppInfo(tap: () -> Unit) {
    val info = dev.chengeeker.appinfo.rememberAppInfo(tap)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Color.White.copy(alpha = .94f)).padding(vertical = 4.dp)) {
        listOf("检查更新" to info.check, "开放源代码许可" to info.licenses,
            "隐私政策" to info.privacy, "关于应用" to info.about).forEach { (label, open) ->
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                .clickable(role = Role.Button) { tap(); open() }
                .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                PinyinText(label, Modifier.weight(1f), color = Ink,
                    fontSize = 16.sp, fontWeight = FontWeight.Bold)
                PinyinText("›", color = Ink.copy(alpha = .72f), fontSize = 22.sp)
            }
        }
    }
}
