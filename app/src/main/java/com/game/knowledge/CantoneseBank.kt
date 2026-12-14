package com.game.knowledge

import android.content.Context
import org.json.JSONArray
import kotlin.random.Random

/** Deliberately separate from the elementary-school science / poetry bank. */
data class CantoneseWord(
    val id:String,
    val kind:String,
    val category:String,
    val hanzi:String,
    val traditional:String,
    val jyutping:String,
    val meaning:String,
    val emoji:String,
    val tip:String
)

internal val CantoneseWord.pictureKey:String
    get()=if(id=="food_siumai")id else emoji

internal fun CantoneseWord.explain(showJyutping:Boolean):String {
    val name=if(showJyutping)"「$hanzi」($jyutping)" else "「$hanzi」"
    return if(meaning==hanzi)"$name。$tip。" else "$name 的意思是「$meaning」。$tip。"
}

object CantoneseBank {
    const val WORD_COUNT=216
    const val PHRASE_COUNT=90
    val categories=listOf(
        "水果乐园","点心茶楼","动物朋友","家人称呼",
        "生活小事","身边世界","交通出行","校园日常",
        "认识身体","运动游戏","岭南文化","温暖的家",
        "方向位置","买卖购物","时间日历")
    fun load(context:Context):List<CantoneseWord> {
        val content=context.assets.open("cantonese_beginner.json")
            .bufferedReader(Charsets.UTF_8).use {it.readText()}
        val arr=JSONArray(content)
        return List(arr.length()) { index ->
            val obj=arr.getJSONObject(index)
            CantoneseWord(
                obj.getString("id"),obj.getString("kind"),
                obj.getString("category"),obj.getString("hanzi"),
                obj.getString("traditional"),obj.getString("jyutping"),
                obj.getString("meaning"),obj.getString("emoji"),
                obj.getString("tip"))
        }
    }
}

internal object CantoneseRules {
    fun validJyutping(text:String):Boolean =
        text.isNotBlank() && text.split(" ")
            .all { it.matches(Regex("[a-z]+[1-6]")) }
    // Keep picture clues distinct. Some legacy or user-supplied sets have only one
    // symbol, in which case the word labels still allow four different choices.
    fun options(pool:List<CantoneseWord>,target:CantoneseWord,
                random:Random=Random.Default):List<CantoneseWord> {
        require(pool.any {it.id==target.id})
        val others=pool.filter {it.id!=target.id}.shuffled(random)
        val (same,different)=others.partition {it.category==target.category}
        val ordered=listOf(target)+same+different
        val distinct=ordered.distinctBy {it.pictureKey}
        return (distinct+ordered).distinctBy {it.id}.take(4).shuffled(random)
    }
    fun groups(words:List<CantoneseWord>):Map<String,List<CantoneseWord>> =
        words.filter {it.kind=="word"}.groupBy {it.category}
    fun newRound(pool:List<CantoneseWord>,size:Int=5,
                 random:Random=Random.Default):List<CantoneseWord> =
        pool.distinctBy {it.id}.shuffled(random).take(size.coerceAtLeast(1))
}
