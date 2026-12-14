package com.game.knowledge

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class StoryTurn(
    val speaker:String,val text:String,val traditional:String,val meaning:String
)

internal data class CantoneseStory(
    val id:String,val title:String,val opening:String,val turns:List<StoryTurn>,
    val focus:List<String>,val mission:String
)

// References point at the same word/phrase IDs used for progress and family recordings.
internal val cantoneseStories=listOf(
    CantoneseStory("rain","谁的伞","放学时突然下雨，门口有两把一模一样的黄伞。",listOf(
        StoryTurn("小晴","边把遮系我嘅？","邊把遮係我嘅？","哪把伞是我的？"),
        StoryTurn("哥哥","你把遮有冇写名呀？","你把遮有冇寫名呀？","你的伞上写名字了吗？"),
        StoryTurn("小晴","冇呀，不过有只小兔仔。","冇呀，不過有隻小兔仔。","没有，不过有只小兔子。"),
        StoryTurn("哥哥","睇下左边嗰把！","睇下左邊嗰把！","看看左边那把！"),
        StoryTurn("小晴","搵到啦！兔仔匿喺遮入面！","搵到啦！兔仔匿喺遮入面！","找到了！小兔子藏在伞里面！")
    ),listOf("route_left","animal_rabbit","say_rain"),
        "摆两件相似的东西，一人说出小标记，另一人用「左边」或「右边」找到它。交换角色再玩一次。"),
    CantoneseStory("tea","最后一只虾饺","一家人去饮早茶，小乐发现蒸笼里只剩下一只虾饺。",listOf(
        StoryTurn("小乐","我想食虾饺。","我想食蝦餃。","我想吃虾饺。"),
        StoryTurn("妈妈","得返一只啦。","得返一隻啦。","只剩一只了。"),
        StoryTurn("小乐","家姐都钟意食喎。","家姐都鍾意食喎。","姐姐也喜欢吃呢。"),
        StoryTurn("妈妈","咁点算好呀？","咁點算好呀？","那怎么办才好呢？"),
        StoryTurn("小乐","一人一半，大家都有得食！","一人一半，大家都有得食！","一人一半，大家都能吃到！")
    ),listOf("food_hargow","family_sister","say_tea"),
        "用一张纸当菜单，轮流当客人和店员。客人用「我想食」点两样点心，店员复述一次。"),
    CantoneseStory("shop","找回两蚊","小满有五元钱，想买一个橙和一支两元的铅笔。",listOf(
        StoryTurn("小满","呢个几多钱？","呢個幾多錢？","这个多少钱？"),
        StoryTurn("店员","呢个橙三蚊。","呢個橙三蚊。","这个橙子三元。"),
        StoryTurn("小满","我要一个，唔该。","我要一個，唔該。","我要一个，谢谢。"),
        StoryTurn("店员","收你五蚊，找返两蚊畀你。","收你五蚊，找返兩蚊畀你。","收你五元，找你两元。"),
        StoryTurn("小满","啱啱好，仲够买支铅笔！","啱啱好，仲夠買支鉛筆！","正好，还够买一支铅笔！")
    ),listOf("shop_one","shop_change","say_cost"),
        "拿五枚纸片当五元，先用三枚买橙子。把价格改成四元，再用粤语说出还剩几蚊。"),
    CantoneseStory("park","两个门口","星期六，小安和爸爸约了表哥去公园看蝴蝶。",listOf(
        StoryTurn("小安","我哋几点见？","我哋幾點見？","我们几点见面？"),
        StoryTurn("表哥","朝早九点，公园门口见。","朝早九點，公園門口見。","上午九点，公园门口见。"),
        StoryTurn("小安","而家九点啦，你喺边度？","而家九點啦，你喺邊度？","现在九点了，你在哪里？"),
        StoryTurn("表哥","我喺入口，你呢？","我喺入口，你呢？","我在入口，你呢？"),
        StoryTurn("小安","我哋喺出口！我哋行过去搵你。","我哋喺出口！我哋行過去搵你。","我们在出口！我们走过去找你。")
    ),listOf("route_entry","route_exit","say_meet"),
        "在家里给两把椅子分别贴上入口和出口。约一个见面时间，再说清楚到哪把椅子旁边等。"),
    CantoneseStory("pencil","一支蓝铅笔","美术课上，欣欣想画一片蓝天，却没有带蓝色铅笔。",listOf(
        StoryTurn("欣欣","我想借支铅笔。","我想借支鉛筆。","我想借一支铅笔。"),
        StoryTurn("同桌","你想要咩颜色呀？","你想要咩顏色呀？","你想要什么颜色？"),
        StoryTurn("欣欣","蓝色，唔该。我想画个天。","藍色，唔該。我想畫個天。","蓝色，谢谢。我想画天空。"),
        StoryTurn("同桌","我画咗只雀仔。","我畫咗隻雀仔。","我画了一只小鸟。"),
        StoryTurn("欣欣","两幅画摆埋一齐，雀仔飞上天啦！","兩幅畫擺埋一齊，雀仔飛上天啦！","两幅画放在一起，小鸟飞上天啦！")
    ),listOf("scene_blue","animal_bird","say_pencil"),
        "两个人各画一张小画，试着用「我想借」借一支彩笔。把两幅画接在一起，讲讲画里发生了什么。"),
    CantoneseStory("home","饭前小帮手","晚饭快好了，爸爸在厨房里忙着，小林想给他帮忙。",listOf(
        StoryTurn("小林","我嚟帮手！","我嚟幫手！","我来帮忙！"),
        StoryTurn("爸爸","唔该你摆碗筷。","唔該你擺碗筷。","麻烦你摆好碗筷。"),
        StoryTurn("小林","三只碗，三对筷子，齐啦！","三隻碗，三對筷子，齊啦！","三只碗，三双筷子，齐了！"),
        StoryTurn("爸爸","仲有咩要做呀？","仲有咩要做呀？","还有什么事要做呢？"),
        StoryTurn("小林","食饭之前要洗手！","食飯之前要洗手！","吃饭前要洗手！")
    ),listOf("home_bowl","home_chopsticks","say_hands"),
        "用画出来的碗筷给家人摆桌。一个人报人数，另一个人说要几只碗、几对筷子，再一起说「大家嚟食饭啦」。")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CantoneseStoryHouse(
    entries:List<CantoneseWord>,voice:CantoneseSpeaker,slow:Boolean,traditional:Boolean,
    showJyutping:Boolean,onPractice:(CantoneseWord)->Unit
) {
    val prefs=LocalContext.current.getSharedPreferences("cantonese_learning",Context.MODE_PRIVATE)
    var story by remember {
        mutableStateOf(cantoneseStories.firstOrNull {it.id==prefs.getString("story",null)}
            ?: cantoneseStories.first())
    }
    var done by remember {
        mutableStateOf(prefs.getStringSet("storyTasks",emptySet())?.toSet() ?: emptySet())
    }
    var showMeaning by remember {mutableStateOf(prefs.getBoolean("storyMeaning",true))}
    var selected by remember(story){mutableIntStateOf(-1)}
    var failed by remember(story){mutableStateOf(false)}
    val byText=remember(entries){entries.associateBy {it.hanzi}}
    val focus=remember(story,entries){story.focus.mapNotNull {id->entries.find {it.id==id}}}
    val feedback=LocalKidFeedback.current

    Text("粤语故事屋 · 完成 ${cantoneseStories.count {it.id in done}}/${cantoneseStories.size} 个亲子任务",
        color=Ink,fontSize=19.sp,fontWeight=FontWeight.Black)
    FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        cantoneseStories.forEach {item->
            SelectPill(if(item.id in done)"✓ ${item.title}" else item.title,item==story) {
                voice.stop()
                story=item
                prefs.edit().putString("story",item.id).apply()
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val reading:@Composable ()->Unit={
            StoryCard(Modifier.fillMaxWidth(),Color.White) {
                Text(story.title,fontSize=22.sp,color=Ink,fontWeight=FontWeight.Black)
                Text(story.opening,fontSize=16.sp,color=Ink)
                CantoToggle("显示普通话意思",showMeaning) {
                    showMeaning=it
                    prefs.edit().putBoolean("storyMeaning",it).apply()
                }
                Text(if(!voice.ready || failed)"有家长示范音的句子仍可点听。也可以和家人一起读。"
                    else "点一句，听一句。两个人各选一个角色。",color=Ink,fontSize=14.sp)
                story.turns.forEachIndexed {index,line->
                    val sample=byText[line.text.trimEnd('！','。','？')]
                    val canPlay=voice.ready || (sample!=null && voice.hasSample(sample))
                    val spoken=if(traditional)line.traditional else line.text
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(if(selected==index)Color(0xFFFFF2D5) else Color(0xFFF4F9F6))
                        .clickable(enabled=canPlay,role=Role.Button,onClickLabel="听${line.speaker}说") {
                            feedback?.tap()
                            selected=index
                            failed=if(sample!=null) !voice.speak(sample,slow)
                                else !voice.speakText(line.traditional,slow)
                        }.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(if(canPlay)"🔊 ${line.speaker}" else line.speaker,
                            color=Ink,fontSize=14.sp,fontWeight=FontWeight.Bold)
                        Text(spoken,color=Ink,fontSize=19.sp,fontWeight=FontWeight.Black)
                        if(showMeaning)Text(line.meaning,color=Ink,fontSize=15.sp)
                    }
                }
            }
        }
        val practice:@Composable ()->Unit={
            StoryCard(Modifier.fillMaxWidth(),Color(0xFFE4F6EC)) {
                if(focus.isNotEmpty()) {
                    Text("从词语到句子",color=Ink,fontWeight=FontWeight.Black,fontSize=18.sp)
                    focus.forEach {entry->
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(if(traditional)entry.traditional else entry.hanzi,color=Ink,
                                    fontSize=18.sp,fontWeight=FontWeight.Bold)
                                if(showJyutping) Text(entry.jyutping,color=Ink,fontSize=14.sp)
                                if(showMeaning) Text(entry.meaning,color=Ink,fontSize=14.sp)
                            }
                            TextButton(onClick={onPractice(entry)},modifier=Modifier.heightIn(min=48.dp)) {
                                Text("去跟读",color=Ink,fontWeight=FontWeight.Bold)
                            }
                        }
                    }
                }
                Text("和家人演一演",color=Ink,fontSize=19.sp,fontWeight=FontWeight.Black)
                Text(story.mission,color=Ink,fontSize=16.sp)
                if(story.id in done)Text("✓ 我们一起完成了",color=Ink,fontWeight=FontWeight.Bold)
                else LargeAction("我们完成啦",{
                    done=done+story.id
                    prefs.edit().putStringSet("storyTasks",done).apply()
                },Modifier.fillMaxWidth())
            }
        }
        if(maxWidth>=700.dp) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1.2f)){reading()}
                Column(Modifier.weight(1f)){practice()}
            }
        } else Column(verticalArrangement=Arrangement.spacedBy(14.dp)) {
            reading()
            practice()
        }
    }
}
