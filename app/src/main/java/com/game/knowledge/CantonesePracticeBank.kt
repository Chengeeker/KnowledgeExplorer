package com.game.knowledge

import java.util.Locale
import kotlin.random.Random

internal data class CantoneseGameOption(val id:String,val text:String)

internal data class CantoneseGameQuestion(
    val id:String,
    val prompt:String,
    val options:List<CantoneseGameOption>,
    val answerId:String,
    val explanation:String,
    val region:String?=null,
    val goal:String?=null
)


internal data class CantoneseSentenceQuestion(
    val id:String, val pieces:List<String>, val explanation:String
) {
    val answer=pieces.joinToString("")
}

internal data class CantonesePriceQuestion(
    val id:String, val prompt:String, val amountMinorUnits:Long, val explanation:String
)

private data class CantoneseReplyScene(
    val id:String,
    val situation:String,
    val answerId:String,
    val explanation:String
)

private fun replyChoices(a:String,b:String,c:String)=listOf(
    CantoneseGameOption("a",a),CantoneseGameOption("b",b),
    CantoneseGameOption("c",c)
)

private val replyHints=linkedMapOf(
    "打包" to "请店员把食物包起来带走", "喺度食" to "在店里吃",
    "冻柠茶" to "冰柠檬茶", "一碗" to "用碗来数粥", "一份" to "点餐时说的一个分量",
    "一杯" to "用杯来数饮品", "杯白咖啡" to "一杯白咖啡", "八达通" to "香港常用的交通卡",
    "畀现金" to "付现金", "边个站" to "哪一站", "点转车" to "怎么换乘",
    "去唔去" to "问这趟车到不到某个地方", "点搭车" to "怎么坐车",
    "点去" to "怎么去", "点行" to "怎么走", "几耐" to "多长时间",
    "喺边度" to "在哪里", "转左" to "向左转", "直行" to "一直往前走",
    "几多钱" to "多少钱", "两个" to "说明要买的数量", "其他款" to "其他款式",
    "有冇" to "有没有", "未到" to "还没到", "等我一阵" to "等我一会儿",
    "等紧你" to "正在等你", "唔舒服" to "不舒服", "讲声" to "告诉我一声"
)

private fun replyGroup(
    region:String,
    topic:String,
    choices:List<CantoneseGameOption>,
    vararg scenes:CantoneseReplyScene
)=scenes.map {scene->
    val answer=choices.single {it.id==scene.answerId}.text
    val hint=replyHints.entries.firstOrNull {it.key in answer}
    val reason=scene.explanation+(hint?.let {"「${it.key}」表示${it.value}。"} ?: "")
    CantoneseGameQuestion(scene.id,
        "$region · $topic\n${scene.situation}\n\n你会怎样说？",
        choices,scene.answerId,reason,region)
}

internal val cantoneseReplyRegions=listOf(
    "香港生活","广州生活","马来西亚生活","新加坡生活")

// The answer key is independent of the letters displayed after shuffling.
private fun conversation(
    id:String, prompt:String, answer:String, other:String, third:String, fourth:String,
    reason:String, goal:String?=null
)=CantoneseGameQuestion(id,prompt,replyChoices(answer,other,third)+CantoneseGameOption("d",fourth),
    "a",reason,goal=goal)

private fun sentence(id:String,parts:String,hint:String)=
    CantoneseSentenceQuestion("sentence_$id",parts.split("|"),hint)

