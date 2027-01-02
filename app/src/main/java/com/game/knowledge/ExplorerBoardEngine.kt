package com.game.knowledge

import kotlin.math.abs
import kotlin.random.Random

internal enum class BoardTileKind {
    CAMP, WONDER, TREASURE, COMPASS, QUIZ_SPOT
}

internal enum class BoardDecisionKind {
    BUY, UPGRADE, BUYOUT
}

internal data class BoardTile(
    val index: Int,
    val title: String,
    val icon: String,
    val kind: BoardTileKind,
    val cost: Int = 0,
    val bonus: Int = 0
)

internal data class BoardRoute(
    val id: String,
    val name: String,
    val icon: String,
    val subtitle: String,
    val targetStamps: Int,
    val targetCoins: Int,
    val tiles: List<BoardTile>,
    val preferredDomains: Set<String> = emptySet(),
    val perkLabel: String = ""
)

internal enum class BoardMode { SOLO_AI, FAMILY }

internal enum class BoardPhase {
    READY,
    DECISION,
    FINISHED
}

internal data class BoardPlayer(
    val id: Int,
    val name: String,
    val avatar: String,
    val isAi: Boolean,
    val position: Int = 0,
    val coins: Int = 25,
    val cards: List<Int> = listOf(1, 2)
)

internal data class ExplorerCoachHint(
    val stepIndex: Int,
    val targetKey: String,
    val message: String
)

internal data class ExplorerMechanicTip(
    val id: String,
    val tag: String,
    val message: String
)

internal data class BoardGameState(
    val routeId: String,
    val mode: BoardMode,
    val players: List<BoardPlayer>,
    val currentPlayerIndex: Int = 0,
    val turnNumber: Int = 1,
    val phase: BoardPhase = BoardPhase.READY,
    val decisionKind: BoardDecisionKind = BoardDecisionKind.BUY,
    val owners: Map<Int, Int> = emptyMap(),
    val tileLevels: Map<Int, Int> = emptyMap(),
    val activeQuestionToken: Long? = null,
    val activeQuestionId: String? = null,
    val answeredThisTurn: Boolean = false,
    val winnerId: Int? = null,
    val notice: String = "轮到你啦！先答题领步数卡，或直接选卡出发。",
    val lastMovedPlayerId: Int? = null,
    val lastLandedTile: Int? = null,
    val lastStepsMoved: Int = 0,
    val coachActive: Boolean = false
) {
    val currentPlayer: BoardPlayer get() = players[currentPlayerIndex]
    fun stampsOf(playerId: Int): Int = owners.values.count { it == playerId }
    fun starsOf(playerId: Int): Int = owners.entries.sumOf { (tile, owner) ->
        if (owner == playerId) (tileLevels[tile] ?: 1) else 0
    }
    fun levelOf(tileIndex: Int): Int =
        if (owners.containsKey(tileIndex)) (tileLevels[tileIndex] ?: 1).coerceIn(1, 3) else 0
}

internal object ExplorerRoutes {
    private fun wonder(idx: Int, title: String, icon: String, cost: Int) =
        BoardTile(idx, title, icon, BoardTileKind.WONDER, cost = cost, bonus = maxOf(5, cost / 3))

    private fun camp(idx: Int) = BoardTile(idx, "大本营", "⛺", BoardTileKind.CAMP, bonus = 10)
    private fun treasure(idx: Int, title: String = "宝藏站", bonus: Int = 12) =
        BoardTile(idx, title, "🎁", BoardTileKind.TREASURE, bonus = bonus)
    private fun compass(idx: Int, title: String = "指南针") =
        BoardTile(idx, title, "🧭", BoardTileKind.COMPASS, bonus = 6)
    private fun spot(idx: Int, title: String, icon: String, bonus: Int = 5) =
        BoardTile(idx, title, icon, BoardTileKind.QUIZ_SPOT, bonus = bonus)

