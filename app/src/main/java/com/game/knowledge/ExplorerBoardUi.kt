package com.game.knowledge

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.random.Random

private val PlayerColors = listOf(
    Color(0xFF138F95),
    Color(0xFFFF8A50),
    Color(0xFF5D7DF2),
    Color(0xFF8C5AD8)
)

private data class BoardThemeLook(
    val boardBg: Color,
    val boardBorder: Color,
    val tileNeutral: Color,
    val accent: Color
)

private fun routeTheme(routeId: String): BoardThemeLook = when (routeId) {
    "nature" -> BoardThemeLook(Color(0xFFE6F6EC), Color(0xFFBFE2CE), Color(0xFFF3FBF6), Color(0xFF1B8F6A))
    "poetry" -> BoardThemeLook(Color(0xFFFDF0E3), Color(0xFFE6C2A3), Color(0xFFFFF8F0), Color(0xFFB64531))
    "geography" -> BoardThemeLook(Color(0xFFE3F1FC), Color(0xFFB3D3EE), Color(0xFFF2F9FF), Color(0xFF1E6FA8))
    "tech" -> BoardThemeLook(Color(0xFFEDE9FC), Color(0xFFC5BBE8), Color(0xFFF6F4FF), Color(0xFF5B4BB7))
    "life" -> BoardThemeLook(Color(0xFFFFF2DF), Color(0xFFEBD0A4), Color(0xFFFFFAF0), Color(0xFFC46D1B))
    else -> BoardThemeLook(Color(0xFFE7EFFA), Color(0xFFBACAE8), Color(0xFFF4F7FD), Color(0xFF335599))
}