internal object CantoneseSiteGameBank {
    val sentences=listOf(
        sentence("meal","我哋|等阵|去|边度|食饭？","「我哋」是我们，「等阵」是等一会儿。「去边度」问去哪里。"),
        sentence("station","唔该，|呢度|点去|地铁站？","「唔该」放在开头表示请问，「点去」后面接目的地。"),
        sentence("ticket","我想|买|两张|车票。","车票按「张」来数，先说数量，再说要买的东西。"),
        sentence("water","我|想饮|一杯|暖水。","「饮」是喝，「一杯」告诉对方要多少水。"),
        sentence("park","星期日，|我哋|一齐|去公园。","「一齐」是一起，放在「去公园」前，表示大家一起去。"),
        sentence("fruit","呢个|芒果|几多钱？","「呢个」是这个，说出水果后，用「几多钱」问价格。"),
        sentence("book","你|睇过|呢本|书未？","「睇过……未」是问有没有看过。「未」放在句尾。"),
        sentence("school","我|每日|搭巴士|返学。","「搭巴士」是乘公交车，「返学」是上学。先说怎样去，再说去做什么。"),
        sentence("ball","我哋|喺操场|踢波。","「喺操场」说明在哪里，「踢波」说的是踢球。"),
        sentence("rain","出面|落紧雨，|记得|带遮。","「落紧雨」是正在下雨，所以接着提醒带雨伞，粤语叫「遮」。"),
        sentence("bag","我嘅|书包|喺|椅上面。","「我嘅」是我的。「喺」后面接书包所在的位置。"),
        sentence("cake","请你|帮我|拎一件|蛋糕。","「拎」是拿，「帮我」放在动作前，说明要请人帮忙。"),
        sentence("line","请|大家|排好队|先上车。","「先」在这里表示才，排好队才上车。"),
        sentence("help","你|可唔可以|教我|画画？","「可唔可以」是可不可以，后面说希望对方帮忙做的事。"),
        sentence("garden","花园入面|有|三只|蝴蝶。","先说地点，再用「有」接数量和看到的动物。"),
        sentence("colour","你|钟意|边只|颜色？","「钟意」是喜欢，「边只颜色」问哪一种颜色。"),
        sentence("lunch","我|食完饭|就|去睇书。","「食完饭」表示饭已经吃完，用「就」接着说下一件事。"),
        sentence("tidy","放学之后，|我|会收拾|书包。","「放学之后」先交代时间，再说谁会做什么。")
    )

    val listening=listOf(
        CantoneseGameQuestion("listen_train","你想搭边班车？",listOf(
            CantoneseGameOption("a","我要搭下一班车。"),
            CantoneseGameOption("b","今日天气几好。"),
            CantoneseGameOption("c","请问有冇纸巾？"),
            CantoneseGameOption("d","我想买橙。")
        ),"a","「边班车」问的是哪一班，「下一班」正好说明要坐的班次。"),
        CantoneseGameQuestion("listen_post","请问邮局点行？",listOf(
            CantoneseGameOption("a","我想饮冻柠茶。"),
            CantoneseGameOption("b","直行再转右就到。"),
            CantoneseGameOption("c","今日我带咗本书。"),
            CantoneseGameOption("d","呢个苹果几甜。")
        ),"b","「点行」问怎么走，「直行再转右」给出了先直走后右转的路线。"),
        CantoneseGameQuestion("listen_water","你想唔想饮水呀？",listOf(
            CantoneseGameOption("a","好呀，唔该。"),
            CantoneseGameOption("b","我想搭地铁返学。"),
            CantoneseGameOption("c","呢度点去车站？"),
            CantoneseGameOption("d","我哋等阵去食饭。")
        ),"a","「想唔想」问愿不愿意，「好呀」表示愿意，再说「唔该」表示感谢。"),
        conversation("umbrella","出面落紧雨，要带咩呀？","带把遮啦。","去图书馆。","今日星期五。","我食咗饭。","「落紧雨」是正在下雨。「遮」是伞，用来挡雨。"),
        conversation("library","你去图书馆做咩呀？","我去借书。","我搭巴士去。","三点去。","喺学校隔篱。","「做咩」问去做什么，借书是目的。其他回答说的是交通、时间或地点。"),
        conversation("quantity","你要几多个橙呀？","两个，唔该。","一个三蚊。","橙色嘅。","喺水果档。","「几多个」问数量，「两个」说了要几个。「三蚊」说的是价钱。"),
        conversation("time","你几点钟放学呀？","下昼四点。","喺学校门口。","我行路返屋企。","我读三年级。","「几点钟」问时刻，「下昼四点」是下午四点。"),
        conversation("book","呢本书系边个嘅？","系我嘅。","我喺度睇书。","有十页。","讲小兔仔。","「边个嘅」问是谁的，「我嘅」表示归我。"),
        conversation("sport","你钟意打乒乓波定踢波？","我钟意踢波。","我喺操场。","我着咗球鞋。","放学先去。","「定」把两个选择连起来，「踢波」是其中一种运动。"),
        conversation("duration","行去公园要几耐？","大概十分钟。","十点开门。","去公园玩。","喺公园门口。","「几耐」问要用多长时间。「十分钟」是一段时间，「十点」是一个时刻。"),
        conversation("where","你支铅笔摆咗喺边度？","喺笔盒入面。","写紧字。","两支。","红色嘅。","「边度」问地点，「笔盒入面」是铅笔所在的位置。"),
        conversation("morning","同学朝早同你讲早晨，你点答？","早晨呀！","早唞啦！","听日见！","对唔住。","「朝早」是早上，见面说「早晨」。「早唞」是晚安。"),
        conversation("size","呢对鞋太细，你想点换呀？","想换对大啲嘅。","我有两对鞋。","我搭车嚟。","今日星期三。","「细」是小，「大啲」是大一些。鞋太小，要换大一点的。"),
        conversation("drink","你想饮热水定冻水？","热水，唔该。","我食饱啦。","我去踢波。","个杯好靓。","「冻水」是凉水。问喝哪一种，直接选「热水」就可以。"),
        conversation("date","听日星期几呀？","星期六。","朝早八点。","六月。","十分钟。","「听日」是明天。「星期六」说的是一周里的哪一天，八点只说明时刻。"),
        conversation("home","你点样返屋企呀？","我行路返去。","我屋企有只猫。","我肚饿。","我住三楼。","「点样」在这里问回家的方式，「行路」就是走路。"),
        conversation("animal","树上面有几多只雀仔？","有三只。","喺树上面。","好细只。","飞得好快。","「雀仔」是小鸟。「几多只」要回答数量，用「只」来数小鸟。"),
        conversation("weather","今日天气点呀？","今日好热。","我叫小明。","两本书。","我返到屋企啦。","「天气点」问天气怎么样，「好热」说的是今天很热。")
    )