    val all: List<BoardRoute> = listOf(
        BoardRoute(
            id = "nature", name = "奇趣自然岛", icon = "🌿",
            subtitle = "收集 3 枚印章或 55 探险币",
            targetStamps = 3, targetCoins = 55,
            preferredDomains = setOf("自然科学", "环境保护"),
            perkLabel = "大本营额外 +5 币",
            tiles = listOf(
                camp(0), wonder(1, "蝴蝶谷", "🦋", 12), spot(2, "小溪边", "💧"),
                treasure(3), wonder(4, "松林营", "🌲", 14), compass(5),
                wonder(6, "珊瑚湾", "🪸", 15), spot(7, "向日葵田", "🌻"),
                treasure(8, "果园站", 10), wonder(9, "熊猫谷", "🐼", 16),
                compass(10), wonder(11, "萤火湖", "✨", 18)
            )
        ),
        BoardRoute(
            id = "poetry", name = "诗词文化街", icon = "🏮",
            subtitle = "收集 4 枚印章或 65 探险币",
            targetStamps = 4, targetCoins = 65,
            preferredDomains = setOf("语文文学", "传统文化", "历史文化"),
            perkLabel = "答题额外 +3 币",
            tiles = listOf(
                camp(0), wonder(1, "春晓亭", "🌸", 14), spot(2, "墨香铺", "🖌️"),
                wonder(3, "黄鹤楼", "🏯", 16), treasure(4), compass(5),
                wonder(6, "静夜台", "🌙", 16), spot(7, "竹林轩", "🎋"),
                wonder(8, "咏鹅池", "🦢", 14), treasure(9, "灯谜坊", 12),
                wonder(10, "桃花渡", "🌺", 18), compass(11),
                wonder(12, "书院门", "📜", 18), spot(13, "古筝阁", "🎶")
            )
        ),
        BoardRoute(
            id = "geography", name = "环球地理港", icon = "🗺️",
            subtitle = "收集 4 枚印章或 70 探险币",
            targetStamps = 4, targetCoins = 70,
            preferredDomains = setOf("地理"),
            perkLabel = "指南针抽 2 张卡",
            tiles = listOf(
                camp(0), wonder(1, "长城驿", "🧱", 16), compass(2),
                wonder(3, "金字塔", "🔺", 18), treasure(4), spot(5, "赤道线", "☀️"),
                wonder(6, "亚马逊", "🌳", 18), compass(7),
                wonder(8, "企鹅岛", "🐧", 16), spot(9, "大峡谷", "⛰️"),
                treasure(10, "航海站", 14), wonder(11, "樱花港", "⛵", 18),
                compass(12), wonder(13, "彩虹湾", "🌈", 20)
            )
        ),
        BoardRoute(
            id = "tech", name = "未来科技城", icon = "🔬",
            subtitle = "收集 5 枚印章或 80 探险币",
            targetStamps = 5, targetCoins = 80,
            preferredDomains = setOf("信息科技", "逻辑与数学"),
            perkLabel = "地标升星半价",
            tiles = listOf(
                camp(0), wonder(1, "火箭台", "🚀", 18), spot(2, "充电站", "⚡"),
                wonder(3, "望远镜", "🔭", 18), treasure(4), compass(5),
                wonder(6, "机器人", "🤖", 20), spot(7, "芯片坊", "💻"),
                wonder(8, "气象站", "🌤️", 16), treasure(9, "能源站", 14),
                wonder(10, "空间站", "🛰️", 22), compass(11),
                wonder(12, "磁浮港", "🚄", 18), spot(13, "风车谷", "🌬️"),
                wonder(14, "潜水艇", "🤿", 20), compass(15)
            )
        ),
        BoardRoute(
            id = "life", name = "生活寻味坊", icon = "🦁",
            subtitle = "收集 5 枚印章或 85 探险币",
            targetStamps = 5, targetCoins = 85,
            preferredDomains = setOf("生活常识", "安全与健康", "艺术体育", "社会与法治"),
            perkLabel = "可收购对手地标",
            tiles = listOf(
                camp(0), wonder(1, "点心楼", "🥟", 16), spot(2, "早茶铺", "🍵"),
                wonder(3, "烧卖摊", "🧺", 16), treasure(4), compass(5),
                wonder(6, "骑楼街", "🏠", 18), spot(7, "花市口", "🌷"),
                wonder(8, "醒狮台", "🦁", 20), treasure(9, "甜品屋", 14),
                wonder(10, "粤剧坊", "🎭", 20), compass(11),
                wonder(12, "渡轮码", "🚢", 18), spot(13, "糖水铺", "🥣"),
                wonder(14, "公园门", "🌳", 18), compass(15)
            )
        ),
        BoardRoute(
            id = "world", name = "万象大环游", icon = "🌍",
            subtitle = "收集 6 枚印章或 100 探险币",
            targetStamps = 6, targetCoins = 100,
            preferredDomains = emptySet(),
            perkLabel = "答题 +2 币 · 可收购",
            tiles = listOf(
                camp(0), wonder(1, "雨林馆", "🦜", 18), spot(2, "云端桥", "☁️"),
                wonder(3, "星河厅", "🌌", 20), treasure(4), compass(5),
                wonder(6, "恐龙谷", "🦕", 20), wonder(7, "诗词园", "📜", 18),
                spot(8, "实验台", "🧪", 6), treasure(9, "灯塔港", 16),
                wonder(10, "火山口", "🌋", 22), compass(11),
                wonder(12, "冰川站", "❄️", 22), wonder(13, "音乐厅", "🎵", 20),
                spot(14, "安全屋", "🛟"), treasure(15, "博物馆", 16),
                wonder(16, "世界门", "🏛️", 24), compass(17)
            )
        )
    )