@Composable
private fun Modifier.coachPulse(active: Boolean): Modifier {
    if (!active) return this
    val transition = rememberInfiniteTransition(label = "coach")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(720), RepeatMode.Reverse),
        label = "pulseAlpha"
    )
    return this.border(3.dp, Color(0xFFFFC107).copy(alpha = alpha), RoundedCornerShape(18.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExplorerBoardScreen(
    questionPool: List<KnowledgeQuestion>,
    store: ExplorerBoardStore,
    narrator: MandarinNarrator,
    onOpenSettings: () -> Unit = {},
    onBack: () -> Unit
) {
    val feedback = LocalKidFeedback.current
    val journal = LocalJournal.current
    var archive by remember { mutableStateOf(store.load()) }
    var activeState by remember { mutableStateOf<BoardGameState?>(null) }
    var selectedMode by remember { mutableStateOf(BoardMode.SOLO_AI) }
    var familyCount by remember { mutableIntStateOf(2) }
    var showHelp by remember { mutableStateOf(false) }
    var pendingRestartRoute by remember { mutableStateOf<String?>(null) }

    fun persist(next: BoardGameState) {
        activeState = next
        val updatedGames = archive.savedGames.toMutableMap()
        var cleared = archive.clearedRoutes
        var best = archive.bestTurns
        var bestStars = archive.bestStars
        if (next.phase == BoardPhase.FINISHED) {
            updatedGames.remove(next.routeId)
            val humanWon = next.winnerId == 0 || next.mode == BoardMode.FAMILY
            if (humanWon) {
                val route = ExplorerRoutes.byId(next.routeId)
                cleared = cleared + next.routeId
                val prevBest = best[next.routeId]
                if (prevBest == null || next.turnNumber < prevBest) {
                    best = best + (next.routeId to next.turnNumber)
                }
                val stars = ExplorerBoardEngine.earnedStars(route, next.turnNumber)
                val prevStars = bestStars[next.routeId] ?: 0
                if (stars > prevStars) {
                    bestStars = bestStars + (next.routeId to stars)
                }
            }
        } else {
            updatedGames[next.routeId] = next
        }
        archive = store.save(
            archive.copy(clearedRoutes = cleared, bestTurns = best, bestStars = bestStars, savedGames = updatedGames)
        )
    }

    val current = activeState
    if (current == null) {
        BackHandler {
            when {
                showHelp -> showHelp = false
                pendingRestartRoute != null -> pendingRestartRoute = null
                else -> onBack()
            }
        }
        ExplorerBoardLobby(
            archive = archive,
            selectedMode = selectedMode,
            familyCount = familyCount,
            onModeChange = { selectedMode = it },
            onFamilyCountChange = { familyCount = it },
            onShowHelp = { showHelp = true },
            onOpenSettings = onOpenSettings,
            onBack = onBack,
            onStartRoute = { routeId, resume ->
                if (!resume && archive.savedGames.containsKey(routeId)) {
                    pendingRestartRoute = routeId
                } else {
                    val state = if (resume && archive.savedGames.containsKey(routeId)) {
                        archive.savedGames.getValue(routeId)
                    } else {
                        ExplorerBoardEngine.newGame(routeId, selectedMode, familyCount, coachEnabled = routeId == "nature")
                    }
                    persist(state)
                }
            }
        )
    } else {
        ExplorerBoardActiveGame(
            initialState = current,
            questionPool = questionPool,
            narrator = narrator,
            onStateChange = ::persist,
            onExitToLobby = {
                persist(it)
                activeState = null
            },
            onRestart = {
                val fresh = ExplorerBoardEngine.newGame(
                    current.routeId, current.mode, current.players.size, coachEnabled = current.routeId == "nature"
                )
                persist(fresh)
            },
            onOpenHelp = { showHelp = true },
            onOpenSettings = onOpenSettings,
            onAnswerLogged = { q, correct ->
                if (current.mode == BoardMode.SOLO_AI) {
                    journal?.answer(q.id, correct, q.domain)
                }
            },
            feedback = feedback
        )
    }

    pendingRestartRoute?.let { routeId ->
        val route = ExplorerRoutes.byId(routeId)
        KnowledgeDialog(onDismissRequest = { pendingRestartRoute = null }) {
            StoryCard(Modifier.fillMaxWidth(), PaleMint) {
                PinyinText("重新开始「${route.name}」？", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Ink)
                PinyinText("这会覆盖该路线尚未完成的进度，其他路线和最佳纪录不受影响。", color = Ink, fontSize = 14.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KidPill("取消", { pendingRestartRoute = null }, Modifier.weight(1f))
                    KidPill("确认重开", {
                        pendingRestartRoute = null
                        val fresh = ExplorerBoardEngine.newGame(
                            routeId, selectedMode, familyCount, coachEnabled = routeId == "nature"
                        )
                        persist(fresh)
                    }, Modifier.weight(1f), color = Color(0xFFFFDBCA))
                }
            }
        }
    }

    if (showHelp) {
        var expanded by remember { mutableStateOf(false) }
        KnowledgeDialog(onDismissRequest = { showHelp = false }) {
            StoryCard(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), PaleMint) {
                PinyinText("🗺️ 环游探险棋 · 速览", fontSize = 21.sp, fontWeight = FontWeight.Black, color = Ink)
                PinyinText("1️⃣ 答题领步数卡：每回合答一题赚探险币并抽卡。", color = Ink, fontSize = 15.sp)
                PinyinText("2️⃣ 选卡走棋：点 1 张卡，或选 2 张卡相加/相减预览落点。", color = Ink, fontSize = 15.sp)
                PinyinText("3️⃣ 收集印章升星：买地标得 1 星，再回到自家地标可升星！", color = Ink, fontSize = 15.sp)
                KidLink(if (expanded) "▾ 收起细则" else "▸ 更多细则", { expanded = !expanded })
                if (expanded) {
                    PinyinText(
                        "• 每条路线拥有专属百科题域与路线加成。\n" +
                            "• 路过大本营自动领分红（基础 10 币 + 自家每颗星 2 币）。\n" +
                            "• 「生活寻味坊」「万象大环游」支持付导览费后收购对手地标。\n" +
                            "• 轻点棋盘任意格子可查看地标详情、星级与导览费。\n" +
                            "• 2～4 人家庭同屏模式不会写入孩子的个人学习统计。",
                        color = Ink.copy(alpha = 0.85f), fontSize = 13.sp, lineHeight = 20.sp
                    )
                }
                LargeAction("开始探险", { showHelp = false }, Modifier.fillMaxWidth(), Sea)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExplorerBoardLobby(
    archive: ExplorerBoardArchive,
    selectedMode: BoardMode,
    familyCount: Int,
    onModeChange: (BoardMode) -> Unit,
    onFamilyCountChange: (Int) -> Unit,
    onShowHelp: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    onStartRoute: (String, Boolean) -> Unit
) {
    val totalStars = archive.bestStars.values.sum()
    val maxStars = ExplorerRoutes.all.size * 3
    AdaptiveMenuBox { maxWidth, maxHeight ->
        val wide = ResponsiveWindowPolicy.tabletLandscape(maxWidth.value, maxHeight.value)
        Column(
            Modifier.fillMaxSize().padding(horizontal = if (wide) 22.dp else 15.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TopLine("🗺️ 环游探险棋", onBack, "⭐ $totalStars/$maxStars")
            StoryCard(Modifier.fillMaxWidth(), Color(0xFFFFF4DF)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SelectPill("🤖 单人对战 AI", selectedMode == BoardMode.SOLO_AI) { onModeChange(BoardMode.SOLO_AI) }
                        SelectPill("👨‍👩‍👧‍👦 家人同屏", selectedMode == BoardMode.FAMILY) { onModeChange(BoardMode.FAMILY) }
                        if (selectedMode == BoardMode.FAMILY) {
                            listOf(2, 3, 4).forEach { n ->
                                SelectPill("${n}人", familyCount == n) { onFamilyCountChange(n) }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        KidLink("⚙️ 题库", onOpenSettings)
                        KidLink("❓ 怎么玩", onShowHelp)
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val rows = ExplorerRoutes.all.chunked(if (wide) 2 else 1)
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { route ->
                            val saved = archive.savedGames[route.id]
                            val cleared = route.id in archive.clearedRoutes
                            val best = archive.bestTurns[route.id]
                            val stars = archive.bestStars[route.id] ?: 0
                            val theme = routeTheme(route.id)
                            val tag = when {
                                cleared && best != null -> "${"⭐".repeat(stars)} 已通关 · 最佳 ${best} 回合"
                                cleared -> "🏆 已通关"
                                route.id == "nature" -> "✨ 含新手引导"
                                else -> "📍 ${route.tiles.size} 格环游"
                            }
                            StoryCard(Modifier.weight(1f), if (cleared) PaleMint else Color.White) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                                            .background(theme.boardBg)
                                            .border(1.5.dp, theme.boardBorder, RoundedCornerShape(14.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PinyinText(route.icon, fontSize = 28.sp)
                                    }
                                    Column(Modifier.weight(1f)) {
                                        PinyinText(route.name, fontSize = 18.sp, fontWeight = FontWeight.Black, color = Ink)
                                        PinyinText(route.subtitle, fontSize = 13.sp, color = Ink.copy(alpha = 0.8f))
                                        PinyinText("加成：${route.perkLabel}", fontSize = 12.sp, color = theme.accent, fontWeight = FontWeight.Bold)
                                        PinyinText(tag, fontSize = 12.sp, color = Sea, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (saved != null) {
                                        LargeAction("继续游戏", { onStartRoute(route.id, true) }, Modifier.weight(1f), theme.accent)
                                        KidPill("重开", { onStartRoute(route.id, false) }, color = Color(0xFFFFECD0))
                                    } else {
                                        LargeAction("开始探险", { onStartRoute(route.id, false) }, Modifier.fillMaxWidth(), theme.accent)
                                    }
                                }
                            }
                        }
                        if (wide && row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExplorerBoardActiveGame(
    initialState: BoardGameState,
    questionPool: List<KnowledgeQuestion>,
    narrator: MandarinNarrator,
    onStateChange: (BoardGameState) -> Unit,
    onExitToLobby: (BoardGameState) -> Unit,
    onRestart: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenSettings: () -> Unit,
    onAnswerLogged: (KnowledgeQuestion, Boolean) -> Unit,
    feedback: KidFeedback?
) {
    var state by remember(initialState.routeId, initialState.mode, initialState.players.size) { mutableStateOf(initialState) }
    val route = remember(state.routeId) { ExplorerRoutes.byId(state.routeId) }
    val theme = remember(state.routeId) { routeTheme(state.routeId) }
    val scopedPool = remember(route, questionPool) { ExplorerBoardEngine.routeQuestionPool(route, questionPool) }
    val tapGuard = remember(state.routeId) { TapGuard() }
    var selectedIndices by remember(state.currentPlayerIndex, state.turnNumber) { mutableStateOf<List<Int>>(emptyList()) }
    var subtractMode by remember(state.currentPlayerIndex, state.turnNumber) { mutableStateOf(false) }
    var activeQuestion by remember { mutableStateOf<KnowledgeQuestion?>(null) }
    var questionChoice by remember { mutableStateOf<String?>(null) }
    var inspectedTile by remember { mutableStateOf<BoardTile?>(null) }
    var showPause by remember { mutableStateOf(false) }
    var confirmRestart by remember { mutableStateOf(false) }
    var showCoachComplete by remember { mutableStateOf(false) }
    var prevCoachActive by remember { mutableStateOf(initialState.coachActive) }
    var dismissedTips by remember { mutableStateOf<Set<String>>(emptySet()) }

    // Animated pawn hopping state so children watch their explorer step tile-by-tile
    var animPlayerId by remember { mutableStateOf<Int?>(null) }
    var animPos by remember { mutableStateOf<Int?>(null) }
    var isMoving by remember { mutableStateOf(false) }

    fun applyState(next: BoardGameState) {
        if (prevCoachActive && !next.coachActive && next.phase != BoardPhase.FINISHED) {
            showCoachComplete = true
        }
        prevCoachActive = next.coachActive
        state = next
        onStateChange(next)
    }

    suspend fun animateMove(playerId: Int, fromPos: Int, steps: Int) {
        isMoving = true
        animPlayerId = playerId
        val total = route.tiles.size
        for (hop in 1..steps) {
            animPos = (fromPos + hop).mod(total)
            feedback?.cue(KnowledgeCue.STEP)
            delay(165L)
        }
        animPlayerId = null
        animPos = null
        isMoving = false
    }

    // Intercept system back cleanly: close overlays -> pause menu -> lobby
    BackHandler {
        when {
            confirmRestart -> confirmRestart = false
            activeQuestion != null && questionChoice != null -> { activeQuestion = null; questionChoice = null }
            activeQuestion != null -> Unit
            inspectedTile != null -> inspectedTile = null
            showPause -> showPause = false
            else -> showPause = true
        }
    }

    LaunchedEffect(showCoachComplete) {
        if (showCoachComplete) {
            delay(1600L)
            showCoachComplete = false
        }
    }

    LaunchedEffect(state.phase) {
        if (state.phase == BoardPhase.FINISHED) {
            feedback?.cue(KnowledgeCue.VICTORY)
        }
    }

    // Automated turn for AI Explorer
    LaunchedEffect(state.currentPlayerIndex, state.phase, state.turnNumber, showPause, isMoving) {
        val player = state.currentPlayer
        if (!player.isAi || state.phase == BoardPhase.FINISHED || showPause || isMoving) return@LaunchedEffect
        delay(600L)
        if (state.phase == BoardPhase.DECISION) {
            val tile = route.tiles[player.position]
            val accept = when (state.decisionKind) {
                BoardDecisionKind.BUY -> player.coins >= tile.cost
                BoardDecisionKind.UPGRADE -> player.coins >= ExplorerBoardEngine.upgradeCost(route, tile, state.levelOf(tile.index))
                BoardDecisionKind.BUYOUT -> player.coins >= ExplorerBoardEngine.buyoutCost(tile, state.levelOf(tile.index)) + 10
            }
            val next = ExplorerBoardEngine.decideWonder(state, accept)
            if (accept) feedback?.cue(KnowledgeCue.BADGE)
            applyState(next)
            return@LaunchedEffect
        }
        if (state.phase == BoardPhase.READY) {
            var working = state
            if (!working.answeredThisTurn) {
                val token = System.nanoTime()
                working = ExplorerBoardEngine.beginQuestion(working, "ai", token)
                val correct = Random.nextDouble() < 0.78
                val (resolved, awarded) = ExplorerBoardEngine.resolveQuestion(working, token, correct)
                if (awarded) feedback?.cue(KnowledgeCue.COIN)
                working = resolved
                applyState(working)
                delay(500L)
            }
            val currentPlayer = working.currentPlayer
            if (currentPlayer.cards.isNotEmpty()) {
                val steps = ExplorerBoardEngine.stepValue(currentPlayer.cards, listOf(0)) ?: 1
                val fromPos = currentPlayer.position
                val next = ExplorerBoardEngine.move(working, listOf(0))
                animateMove(currentPlayer.id, fromPos, steps)
                applyState(next)
            } else {
                applyState(ExplorerBoardEngine.passTurn(working))
            }
        }
    }

    var pendingHumanMove by remember { mutableStateOf<Triple<Int, Int, BoardGameState>?>(null) }
    LaunchedEffect(pendingHumanMove) {
        val pending = pendingHumanMove ?: return@LaunchedEffect
        val (playerId, fromPos, nextState) = pending
        val steps = nextState.lastStepsMoved.coerceAtLeast(1)
        animateMove(playerId, fromPos, steps)
        pendingHumanMove = null
        applyState(nextState)
    }

    val currentPlayer = state.currentPlayer
    val coach = ExplorerBoardEngine.explorerCoachStep(state, selectedIndices.size)
    val mechanicTip = if (coach == null) ExplorerBoardEngine.explorerMechanicTip(state, dismissedTips) else null
    val stepDistance = ExplorerBoardEngine.stepValue(currentPlayer.cards, selectedIndices, subtractMode)
    val previewTile = stepDistance?.let { ExplorerBoardEngine.previewTile(state, it) }

    BoxWithConstraints(
        Modifier.fillMaxSize().safeDrawingPadding()
            .tapGuardBoundary(tapGuard) { Triple(state.phase, state.currentPlayerIndex, activeQuestion?.id) }
    ) {
        val wide = ResponsiveWindowPolicy.tabletLandscape(maxWidth.value, maxHeight.value)
        Column(
            Modifier.fillMaxSize().padding(horizontal = if (wide) 18.dp else 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KidPill("⏸ 暂停", { showPause = true })
                PinyinText(
                    "${route.icon} ${route.name}",
                    color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Black,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                )
                AnimatedHudBadge("🚩", "第${state.turnNumber}回合", state.turnNumber, state.currentPlayerIndex, Color(0xFFEAF3FF))
                AnimatedHudBadge("💰", "${currentPlayer.coins}", currentPlayer.coins, state.currentPlayerIndex, Color(0xFFFFF2CC))
                AnimatedHudBadge("🏅", "${state.stampsOf(currentPlayer.id)}/${route.targetStamps}", state.stampsOf(currentPlayer.id), state.currentPlayerIndex, PaleMint)
            }

            if (coach != null) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFFFF4C2)).border(1.5.dp, Color(0xFFFFC107), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PinyinText("💡 第${coach.stepIndex}/4步：${coach.message}", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    KidLink("跳过", { applyState(state.copy(coachActive = false)) })
                }
            } else if (showCoachComplete) {
                PinyinText("🎉 学会啦！开始自由环游吧！", color = Sea, fontSize = 14.sp, fontWeight = FontWeight.Black)
            } else if (mechanicTip != null) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(SoftBlue).border(1.dp, Color(0xFFB3D3EE), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PinyinText("💡 ${mechanicTip.tag}：${mechanicTip.message}", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    KidLink("知道了", { dismissedTips = dismissedTips + mechanicTip.id })
                }
            }

            val controlsContent: @Composable () -> Unit = {
                PlayerLedgerRow(state, route)
                PinyinText(state.notice, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp)
                BoardControls(
                    state = state,
                    route = route,
                    theme = theme,
                    enabled = !isMoving && !showPause,
                    selectedIndices = selectedIndices,
                    subtractMode = subtractMode,
                    stepDistance = stepDistance,
                    previewTile = previewTile,
                    coachTarget = coach?.targetKey,
                    onToggleCard = { idx ->
                        selectedIndices = when {
                            idx in selectedIndices -> selectedIndices - idx
                            selectedIndices.size < 2 -> selectedIndices + idx
                            else -> listOf(selectedIndices.last(), idx)
                        }
                    },
                    onToggleSubtract = { subtractMode = !subtractMode },
                    onOpenQuestion = {
                        if (scopedPool.isNotEmpty() && !state.answeredThisTurn && !state.currentPlayer.isAi && !isMoving) {
                            val q = scopedPool.random()
                            val token = System.nanoTime()
                            applyState(ExplorerBoardEngine.beginQuestion(state, q.id, token))
                            questionChoice = null
                            activeQuestion = q
                        }
                    },
                    onDepart = {
                        if (!isMoving && stepDistance != null) {
                            val fromPos = state.currentPlayer.position
                            val pId = state.currentPlayer.id
                            val next = ExplorerBoardEngine.move(state, selectedIndices, subtractMode)
                            selectedIndices = emptyList()
                            subtractMode = false
                            pendingHumanMove = Triple(pId, fromPos, next)
                        }
                    },
                    onDecideWonder = { accept ->
                        if (accept) feedback?.cue(KnowledgeCue.BADGE)
                        applyState(ExplorerBoardEngine.decideWonder(state, accept))
                    },
                    onRestart = { confirmRestart = true },
                    onExit = { onExitToLobby(state) }
                )
            }

            if (wide) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ExplorerLoopBoard(
                        route, theme, state, previewTile?.index,
                        animPlayerId = animPlayerId, animPos = animPos,
                        onTileClick = { inspectedTile = it },
                        modifier = Modifier.weight(1.15f).fillMaxHeight()
                    )
                    StoryCard(Modifier.weight(0.85f).fillMaxHeight(), Color.White) {
                        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            controlsContent()
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExplorerLoopBoard(
                        route, theme, state, previewTile?.index,
                        animPlayerId = animPlayerId, animPos = animPos,
                        onTileClick = { inspectedTile = it },
                        modifier = Modifier.fillMaxWidth().height(275.dp)
                    )
                    StoryCard(Modifier.fillMaxWidth(), Color.White) {
                        controlsContent()
                    }
                }
            }
        }
    }

    // Tile inspect dialog (read-only, never mutates game state)
    inspectedTile?.let { tile ->
        val ownerId = state.owners[tile.index]
        val level = state.levelOf(tile.index)
        val ownerName = ownerId?.let { id -> state.players.firstOrNull { it.id == id }?.name }
        KnowledgeDialog(onDismissRequest = { inspectedTile = null }) {
            StoryCard(Modifier.fillMaxWidth(), PaleMint) {
                PinyinText("${tile.icon} ${tile.title}", fontSize = 21.sp, fontWeight = FontWeight.Black, color = Ink)
                when (tile.kind) {
                    BoardTileKind.CAMP -> PinyinText("经过或停留可领大本营分红（基础 10 币 + 自家每星 2 币）。${if (route.id == "nature") " 本路线额外 +5 币！" else ""}", color = Ink, fontSize = 14.sp)
                    BoardTileKind.TREASURE -> PinyinText("停留即可打开宝藏站，获得 +${tile.bonus} 探险币。", color = Ink, fontSize = 14.sp)
                    BoardTileKind.COMPASS -> PinyinText("停留获得 +${tile.bonus} 币并补抽 ${if (route.id == "geography") 2 else 1} 张步数卡。", color = Ink, fontSize = 14.sp)
                    BoardTileKind.QUIZ_SPOT -> PinyinText("风景打卡点，停留获得 +${tile.bonus} 探险币。", color = Ink, fontSize = 14.sp)
                    BoardTileKind.WONDER -> {
                        if (ownerName == null) {
                            PinyinText("奇观地标 · 尚未归属\n收集印章花费：${tile.cost} 币\n1星导览费：${tile.bonus} 币", color = Ink, fontSize = 14.sp, lineHeight = 22.sp)
                        } else {
                            val stars = "★".repeat(level)
                            val fee = ExplorerBoardEngine.visitFee(tile, level)
                            val upCost = ExplorerBoardEngine.upgradeCost(route, tile, level)
                            val buyCost = ExplorerBoardEngine.buyoutCost(tile, level)
                            PinyinText(
                                "归属：$ownerName（$stars）\n当前导览费：$fee 币\n" +
                                    (if (level < 3) "升至 ${level + 1} 星费用：$upCost 币\n" else "已升至满星！\n") +
                                    (if (ExplorerBoardEngine.supportsBuyout(route)) "收购价格：$buyCost 币" else ""),
                                color = Ink, fontSize = 14.sp, lineHeight = 22.sp
                            )
                        }
                    }
                }
                LargeAction("知道了", { inspectedTile = null }, Modifier.fillMaxWidth(), Sea)
            }
        }
    }

    // Pause dialog
    if (showPause) {
        KnowledgeDialog(onDismissRequest = { showPause = false }) {
            StoryCard(Modifier.fillMaxWidth(), PaleMint) {
                PinyinText("⏸ 暂停探险", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Ink)
                PinyinText("${route.icon} ${route.name} · 第 ${state.turnNumber} 回合", color = Sea, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                LargeAction("▶ 继续探险", { showPause = false }, Modifier.fillMaxWidth(), Sea)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KidPill("❓ 怎么玩", { showPause = false; onOpenHelp() }, Modifier.weight(1f))
                    KidPill("⚙️ 题库设置", { showPause = false; onOpenSettings() }, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KidPill("🔄 重新开始", { showPause = false; confirmRestart = true }, Modifier.weight(1f), color = Color(0xFFFFECD0))
                    KidPill("💾 保存返回", { showPause = false; onExitToLobby(state) }, Modifier.weight(1f))
                }
            }
        }
    }

    // Spatially offset 2-step restart confirmation
    if (confirmRestart) {
        KnowledgeDialog(onDismissRequest = { confirmRestart = false }) {
            StoryCard(Modifier.fillMaxWidth(), PaleMint) {
                PinyinText("确认重新开始？", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Ink)
                PinyinText("当前这局「${route.name}」的棋子与印章将被清空。", color = Ink, fontSize = 14.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KidPill("先不重开", { confirmRestart = false }, Modifier.weight(1f))
                    KidPill("确认重开", {
                        confirmRestart = false
                        selectedIndices = emptyList()
                        subtractMode = false
                        onRestart()
                    }, Modifier.weight(1f), color = Color(0xFFFFDBCA))
                }
            }
        }
    }

    activeQuestion?.let { q ->
        val options = remember(q.id) { q.options.shuffled() }
        val quizBonus = ExplorerBoardEngine.quizBonusCoins(route)
        KnowledgeDialog(onDismissRequest = {
            if (questionChoice != null) {
                activeQuestion = null
                questionChoice = null
            }
        }) {
            StoryCard(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), Color.White) {
                PinyinText(
                    "🧩 ${q.domain} · 答题领卡（+${ExplorerBoardEngine.QUIZ_REWARD_COINS + quizBonus}币）",
                    color = theme.accent, fontSize = 14.sp, fontWeight = FontWeight.Black
                )
                PinyinText(q.question, color = Ink, fontSize = 19.sp, lineHeight = 27.sp, fontWeight = FontWeight.Black)
                options.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { opt ->
                            ChoiceButton(
                                label = opt,
                                selected = if (questionChoice == null) null else when (opt) {
                                    q.answer -> true
                                    questionChoice -> false
                                    else -> null
                                },
                                enabled = questionChoice == null,
                                onClick = {
                                    if (questionChoice == null) {
                                        narrator.stop()
                                        questionChoice = opt
                                        val correct = opt == q.answer
                                        val token = state.activeQuestionToken ?: 0L
                                        val (nextState, awarded) = ExplorerBoardEngine.resolveQuestion(state, token, correct)
                                        onAnswerLogged(q, correct)
                                        if (awarded) {
                                            feedback?.success()
                                            feedback?.cue(KnowledgeCue.COIN)
                                        } else {
                                            feedback?.error()
                                        }
                                        applyState(nextState)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                compact = true
                            )
                        }
                    }
                }
                if (questionChoice != null) {
                    PinyinText(
                        if (questionChoice == q.answer) "✅ 答对啦！奖励已发放" else "🌱 正确答案：${q.answer}",
                        color = Sea, fontSize = 15.sp, fontWeight = FontWeight.Black
                    )
                    LessonExplanation(q)
                    LargeAction("返回棋盘", {
                        activeQuestion = null
                        questionChoice = null
                    }, Modifier.fillMaxWidth(), Sea)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        KidLink("🔊 读题目", { narrator.say(q.question) }, enabled = narrator.ready)
                        KidLink("🔊 读选项", { narrator.say(challengeReadAllSpeech(q, options)) }, enabled = narrator.ready)
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedHudBadge(icon: String, text: String, value: Int, playerKey: Int, tint: Color) {
    val scale = remember { Animatable(1f) }
    val glow = remember { Animatable(0f) }
    var lastValue by remember(playerKey) { mutableIntStateOf(value) }
    LaunchedEffect(value, playerKey) {
        if (value > lastValue) {
            scale.snapTo(1.18f)
            glow.snapTo(1f)
            scale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 360f))
            glow.animateTo(0f, tween(350))
        }
        lastValue = value
    }
    val bg = lerp(tint, Color(0xFFFFD54F), glow.value * 0.55f)
    Box(
        Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .clip(RoundedCornerShape(14.dp)).background(bg)
            .border(1.5.dp, Color(0xFFCCE3D8), RoundedCornerShape(14.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        PinyinText("$icon $text", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Black, maxLines = 1)
    }
}

@Composable
private fun PlayerLedgerRow(state: BoardGameState, route: BoardRoute) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        state.players.forEachIndexed { idx, p ->
            val active = idx == state.currentPlayerIndex && state.phase != BoardPhase.FINISHED
            val accent = PlayerColors[idx % PlayerColors.size]
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                    .background(if (active) Color(0xFFFFF8D6) else Color(0xFFF3F8F5))
                    .border(if (active) 2.dp else 1.dp, if (active) Color(0xFFFFB703) else Color(0xFFD5EADD), RoundedCornerShape(12.dp))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PinyinText("${p.avatar} ${p.name}", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                PinyinText("💰${p.coins} · 🏅${state.stampsOf(p.id)}/${route.targetStamps} · ★${state.starsOf(p.id)}", color = Ink, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoardControls(
    state: BoardGameState,
    route: BoardRoute,
    theme: BoardThemeLook,
    enabled: Boolean,
    selectedIndices: List<Int>,
    subtractMode: Boolean,
    stepDistance: Int?,
    previewTile: BoardTile?,
    coachTarget: String?,
    onToggleCard: (Int) -> Unit,
    onToggleSubtract: () -> Unit,
    onOpenQuestion: () -> Unit,
    onDepart: () -> Unit,
    onDecideWonder: (Boolean) -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit
) {
    val player = state.currentPlayer
    when (state.phase) {
        BoardPhase.FINISHED -> {
            val winner = state.players.firstOrNull { it.id == state.winnerId }
            val stars = ExplorerBoardEngine.earnedStars(route, state.turnNumber)
            StoryCard(Modifier.fillMaxWidth(), Color(0xFFFFF4D6)) {
                PinyinText("⭐".repeat(stars) + "☆".repeat(3 - stars), fontSize = 28.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                PinyinText("🏆 ${winner?.avatar.orEmpty()} ${winner?.name.orEmpty()} 获胜！", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Ink)
                PinyinText("用时 ${state.turnNumber} 回合 · 目标：${route.subtitle}", color = Sea, fontSize = 14.sp)
                LargeAction("再来一局", onRestart, Modifier.fillMaxWidth(), Coral)
                KidPill("返回路线地图", onExit, Modifier.fillMaxWidth())
            }
        }
        BoardPhase.DECISION -> {
            val tile = route.tiles[player.position]
            val curLevel = state.levelOf(tile.index)
            if (player.isAi) {
                PinyinText("🤖 AI 伙伴正在思考「${tile.title}」…", color = Sea, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            } else {
                val (title, desc, primaryLabel, secondaryLabel, canAfford) = when (state.decisionKind) {
                    BoardDecisionKind.BUY -> Quintuple(
                        "${tile.icon} ${tile.title}",
                        "花费 ${tile.cost} 探险币收集奇观印章（当前 ${player.coins} 币）",
                        "🏅 收集印章（-${tile.cost}币）",
                        "先路过",
                        player.coins >= tile.cost
                    )
                    BoardDecisionKind.UPGRADE -> {
                        val upCost = ExplorerBoardEngine.upgradeCost(route, tile, curLevel)
                        Quintuple(
                            "${tile.icon} ${tile.title}（${"★".repeat(curLevel)}）",
                            "升至 ${curLevel + 1} 星后导览费与分红提升！费用 $upCost 币",
                            "⬆ 升至 ${curLevel + 1} 星（-${upCost}币）",
                            "只打卡 +4 币",
                            player.coins >= upCost
                        )
                    }
                    BoardDecisionKind.BUYOUT -> {
                        val price = ExplorerBoardEngine.buyoutCost(tile, curLevel)
                        Quintuple(
                            "${tile.icon} 收购「${tile.title}」",
                            "当前 ${curLevel} 星，花费 $price 币即可收入囊中！",
                            "🔄 收购地标（-${price}币）",
                            "不收购",
                            player.coins >= price
                        )
                    }
                }
                StoryCard(Modifier.fillMaxWidth(), PaleMint) {
                    PinyinText(title, fontSize = 20.sp, fontWeight = FontWeight.Black, color = Ink)
                    PinyinText(desc, color = Ink, fontSize = 14.sp)
                    LargeAction(
                        primaryLabel,
                        { onDecideWonder(true) },
                        Modifier.fillMaxWidth().coachPulse(coachTarget == "board_buy"),
                        theme.accent,
                        enabled = enabled && canAfford
                    )
                    KidPill(secondaryLabel, { onDecideWonder(false) }, Modifier.fillMaxWidth())
                }
            }
        }
        BoardPhase.READY -> {
            if (player.isAi) {
                PinyinText("🤖 轮到 AI 伙伴行动中…", color = Sea, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                return
            }
            val bonus = ExplorerBoardEngine.quizBonusCoins(route)
            if (!state.answeredThisTurn) {
                LargeAction(
                    "🧩 答题领步数卡（+${ExplorerBoardEngine.QUIZ_REWARD_COINS + bonus}币）",
                    onOpenQuestion,
                    Modifier.fillMaxWidth().coachPulse(coachTarget == "board_quiz"),
                    Coral,
                    enabled = enabled
                )
            } else {
                PinyinText("✅ 本回合已答题，选步数卡出发吧！", color = Sea, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            PinyinText("步数卡（选 1 张，或选 2 张相加/相减）：", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                player.cards.forEachIndexed { idx, value ->
                    val chosen = idx in selectedIndices
                    Box(
                        Modifier.coachPulse(coachTarget == "board_card_0" && idx == 0)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (chosen) Yellow else Color(0xFFF3F8F5))
                            .border(if (chosen) 2.dp else 1.dp, if (chosen) Color(0xFFFFB703) else Color(0xFFCCE3D8), RoundedCornerShape(16.dp))
                            .clickable(enabled = enabled) { onToggleCard(idx) }
                            .padding(horizontal = 16.dp, vertical = 11.dp)
                    ) {
                        PinyinText("${value}步", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            if (selectedIndices.size == 2) {
                val a = player.cards[selectedIndices[0]]
                val b = player.cards[selectedIndices[1]]
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectPill("$a + $b = ${a + b} 步", !subtractMode) { if (subtractMode) onToggleSubtract() }
                    if (a != b) {
                        SelectPill("相差 ${abs(a - b)} 步", subtractMode) { if (!subtractMode) onToggleSubtract() }
                    }
                }
            }
            if (previewTile != null && stepDistance != null) {
                PinyinText("目标预览：前进 $stepDistance 步 → ${previewTile.icon} ${previewTile.title}", color = theme.accent, fontSize = 14.sp, fontWeight = FontWeight.Black)
            }
            LargeAction(
                if (stepDistance != null) "🚶 出发（走 $stepDistance 步）" else "请先选择步数卡",
                onDepart,
                Modifier.fillMaxWidth().coachPulse(coachTarget == "board_depart"),
                theme.accent,
                enabled = enabled && stepDistance != null
            )
        }
    }
}

private data class Quintuple<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)

@Composable
private fun ExplorerLoopBoard(
    route: BoardRoute,
    theme: BoardThemeLook,
    state: BoardGameState,
    previewIndex: Int?,
    animPlayerId: Int?,
    animPos: Int?,
    onTileClick: (BoardTile) -> Unit,
    modifier: Modifier
) {
    val n = route.tiles.size
    val sideCols = ceil((n + 4) / 4.0).toInt().coerceAtLeast(4)
    val positions = remember(n, sideCols) { perimeterCoordinates(n, sideCols) }
    val rows = remember(positions) { (positions.maxOfOrNull { it.second } ?: 0) + 1 }

    BoxWithConstraints(
        modifier.clip(RoundedCornerShape(24.dp))
            .background(theme.boardBg)
            .border(1.5.dp, theme.boardBorder, RoundedCornerShape(24.dp))
            .padding(8.dp)
    ) {
        val cellW = maxWidth / sideCols
        val cellH = maxHeight / rows

        if (previewIndex != null && previewIndex in positions.indices) {
            val fromIdx = state.currentPlayer.position.coerceIn(0, positions.lastIndex)
            val from = positions[fromIdx]
            val to = positions[previewIndex]
            Canvas(Modifier.fillMaxSize()) {
                val cw = size.width / sideCols
                val ch = size.height / rows
                val start = Offset((from.first + 0.5f) * cw, (from.second + 0.5f) * ch)
                val end = Offset((to.first + 0.5f) * cw, (to.second + 0.5f) * ch)
                drawLine(
                    color = Color(0xFFFFB703),
                    start = start,
                    end = end,
                    strokeWidth = 6f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                )
            }
        }

        route.tiles.forEachIndexed { idx, tile ->
            val (gx, gy) = positions[idx]
            val ownerId = state.owners[idx]
            val level = state.levelOf(idx)
            val isPreview = idx == previewIndex
            val bg = when {
                isPreview -> Color(0xFFFFF1A8)
                ownerId != null -> PlayerColors[ownerId % PlayerColors.size].copy(alpha = 0.22f)
                tile.kind == BoardTileKind.CAMP -> Color(0xFFD2F5DC)
                tile.kind == BoardTileKind.TREASURE -> Color(0xFFFFE9BE)
                tile.kind == BoardTileKind.COMPASS -> Color(0xFFD9ECFF)
                tile.kind == BoardTileKind.WONDER -> Color.White
                else -> theme.tileNeutral
            }
            val borderColor = when {
                isPreview -> Color(0xFFFFB703)
                ownerId != null -> PlayerColors[ownerId % PlayerColors.size]
                else -> theme.boardBorder
            }
            val occupants = state.players.filter { p ->
                val visualPos = if (animPlayerId == p.id && animPos != null) animPos else p.position
                visualPos == idx
            }

            Box(
                Modifier.offset(x = cellW * gx, y = cellH * gy)
                    .size(cellW, cellH)
                    .padding(2.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(bg)
                    .border(if (isPreview || ownerId != null) 2.dp else 1.dp, borderColor, RoundedCornerShape(11.dp))
                    .clickable { onTileClick(tile) },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    PinyinText(tile.icon, fontSize = if (cellH < 58.dp) 15.sp else 20.sp)
                    PinyinText(
                        tile.title,
                        color = Ink,
                        fontSize = if (cellW < 64.dp) 8.sp else 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    if (tile.kind == BoardTileKind.WONDER) {
                        if (ownerId == null) {
                            PinyinText("${tile.cost}币", color = theme.accent, fontSize = 8.sp, fontWeight = FontWeight.Black)
                        } else {
                            PinyinText("★".repeat(level), color = Color(0xFFE09F00), fontSize = 8.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
                if (occupants.isNotEmpty()) {
                    Row(
                        Modifier.align(Alignment.TopEnd).padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        occupants.forEach { p ->
                            Box(
                                Modifier.size(16.dp).clip(CircleShape)
                                    .background(PlayerColors[p.id % PlayerColors.size])
                                    .border(1.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                PinyinText(p.avatar, fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun perimeterCoordinates(count: Int, cols: Int): List<Pair<Int, Int>> {
    val coords = ArrayList<Pair<Int, Int>>(count)
    val rows = ceil((count - 2 * (cols - 1)) / 2.0).toInt().coerceAtLeast(2) + 1
    for (x in 0 until cols) if (coords.size < count) coords.add(x to 0)
    for (y in 1 until rows) if (coords.size < count) coords.add((cols - 1) to y)
    for (x in cols - 2 downTo 0) if (coords.size < count) coords.add(x to (rows - 1))
    for (y in rows - 2 downTo 1) if (coords.size < count) coords.add(0 to y)
    while (coords.size < count) coords.add((coords.size % cols) to (rows / 2))
    return coords
}