    val replies=listOf(
        replyGroup("香港生活","店内用餐",replyChoices(
            "冻柠茶，唔该。","我要一碟肠粉，喺度食。","呢碟点心帮我打包，唔该。"),
            CantoneseReplyScene("hk_dine_tea","你在茶餐厅想点一杯冻柠茶。","a","这句是在礼貌地点饮品。"),
            CantoneseReplyScene("hk_dine_rice","你在粉面店想点肠粉，并打算在店里吃。","b","这句说明了想点的食物和堂食安排。"),
            CantoneseReplyScene("hk_dine_takeaway","你在茶楼买点心，准备带走。","c","这句告诉店员把点心打包。")),
        replyGroup("香港生活","香港交通",replyChoices(
            "搭市区巴士可唔可以畀现金？","呢架巴士去唔去中环？","可唔可以用八达通？"),
            CantoneseReplyScene("hk_transit_cash","你准备搭市区巴士，想先问车上能不能用现金。","a","这句是在询问巴士能否收现金。"),
            CantoneseReplyScene("hk_transit_central","你在巴士站等车，想确认这架巴士去不去中环。","b","这句是在确认巴士的目的地。"),
            CantoneseReplyScene("hk_transit_octopus","你准备上巴士，想确认能不能用八达通付车费。","c","这句是在询问能否用八达通付款。")),
        replyGroup("香港生活","问路",replyChoices(
            "唔该，最近嘅地铁站点去？","我想去中环，应该喺边个站转车？","直行到前面再转左就到。"),
            CantoneseReplyScene("hk_route_mtr","你想问最近的地铁站应该怎么走。","a","这句是在询问前往地铁站的路线。"),
            CantoneseReplyScene("hk_route_transfer","你要去中环，想问应该在哪一站转车。","b","这句是在询问换乘路线。"),
            CantoneseReplyScene("hk_route_explain","朋友问你地铁站怎么走，你知道要直行再左转。","c","这句给出了清楚的行走方向。")),
        replyGroup("香港生活","购物",replyChoices(
            "呢盒饼干几多钱？","我想要两个，唔该。","可唔可以睇下其他款？"),
            CantoneseReplyScene("hk_shop_price","你在便利店看中一盒饼干，想问价钱。","a","这句是在询问商品价格。"),
            CantoneseReplyScene("hk_shop_two","你决定买两个面包。","b","这句说明了要买的数量。"),
            CantoneseReplyScene("hk_shop_style","你想看看这件衣服的其他款式。","c","这句是在请求看看别的款式。")),
        replyGroup("香港生活","日常沟通",replyChoices(
            "我仲未到，到咗再话你知。","唔该等我一阵，我就到。","我今日有啲唔舒服，想休息下。"),
            CantoneseReplyScene("hk_daily_notarrived","朋友问你到了没有，你还在路上。","a","这句说明你还没到，并答应到达后告知。"),
            CantoneseReplyScene("hk_daily_wait","你快到约定地点了，请朋友稍等一会儿。","b","这句礼貌地请对方等一会儿。"),
            CantoneseReplyScene("hk_daily_rest","你今天身体不舒服，想先休息。","c","这句说明身体状况和休息打算。")),

        replyGroup("广州生活","店内用餐",replyChoices(
            "唔该，嚟一碗艇仔粥。","我要一份肠粉，喺度食。","呢几样点心帮我打包，唔该。"),
            CantoneseReplyScene("gz_dine_congee","你在茶楼想点一碗艇仔粥。","a","这句是在礼貌地点艇仔粥。"),
            CantoneseReplyScene("gz_dine_rice","你想点肠粉并在店里吃。","b","这句说明了想点的食物和堂食安排。"),
            CantoneseReplyScene("gz_dine_takeaway","你选了几样点心，打算带回家吃。","c","这句告诉店员把点心打包。")),
        replyGroup("广州生活","公共交通",replyChoices(
            "去北京路应该喺边个站落？","呢班地铁去唔去体育西路？","唔该，最近嘅公交站喺边度？"),
            CantoneseReplyScene("gz_transit_beijing","你准备坐地铁去北京路，想问在哪一站下车。","a","这句是在询问下车站点。"),
            CantoneseReplyScene("gz_transit_tiyu","你在站台等车，想确认列车会不会到体育西路。","b","这句是在确认地铁线路和目的地。"),
            CantoneseReplyScene("gz_transit_bus","你想找附近的公交站。","c","这句是在询问公交站的位置。")),
        replyGroup("广州生活","问路",replyChoices(
            "唔该，去北京路点行？","直行过咗前面个路口就到。","呢度行去地铁站要几耐？"),
            CantoneseReplyScene("gz_route_beijing","你想向路人问去北京路的路线。","a","这句是在询问去北京路怎么走。"),
            CantoneseReplyScene("gz_route_explain","朋友问附近的路，你知道直行过路口就到了。","b","这句给出了行走方向。"),
            CantoneseReplyScene("gz_route_time","你想知道从这里步行到地铁站需要多久。","c","这句是在询问步行时间。")),
        replyGroup("广州生活","购物",replyChoices(
            "呢个橙几多钱？","我想买两个，唔该。","有冇其他颜色？"),
            CantoneseReplyScene("gz_shop_price","你在水果店看中一个橙，想问价钱。","a","这句是在询问商品价格。"),
            CantoneseReplyScene("gz_shop_two","你决定买两个橙。","b","这句说明了要买的数量。"),
            CantoneseReplyScene("gz_shop_color","你看中一件衣服，想问有没有别的颜色。","c","这句是在询问其他颜色。")),
        replyGroup("广州生活","日常沟通",replyChoices(
            "我到天河啦，你喺边度？","唔该等我一阵，我就到。","我有啲唔舒服，想早点返屋企。"),
            CantoneseReplyScene("gz_daily_arrived","朋友问你在哪里，你已经到天河。","a","这句告诉对方你已到达并反问对方位置。"),
            CantoneseReplyScene("gz_daily_wait","你还差一会儿到约定地点，请朋友稍等。","b","这句礼貌地请对方等一会儿。"),
            CantoneseReplyScene("gz_daily_rest","你觉得不舒服，想早点回家休息。","c","这句说明身体状况和回家打算。")),

        replyGroup("马来西亚生活","店内用餐",replyChoices(
            "唔该，嚟一份鸡饭。","我想要杯白咖啡，唔该。","呢碟帮我打包，唔该。"),
            CantoneseReplyScene("my_dine_rice","你在怡保的餐店想点一份鸡饭。","a","这句是在礼貌地点鸡饭。"),
            CantoneseReplyScene("my_dine_coffee","你在咖啡店想点一杯白咖啡。","b","这句是在点饮品。"),
            CantoneseReplyScene("my_dine_takeaway","你吃不完这份饭，想带走。","c","这句请店员把食物打包。")),
        replyGroup("马来西亚生活","公共交通",replyChoices(
            "附近嘅巴士站喺边度？","呢班巴士去唔去市中心？","去火车站应该点转车？"),
            CantoneseReplyScene("my_transit_stop","你在陌生街区，想找最近的巴士站。","a","这句是在询问巴士站的位置。"),
            CantoneseReplyScene("my_transit_center","你在巴士站等车，想确认这班车去不去市中心。","b","这句是在确认巴士的目的地。"),
            CantoneseReplyScene("my_transit_train","你准备转车去火车站，想问怎么换乘。","c","这句是在询问换乘路线。")),
        replyGroup("马来西亚生活","问路",replyChoices(
            "唔该，去附近嘅巴士站点行？","沿住呢条路直行就到。","行去火车站大概要几耐？"),
            CantoneseReplyScene("my_route_stop","你想问去最近的巴士站应该怎么走。","a","这句是在询问去巴士站的路线。"),
            CantoneseReplyScene("my_route_explain","有人问路，你知道沿这条路直走就能到。","b","这句给出了行走方向。"),
            CantoneseReplyScene("my_route_time","你想知道步行到火车站大约要多久。","c","这句是在询问步行时间。")),
        replyGroup("马来西亚生活","购物",replyChoices(
            "呢个芒果几多钱？","我想买两个，唔该。","有冇大一啲嘅？"),
            CantoneseReplyScene("my_shop_price","你在市场挑中一个芒果，想问价钱。","a","这句是在询问商品价格。"),
            CantoneseReplyScene("my_shop_two","你决定买两个芒果。","b","这句说明了要买的数量。"),
            CantoneseReplyScene("my_shop_size","你想买大一点的同款商品。","c","这句是在询问有没有更大的尺寸。")),
        replyGroup("马来西亚生活","日常沟通",replyChoices(
            "我仲喺怡保，未到你嗰边。","你到咗同我讲声。","我今日唔舒服，想返去休息。"),
            CantoneseReplyScene("my_daily_notarrived","朋友问你到集合地点没有，你还在怡保。","a","这句说明你还没到对方那里。"),
            CantoneseReplyScene("my_daily_message","你先到了约定地点，请朋友到达后告诉你。","b","这句请对方到达时通知你。"),
            CantoneseReplyScene("my_daily_rest","你身体不舒服，想回去休息。","c","这句说明身体状况和休息打算。")),

        replyGroup("新加坡生活","店内用餐",replyChoices(
            "唔该，嚟一份海南鸡饭。","我想要一份咖椰吐司，唔该。","呢份帮我打包带走，唔该。"),
            CantoneseReplyScene("sg_dine_rice","你在食阁想点一份海南鸡饭。","a","这句是在礼貌地点海南鸡饭。"),
            CantoneseReplyScene("sg_dine_toast","你在咖啡店想点一份咖椰吐司。","b","这句是在点餐。"),
            CantoneseReplyScene("sg_dine_takeaway","你赶时间，想把这份餐点带走。","c","这句告诉店员要打包带走。")),
        replyGroup("新加坡生活","公共交通",replyChoices(
            "我应该喺边个 MRT 站转车？","呢班巴士去唔去乌节路？","去樟宜机场应该点搭车？"),
            CantoneseReplyScene("sg_transit_change","你要换乘地铁，想问应该在哪个 MRT 站转车。","a","这句是在询问地铁换乘站。"),
            CantoneseReplyScene("sg_transit_orchard","你在巴士站等车，想确认这班车去不去乌节路。","b","这句是在确认巴士的目的地。"),
            CantoneseReplyScene("sg_transit_airport","你想从市区前往樟宜机场，想问怎么搭车。","c","这句是在询问去机场的交通方式。")),
        replyGroup("新加坡生活","问路",replyChoices(
            "唔该，去滨海湾点行？","最近嘅 MRT 站喺边度？","直行过咗路口就见到。"),
            CantoneseReplyScene("sg_route_bay","你想问去滨海湾应该怎么走。","a","这句是在询问去滨海湾的路线。"),
            CantoneseReplyScene("sg_route_mrt","你想找到最近的 MRT 站。","b","这句是在询问地铁站的位置。"),
            CantoneseReplyScene("sg_route_explain","朋友问附近的路，你知道直行过路口就看到了。","c","这句给出了行走方向。")),
        replyGroup("新加坡生活","购物",replyChoices(
            "呢个几多钱？","我想买两个，唔该。","有冇大一号嘅？"),
            CantoneseReplyScene("sg_shop_price","你在商店看中一个水壶，想问价钱。","a","这句是在询问商品价格。"),
            CantoneseReplyScene("sg_shop_two","你决定买两个同款杯子。","b","这句说明了要买的数量。"),
            CantoneseReplyScene("sg_shop_size","你想买大一号的同款衣服。","c","这句是在询问有没有更大的尺寸。")),
        replyGroup("新加坡生活","日常沟通",replyChoices(
            "我仲未到，到咗再话你知。","我喺 MRT 出口等紧你。","我会迟少少，麻烦你等我一阵。"),
            CantoneseReplyScene("sg_daily_notarrived","朋友问你到了没有，你还在路上。","a","这句说明你还没到，并答应到达后告知。"),
            CantoneseReplyScene("sg_daily_waiting","你已到 MRT 出口，告诉朋友你在这里等。","b","这句告诉对方你正在出口等候。"),
            CantoneseReplyScene("sg_daily_late","你会晚一点到，想请朋友等你一会儿。","c","这句礼貌地说明会迟到并请对方稍等。"))
    ).flatten()