    fun byId(id: String): BoardRoute = all.firstOrNull { it.id == id } ?: all.first()
}

internal object ExplorerBoardEngine {
    const val QUIZ_REWARD_COINS = 8
    const val MAX_HAND_SIZE = 5

    /** Match route-themed domains strictly within the child's grade-filtered pool. */
    fun routeQuestionPool(route: BoardRoute, basePool: List<KnowledgeQuestion>): List<KnowledgeQuestion> {
        if (route.preferredDomains.isEmpty() || basePool.isEmpty()) return basePool
        val matched = basePool.filter { it.domain in route.preferredDomains }
        return if (matched.size >= 4) matched else basePool
    }

    fun supportsBuyout(route: BoardRoute): Boolean = route.id == "life" || route.id == "world"

    fun quizBonusCoins(route: BoardRoute): Int = when (route.id) {
        "poetry" -> 3
        "world" -> 2
        else -> 0
    }

    fun campBonusCoins(route: BoardRoute, playerStars: Int): Int =
        10 + playerStars * 2 + if (route.id == "nature") 5 else 0

    fun upgradeCost(route: BoardRoute, tile: BoardTile, currentLevel: Int): Int {
        val base = maxOf(6, tile.cost / 2 + (currentLevel - 1) * 4)
        return if (route.id == "tech") maxOf(4, base / 2) else base
    }

    fun buyoutCost(tile: BoardTile, currentLevel: Int): Int =
        tile.cost + (currentLevel - 1) * maxOf(4, tile.cost / 2)

    fun visitFee(tile: BoardTile, currentLevel: Int): Int =
        tile.bonus * currentLevel.coerceIn(1, 3)

    fun earnedStars(route: BoardRoute, turns: Int): Int = when {
        turns <= route.targetStamps + 3 -> 3
        turns <= route.targetStamps + 7 -> 2
        else -> 1
    }

    fun newGame(
        routeId: String,
        mode: BoardMode,
        playerCount: Int = 2,
        coachEnabled: Boolean = routeId == "nature"
    ): BoardGameState {
        val count = if (mode == BoardMode.SOLO_AI) 2 else playerCount.coerceIn(2, 4)
        val avatars = listOf("🦊", "🤖", "🐼", "🐰")
        val names = if (mode == BoardMode.SOLO_AI) {
            listOf("小探险家", "AI 伙伴")
        } else {
            listOf("1号探险家", "2号探险家", "3号探险家", "4号探险家")
        }
        val players = (0 until count).map { idx ->
            BoardPlayer(
                id = idx,
                name = names[idx],
                avatar = if (mode == BoardMode.FAMILY && idx == 1) "🐯" else avatars[idx],
                isAi = mode == BoardMode.SOLO_AI && idx == 1,
                position = 0,
                coins = 25,
                cards = listOf(1, 2)
            )
        }
        return BoardGameState(
            routeId = ExplorerRoutes.byId(routeId).id,
            mode = mode,
            players = players,
            coachActive = coachEnabled && routeId == "nature"
        )
    }

    /** Compute the landing step distance for 1 or 2 selected card indices (supports sum or difference). */
    fun stepValue(cards: List<Int>, selectedIndices: List<Int>, subtract: Boolean = false): Int? {
        if (selectedIndices.isEmpty() || selectedIndices.size > 2) return null
        if (selectedIndices.distinct().size != selectedIndices.size) return null
        if (selectedIndices.any { it !in cards.indices }) return null
        val values = selectedIndices.map { cards[it] }
        return if (values.size == 1) values[0]
        else if (subtract) abs(values[0] - values[1]).takeIf { it > 0 }
        else values[0] + values[1]
    }

    fun previewTile(state: BoardGameState, steps: Int): BoardTile {
        val route = ExplorerRoutes.byId(state.routeId)
        val pos = (state.currentPlayer.position + steps).mod(route.tiles.size)
        return route.tiles[pos]
    }

    fun beginQuestion(state: BoardGameState, questionId: String, token: Long): BoardGameState {
        if (state.phase != BoardPhase.READY || state.answeredThisTurn) return state
        return state.copy(activeQuestionToken = token, activeQuestionId = questionId)
    }

    /** Single-use token verification prevents duplicate rewards from rapid taps or resume replays. */
    fun resolveQuestion(
        state: BoardGameState,
        token: Long,
        correct: Boolean,
        random: Random = Random.Default
    ): Pair<BoardGameState, Boolean> {
        if (state.activeQuestionToken == null || state.activeQuestionToken != token) {
            return state to false
        }
        val cleared = state.copy(activeQuestionToken = null, activeQuestionId = null, answeredThisTurn = true)
        if (!correct) {
            return cleared.copy(notice = "没关系，先用手里的步数卡继续出发吧！") to false
        }
        val route = ExplorerRoutes.byId(cleared.routeId)
        val player = cleared.currentPlayer
        val drawn = random.nextInt(1, 4)
        val updatedCards = if (player.cards.size < MAX_HAND_SIZE) player.cards + drawn else player.cards
        val bonusCardCoins = if (player.cards.size >= MAX_HAND_SIZE) 4 else 0
        val reward = QUIZ_REWARD_COINS + quizBonusCoins(route) + bonusCardCoins
        val updatedPlayer = player.copy(coins = player.coins + reward, cards = updatedCards)
        val updatedPlayers = cleared.players.toMutableList().apply { set(cleared.currentPlayerIndex, updatedPlayer) }
        val notice = if (bonusCardCoins > 0) {
            "答对啦！手牌已满，奖励 +$reward 探险币！"
        } else {
            "答对啦！获得 +$reward 探险币和「${drawn}步」卡！"
        }
        return cleared.copy(players = updatedPlayers, notice = notice) to true
    }