    init {
        check(replies.size==60 && replies.map {it.id}.distinct().size==60)
        check(cantoneseReplyRegions.all {region->replies.count {it.region==region}==15})
        check(replies.all {question->
            question.options.size==3 && question.options.map {it.id}.distinct().size==3 &&
                question.options.any {it.id==question.answerId}
        })
    }

    private fun mission(goal:String,vararg turns:CantoneseGameQuestion)=
        turns.map { it.copy(goal=goal) }

    val task=listOf(
        mission("在车站问路，找到地铁入口并道谢。",
            conversation("task_where","你想去边度呀？","我想去地铁站，唔该。","我想饮冻柠茶。","呢个几多钱？","我今日带咗本书。","「边度」问地点，先告诉对方你的目的地是地铁站。"),
            conversation("task_transport","你想搭地铁定巴士？","我想搭地铁。","我唔识睇书。","有冇热水？","呢份点心好香。","「定」是还是。要找地铁入口，就回答想搭地铁。"),
            conversation("task_thanks","直行到前面就见到入口啦。","好嘅，唔该晒！","我想买两件。","佢喺屋企。","今日星期几？","别人帮忙指路后，说「好嘅」表示听懂了，「唔该晒」表示感谢。")),
        mission("和家人饮茶，点一笼虾饺和两杯水，最后打包。",
            conversation("tea_order","想食啲咩点心呀？","一笼虾饺，唔该。","三碗粥。","两件蛋挞。","一碟肠粉。","「一笼」是用小蒸笼盛的一份。任务里要点的是虾饺。"),
            conversation("tea_water","要几多杯水呀？","两杯，唔该。","两笼。","一杯。","两碟。","听到「几多杯」就用「杯」来数水，要两杯。"),
            conversation("tea_pack","食唔晒嘅点心点算呀？","唔该，帮我打包。","我想加一笼。","喺度食。","有冇暖水？","「食唔晒」是吃不完，要带走就请店员帮忙打包。")),
        mission("在图书馆借两本故事书，问清哪天还。",
            conversation("book_kind","你想借咩书？","我想借故事书。","我要还书。","我想借字典。","我想借漫画。","「借咩书」问借什么种类的书，先说故事书。"),
            conversation("book_count","你想借几多本？","两本。","两张。","两个。","一本。","书的量词是「本」，任务要借两本。"),
            conversation("book_return","两本书都借好啦。你仲想问咩？","请问边日要还书？","有冇位坐？","我想买呢本书。","我唔借啦。","「边日」问哪一天，「还书」说明问的是归还日期。")),
        mission("买三个苹果，问清总价，告诉店员自己带了袋子。",
            conversation("apple_count","你想买几个苹果？","三个，唔该。","三斤。","两个。","三蚊。","苹果按个数买，「三个」说明数量。「三蚊」说的是价格。"),
            conversation("apple_price","三个苹果拣好啦，你想问咩？","一共几多钱？","一个几多钱？","系咩颜色？","点去车站？","「一共」问三个加在一起的价钱。「一个」只问单价。"),
            conversation("apple_bag","使唔使要个袋呀？","唔使啦，我带咗袋。","要两个袋。","我想买橙。","个袋几多钱？","「使唔使」是需不需要，自己带了袋子就说「唔使」。")),
        mission("和同学约好周六上午九点在公园门口见。",
            conversation("park_day","我哋边日去公园？","星期六。","星期五。","星期日。","下昼。","「边日」问哪一天，周六就是星期六。"),
            conversation("park_time","星期六几点见呀？","朝早九点。","夜晚九点。","朝早八点。","下昼两点。","「朝早」是早上，约在上午九点见。"),
            conversation("park_gate","我哋喺边度等？","喺公园门口。","喺屋企。","喺学校门口。","喺车站。","「喺」引出地点，「公园门口」说清等人的具体位置。")),
        mission("上美术课，向同桌借蓝色彩笔，用完归还。",
            conversation("pen_borrow","你冇带彩笔呀？","系呀，可唔可以借支彩笔畀我呀？","我想借尺。","我有好多支。","我唔画啦。","「借支彩笔畀我」是请对方把一支彩笔借给自己。"),
            conversation("pen_color","你想要咩颜色？","蓝色，唔该。","红色。","绿色。","黄色。","「咩颜色」问什么颜色，这次画画需要蓝色。"),
            conversation("pen_back","你画完未呀？","画完啦，还返支笔畀你，唔该！","未画完呀。","我要带返屋企。","可唔可以再借一支？","「还返……畀你」就是说把东西还给你，用完借来的笔要及时归还。")),
        mission("帮家人摆好碗筷，再请大家吃饭。",
            conversation("meal_job","食饭之前，你可以帮手做咩？","我帮手摆碗筷。","我去睇电视。","我去玩。","我去瞓觉。","「帮手」是帮忙，「摆碗筷」就是把碗筷摆好。"),
            conversation("meal_place","碗筷应该摆喺边度？","摆喺饭枱上面。","摆喺书包入面。","摆喺床上面。","摆喺地上。","「饭枱」是餐桌，「上面」说明碗筷要放的位置。"),
            conversation("meal_ready","碗筷摆好啦，你叫大家嚟啦。","大家嚟食饭啦！","大家早唞！","大家快啲走！","听日见！","「嚟」是来，「嚟食饭」是请大家过来吃饭。")),
        mission("放学下雨，找回自己的黄色雨伞，跟同学道别。",
            conversation("rain_look","你搵紧咩呀？","我搵紧把遮。","我喺度睇书。","我搵紧个波。","我等紧人。","「搵紧」是正在找，雨伞在粤语里常叫「遮」。"),
            conversation("rain_yellow","边把遮系你嘅？","黄色嗰把。","红色嗰把。","黑色嗰把。","蓝色嗰把。","「嗰把」是那把，前面加上颜色就能认出自己的伞。"),
            conversation("rain_bye","搵到啦，我哋听日见！","好呀，听日见！","早晨！","我仲搵紧呀。","你叫咩名？","「听日见」就是明天见，同学放学告别时可以这样回应。"))
    ).flatten()