    fun move(
        state: BoardGameState,
        selectedIndices: List<Int>,
        subtract: Boolean = false,
        random: Random = Random.Default
    ): BoardGameState {
        if (state.phase != BoardPhase.READY) return state
        val player = state.currentPlayer
        val steps = stepValue(player.cards, selectedIndices, subtract) ?: return state
        val route = ExplorerRoutes.byId(state.routeId)
        val oldPos = player.position
        val newPos = (oldPos + steps).mod(route.tiles.size)
        val passedCamp = oldPos + steps >= route.tiles.size
        val remainingCards = player.cards.filterIndexed { idx, _ -> idx !in selectedIndices }
        val campDividend = if (passedCamp) campBonusCoins(route, state.starsOf(player.id)) else 0
        var coins = player.coins + campDividend
        var cards = remainingCards
        val tile = route.tiles[newPos]
        val players = state.players.toMutableList()
        var nextPhase = BoardPhase.READY
        var decisionKind = BoardDecisionKind.BUY
        var notice = "${player.name} 前进 $steps 步，来到「${tile.title}」。"
        if (passedCamp) notice += " 路过大本营 +$campDividend 币！"

        when (tile.kind) {
            BoardTileKind.CAMP -> {
                val extra = campBonusCoins(route, state.starsOf(player.id))
                coins += extra
                notice = "${player.name} 回到大本营，获得 +$extra 探险币！"
            }
            BoardTileKind.TREASURE -> {
                coins += tile.bonus
                notice = "${player.name} 打开「${tile.title}」，获得 +${tile.bonus} 探险币！"
            }
            BoardTileKind.COMPASS -> {
                coins += tile.bonus
                val draws = if (route.id == "geography") 2 else 1
                var actual = 0
                repeat(draws) {
                    if (cards.size < MAX_HAND_SIZE) {
                        cards = cards + random.nextInt(1, 4)
                        actual++
                    }
                }
                notice = if (actual > 0) "${player.name} 找到指南针！+${tile.bonus} 币并补抽 $actual 张步数卡！"
                else "${player.name} 找到指南针！+${tile.bonus} 币！"
            }
            BoardTileKind.QUIZ_SPOT -> {
                coins += tile.bonus
                notice = "${player.name} 游览「${tile.title}」，获得 +${tile.bonus} 探险币！"
            }
            BoardTileKind.WONDER -> {
                val ownerId = state.owners[newPos]
                val currentLevel = state.levelOf(newPos)
                when {
                    ownerId == null && coins >= tile.cost -> {
                        nextPhase = BoardPhase.DECISION
                        decisionKind = BoardDecisionKind.BUY
                        notice = "发现「${tile.title}」！花费 ${tile.cost} 币即可收集印章。"
                    }
                    ownerId == null -> {
                        notice = "「${tile.title}」需要 ${tile.cost} 币，当前探险币不足，下次再来！"
                    }
                    ownerId == player.id -> {
                        val upCost = upgradeCost(route, tile, currentLevel)
                        if (currentLevel < 3 && coins >= upCost) {
                            nextPhase = BoardPhase.DECISION
                            decisionKind = BoardDecisionKind.UPGRADE
                            notice = "回到自家「${tile.title}」！花费 $upCost 币可升到 ${currentLevel + 1} 星。"
                        } else {
                            coins += 4
                            notice = "回到自己的「${tile.title}」（${currentLevel}星），打卡 +4 探险币！"
                        }
                    }
                    else -> {
                        val ownerIndex = players.indexOfFirst { it.id == ownerId }
                        val fee = minOf(visitFee(tile, currentLevel), coins)
                        coins -= fee
                        if (ownerIndex >= 0) {
                            players[ownerIndex] = players[ownerIndex].copy(coins = players[ownerIndex].coins + fee)
                        }
                        val ownerName = players.getOrNull(ownerIndex)?.name ?: "伙伴"
                        val buyPrice = buyoutCost(tile, currentLevel)
                        if (supportsBuyout(route) && coins >= buyPrice) {
                            nextPhase = BoardPhase.DECISION
                            decisionKind = BoardDecisionKind.BUYOUT
                            notice = "付给 $ownerName 导览费 $fee 币；还可花 $buyPrice 币收购「${tile.title}」！"
                        } else {
                            notice = "参观 $ownerName 的「${tile.title}」（${currentLevel}星），支付导览费 $fee 币。"
                        }
                    }
                }
            }
        }

        players[state.currentPlayerIndex] = player.copy(position = newPos, coins = coins, cards = cards)
        val moved = state.copy(
            players = players,
            phase = nextPhase,
            decisionKind = decisionKind,
            notice = notice,
            lastMovedPlayerId = player.id,
            lastLandedTile = newPos,
            lastStepsMoved = steps
        )
        return checkVictoryOrAdvance(moved, advanceNow = nextPhase == BoardPhase.READY)
    }

    fun decideWonder(state: BoardGameState, accept: Boolean): BoardGameState {
        if (state.phase != BoardPhase.DECISION) return state
        val route = ExplorerRoutes.byId(state.routeId)
        val player = state.currentPlayer
        val tile = route.tiles[player.position]
        if (tile.kind != BoardTileKind.WONDER) {
            return checkVictoryOrAdvance(state.copy(phase = BoardPhase.READY), advanceNow = true)
        }
        val players = state.players.toMutableList()
        val next = when (state.decisionKind) {
            BoardDecisionKind.BUY -> {
                if (accept && !state.owners.containsKey(tile.index) && player.coins >= tile.cost) {
                    players[state.currentPlayerIndex] = player.copy(coins = player.coins - tile.cost)
                    state.copy(
                        players = players,
                        owners = state.owners + (tile.index to player.id),
                        tileLevels = state.tileLevels + (tile.index to 1),
                        phase = BoardPhase.READY,
                        notice = "${player.name} 收集了「${tile.title}」奇观印章！",
                        coachActive = false
                    )
                } else {
                    state.copy(phase = BoardPhase.READY, notice = "${player.name} 先路过了「${tile.title}」。")
                }
            }
            BoardDecisionKind.UPGRADE -> {
                val curLevel = state.levelOf(tile.index)
                val upCost = upgradeCost(route, tile, curLevel)
                if (accept && state.owners[tile.index] == player.id && curLevel in 1..2 && player.coins >= upCost) {
                    players[state.currentPlayerIndex] = player.copy(coins = player.coins - upCost)
                    state.copy(
                        players = players,
                        tileLevels = state.tileLevels + (tile.index to (curLevel + 1)),
                        phase = BoardPhase.READY,
                        notice = "${player.name} 将「${tile.title}」升至 ${curLevel + 1} 星！分红与导览费提升！"
                    )
                } else {
                    players[state.currentPlayerIndex] = player.copy(coins = player.coins + 4)
                    state.copy(
                        players = players,
                        phase = BoardPhase.READY,
                        notice = "${player.name} 在「${tile.title}」打卡 +4 探险币。"
                    )
                }
            }
            BoardDecisionKind.BUYOUT -> {
                val curLevel = state.levelOf(tile.index)
                val prevOwner = state.owners[tile.index]
                val price = buyoutCost(tile, curLevel)
                if (accept && prevOwner != null && prevOwner != player.id && player.coins >= price) {
                    players[state.currentPlayerIndex] = player.copy(coins = player.coins - price)
                    val prevIdx = players.indexOfFirst { it.id == prevOwner }
                    if (prevIdx >= 0) {
                        players[prevIdx] = players[prevIdx].copy(coins = players[prevIdx].coins + price)
                    }
                    state.copy(
                        players = players,
                        owners = state.owners + (tile.index to player.id),
                        phase = BoardPhase.READY,
                        notice = "${player.name} 成功收购「${tile.title}」（${curLevel}星）！"
                    )
                } else {
                    state.copy(phase = BoardPhase.READY, notice = "${player.name} 没有收购「${tile.title}」。")
                }
            }
        }
        return checkVictoryOrAdvance(next, advanceNow = true)
    }