    private val digits=listOf("零","一","二","三","四","五","六","七","八","九")
    private fun number(n:Int):String {
        require(n in 0..99)
        if(n<10)return digits[n]
        val tens=when(n/10) { 1->"十"; 2->"廿"; else->digits[n/10]+"十" }
        return tens+if(n%10==0)"" else digits[n%10]
    }

    // The same numbers drive the spoken price, exact answer (in cents), and explanation.
    val prices=listOf(
        "呢碗面" to 23,"杯饮品" to 15,"呢包饼干" to 8,"呢个橙" to 3,
        "呢支铅笔" to 1,"呢本故事书" to 32,"呢盒彩笔" to 18,"呢个书包" to 65,
        "呢笼虾饺" to 20,"呢件蛋糕" to 12,"呢个水杯" to 25,"呢块擦胶" to 2
    ).flatMap { (item,yuan)->
        listOf(0,1,2,3,4,5,6,7,8,9).map {jiao->
            val whole=if(yuan==2)"两" else number(yuan)
            val fraction=when(jiao){0->"";2->"两毫";else->number(jiao)+"毫"}
            val amount=100L*yuan+10L*jiao
            CantonesePriceQuestion("price_${yuan}_$jiao","$item${whole}蚊$fraction。",amount,
                "「${whole}蚊」是 ${yuan} 元。"+if(jiao==0)"没有报角数，小数部分写 00。"
                else "「$fraction」是 $jiao 角，写在小数点后第一位，合起来是 ${formatAmount(amount)} 元。")
        }
    }