    fun passTurn(state: BoardGameState): BoardGameState {
        if (state.phase != BoardPhase.READY) return state
        return checkVictoryOrAdvance(
            state.copy(notice = "${state.currentPlayer.name} 休整一回合。"),
            advanceNow = true
        )
    }

    private fun checkVictoryOrAdvance(state: BoardGameState, advanceNow: Boolean): BoardGameState {
        val route = ExplorerRoutes.byId(state.routeId)
        val winner = state.players.firstOrNull { p ->
            state.stampsOf(p.id) >= route.targetStamps || p.coins >= route.targetCoins
        }
        if (winner != null) {
            return state.copy(
                phase = BoardPhase.FINISHED,
                winnerId = winner.id,
                notice = "🎉 ${winner.name} 达成探险目标，赢得「${route.name}」！",
                coachActive = false
            )
        }
        if (!advanceNow) return state
        val nextIdx = (state.currentPlayerIndex + 1) % state.players.size
        val nextTurn = if (nextIdx == 0) state.turnNumber + 1 else state.turnNumber
        val refreshedPlayers = state.players.toMutableList()
        val nextPlayer = refreshedPlayers[nextIdx]
        if (nextPlayer.cards.isEmpty()) {
            refreshedPlayers[nextIdx] = nextPlayer.copy(cards = listOf(1, 2))
        }
        return state.copy(
            players = refreshedPlayers,
            currentPlayerIndex = nextIdx,
            turnNumber = nextTurn,
            answeredThisTurn = false,
            activeQuestionToken = null,
            activeQuestionId = null,
            decisionKind = BoardDecisionKind.BUY
        )
    }

    fun explorerCoachStep(state: BoardGameState, selectedCardCount: Int): ExplorerCoachHint? {
        if (!state.coachActive || state.phase == BoardPhase.FINISHED || state.currentPlayer.isAi) return null
        return when {
            state.phase == BoardPhase.DECISION ->
                ExplorerCoachHint(4, "board_buy", "点「收集印章」拿下你的第一个地标！")
            !state.answeredThisTurn ->
                ExplorerCoachHint(1, "board_quiz", "先点「答题领步数卡」，答对赚探险币！")
            selectedCardCount == 0 ->
                ExplorerCoachHint(2, "board_card_0", "点一张步数卡，看看能走到哪一格。")
            else ->
                ExplorerCoachHint(3, "board_depart", "点「出发」移动棋子去探索地标！")
        }
    }

    /** Non-blocking one-time contextual tips inspired by Math Planet's orbitMechanicTip. */
    fun explorerMechanicTip(state: BoardGameState, dismissed: Set<String> = emptySet()): ExplorerMechanicTip? {
        if (state.coachActive || state.phase == BoardPhase.FINISHED || state.currentPlayer.isAi) return null
        val candidates = buildList {
            if (state.phase == BoardPhase.DECISION && state.decisionKind == BoardDecisionKind.UPGRADE) {
                add(ExplorerMechanicTip("tip_upgrade", "升星", "回到自家地标啦！升星可提高导览费与过营分红。"))
            }
            if (state.phase == BoardPhase.DECISION && state.decisionKind == BoardDecisionKind.BUYOUT) {
                add(ExplorerMechanicTip("tip_buyout", "收购", "本路线支持收购！可以花探险币买下对手地标。"))
            }
            if (state.phase == BoardPhase.READY && state.routeId != "nature" &&
                state.turnNumber == 1 && state.currentPlayer.cards.size >= 2
            ) {
                add(ExplorerMechanicTip("tip_combo", "加减步", "选 2 张步数卡可相加或相减，精准踩中目标格！"))
            }
        }
        return candidates.firstOrNull { it.id !in dismissed }
    }
}