    val times=listOf(
        7 to "起身",8 to "返学",9 to "做早操",10 to "小息",11 to "上美术堂",
        12 to "食晏",13 to "睇书",14 to "上音乐堂",15 to "踢波",16 to "放学",
        18 to "食饭",19 to "听故事"
    ).flatMap { (hour,activity)->
        listOf(0,5,10,15,20,25,30,35,40,45,50,55).map {minute->
            val period=when(hour){in 0..11->"朝早";12->"中午";in 13..17->"下昼";else->"夜晚"}
            val h=if(hour>12)hour-12 else hour
            val hourWord=if(h==2)"两" else number(h)
            val minuteWord=when(minute) {
                0->"正";5->"零五分";30->"半";else->number(minute)+"分"
            }
            val answer=hour*60+minute
            val choices=listOf(answer,answer+60,answer-10,answer+15).map {
                CantoneseGameOption(it.toString(),formatTime(it))
            }
            val hourTip=if(hour>12)"$period${hourWord}点要用 $h 加 12，写成 $hour 点。"
                else "$period${hourWord}点写成 $hour 点。"
            CantoneseGameQuestion("time_$answer","$period${hourWord}点$minuteWord$activity。",choices,
                answer.toString(),hourTip+"「$minuteWord」表示 $minute 分，所以选 ${formatTime(answer)}。")
        }
    }

    fun questions(mode:CantoneseWebsiteGame):List<CantoneseGameQuestion> = when(mode) {
        CantoneseWebsiteGame.REPLY -> replies
        CantoneseWebsiteGame.LISTEN -> listening
        CantoneseWebsiteGame.TASK -> task
        CantoneseWebsiteGame.TIME -> times
    }
}

internal fun formatAmount(minorUnits:Long):String =
    "${minorUnits/100}.${(minorUnits%100).toString().padStart(2,'0')}"

private fun formatTime(minutes:Int):String =
    "%02d:%02d".format(Locale.ROOT,minutes/60,minutes%60)

// Visit every question before starting another cycle. Keep connected dialogues together.
internal fun <T> cantoneseRound(source:List<T>,batch:Int,seed:Int,ordered:Boolean=false):List<T> {
    require(source.isNotEmpty() && source.size%3==0)
    val groups=source.size/3
    val deck=if(ordered)source else source.shuffled(Random(seed+batch/groups))
    return deck.drop((batch%groups)*3).take(3)
}

internal fun CantoneseGameQuestion.displayOptions(seed:Int,batch:Int):List<CantoneseGameOption> =
    options.shuffled(Random(seed+31*batch+id.hashCode()))
