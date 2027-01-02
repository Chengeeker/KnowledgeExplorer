package com.game.knowledge

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.SoundEffectOnInteraction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val clear = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(clear, clear),
            navigationBarStyle = SystemBarStyle.light(clear, clear)
        )
        setContent {
            SoundEffectOnInteraction(enabled = false) {
                KnowledgeTheme { PrivacyNotice { WorldApp() } }
            }
        }
    }
}

private const val HOME = SCREEN_HOME
private const val SETTINGS = SCREEN_SETTINGS
private const val STUDY = SCREEN_STUDY
private const val QUIZ = SCREEN_QUIZ
private const val DUEL = SCREEN_DUEL
private const val JOURNAL = SCREEN_JOURNAL
private const val CANTONESE = SCREEN_CANTONESE
private const val BOARD = SCREEN_BOARD

@Composable
private fun WorldApp(vm: KnowledgeViewModel = viewModel()) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    DisposableEffect(lifecycle, vm, activity) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> vm.audio.setForeground(true)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    vm.persistCheckpointOnPause()
                    if (MusicContinuityPolicy.shouldPauseForLifecycle(activity?.isChangingConfigurations == true)) {
                        vm.narrator.stop()
                        vm.audio.setForeground(false)
                    }
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            vm.audio.setForeground(true)
        }
        onDispose {
            lifecycle.removeObserver(observer)
        }
    }

    val bank = vm.bank
    if (bank == null) {
        PaintedBackground {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                PinyinText("正在打开知识库…", color = Ink, fontSize = 20.sp)
            }
        }
        return
    }
    val screen = vm.screen
    val filter = vm.filter
    val count = vm.count
    val available = remember(bank, filter) { KnowledgeBank.matching(bank, filter) }
    val deck = vm.deck
    val remaining = vm.remaining
    val targeted = vm.targeted
    val sessionNonce = vm.sessionNonce
    val roundCompleted = vm.roundCompleted
    var exitConfirm by remember { mutableStateOf(false) }

    fun home() = vm.navigate(HOME)
    LaunchedEffect(screen, deck) {
        if (screen !in listOf(STUDY, QUIZ)) vm.narrator.stop()
        if (screen in listOf(STUDY, QUIZ, DUEL) && deck.isEmpty()) vm.navigate(HOME)
    }
    // Opening an exit confirmation is not yet navigation: do not vibrate here.
    // The confirmation button emits the one intended vibration on actual exit.
    // When a Dialog is visible, let that dialog handle Android's back gesture.
    BackHandler(enabled=!exitConfirm && !vm.noQuestions) {
        when(screen) {
            HOME -> exitConfirm=true
            STUDY,QUIZ,DUEL -> if(roundCompleted) home() else exitConfirm=true
            SETTINGS -> vm.exitSettings()
            else -> {vm.savePrefs();home()}
        }
    }

    CompositionLocalProvider(
        LocalKidFeedback provides vm.feedback,
        LocalJournal provides vm.journal,
        LocalShowPinyin provides vm.showPinyin
    ) {
        PaintedBackground {
            when (screen) {
                HOME -> {
                    val todayCount = vm.dailyGoal.currentTodayCount()
                    val streakDays = vm.dailyGoal.currentStreakDays()
                    val dueCount = remember(available, todayCount) { vm.dueCount(available) }
                    val rankLabel = remember(bank, todayCount) {
                        val explored = bank.count { vm.journal.learned(it.id) }
                        val mastered = bank.count { vm.journal.mastered(it.id) }
                        ExplorerBadges.rankTitle(mastered, explored)
                    }
                    HomeScreen(
                        bank.size, vm.prefs.getInt("played", 0),
                        scopeSummary = QuestionFilterChoices.summary(filter, count, available.size),
                        onJournal = { vm.navigate(JOURNAL) },
                        onStudy = { vm.start(STUDY) },
                        onQuiz = { vm.start(QUIZ) },
                        onDuel = { vm.start(DUEL) },
                        onCantonese = { vm.navigate(CANTONESE) },
                        onSettings = { vm.openSettings() },
                        resumeSummary = vm.pendingCheckpoint?.summary(),
                        onResume = vm::resumeCheckpoint,
                        onDiscardResume = vm::discardCheckpoint,
                        onBoard = { vm.navigate(BOARD) },
                        boardSubtitle = vm.boardSummary(),
                        dueCount = dueCount,
                        todayCount = todayCount,
                        dailyGoal = vm.dailyGoal.state.dailyGoal,
                        streakDays = streakDays,
                        rankTitle = rankLabel
                    )
                }
                JOURNAL -> JournalScreen(
                    available, QuestionFilterChoices.summary(filter, count, available.size),
                    fullBank = bank,
                    onBack = { home() },
                    onOpen = { items, quiz -> vm.launchDeck(if (quiz) QUIZ else STUDY, items) }
                )
                SETTINGS -> KnowledgeSettings(
                    all = bank, filter = filter, count = count,
                    withAi = vm.withAi, duelMode = vm.duelMode, aiLevel = vm.aiLevel,
                    autoRead = vm.autoRead, haptics = vm.haptics, pcmVoice = vm.pcmVoice,
                    showPinyin = vm.showPinyin,
                    musicEnabled = vm.musicEnabled, musicVolume = vm.musicVolume, soundEffects = vm.soundEffects,
                    voiceReady = vm.narrator.ready, voiceStatus = vm.narrator.message,
                    onFilter = vm::updateFilter,
                    onCount = vm::updateCount,
                    onWithAi = vm::updateWithAi,
                    onDuelMode = vm::updateDuelMode,
                    onAiLevel = vm::updateAiLevel,
                    onShowPinyin = vm::updateShowPinyin,
                    onAutoRead = vm::updateAutoRead,
                    onPcmVoice = vm::updatePcmVoice,
                    onHaptics = vm::updateHaptics,
                    onMusicEnabled = vm::updateMusicEnabled,
                    onMusicVolume = vm::updateMusicVolume,
                    onSoundEffects = vm::updateSoundEffects,
                    onVoicePreview = { vm.narrator.say("你好！我是万象探险家，一起探索奇妙世界吧。") },
                    onBack = { vm.exitSettings() }
                )
                STUDY -> key(sessionNonce) {
                    StudyScreen(
                        deck, vm.narrator, vm.autoRead,
                        onBack = { exitConfirm = true },
                        onAgain = { vm.start(STUDY) },
                        onPractice = { vm.launchDeck(QUIZ, deck.shuffled()) },
                        onHome = { home() },
                        onCompleted = vm::markCompleted,
                        startIndex = vm.initialIndex,
                        startRevealed = vm.initialRevealed,
                        onProgress = { idx, rev -> vm.updateActiveProgress(STUDY, idx, rev, 0, emptyList()) }
                    )
                }
                QUIZ -> key(sessionNonce) {
                    ChallengeScreen(
                        deck, vm.narrator, vm.autoRead,
                        onBack = { exitConfirm = true },
                        againLabel = when {
                            remaining.isNotEmpty() -> "继续练习 · 还剩${remaining.size}题"
                            targeted -> "返回我的探索"
                            else -> "再挑战一轮"
                        },
                        onAgain = {
                            when {
                                remaining.isNotEmpty() -> vm.launchDeck(QUIZ, remaining)
                                targeted -> vm.navigate(JOURNAL)
                                else -> vm.start(QUIZ)
                            }
                        },
                        onRetry = vm::retryMistakes,
                        onHome = { home() },
                        onCompleted = vm::markCompleted,
                        onFinished = vm::recordQuizFinished,
                        startIndex = vm.initialIndex,
                        startScore = vm.initialScore,
                        startMistakes = vm.initialMistakes,
                        onProgress = { idx, sc, mis -> vm.updateActiveProgress(QUIZ, idx, false, sc, mis) }
                    )
                }
                CANTONESE -> CantonesePlayground(
                    onBack = { home() },
                    onNarrating = { vm.audio.setNarrating(it) }
                )
                BOARD -> ExplorerBoardScreen(
                    questionPool = available.ifEmpty { bank },
                    store = vm.boardStore,
                    narrator = vm.narrator,
                    onOpenSettings = { vm.openSettings() },
                    onBack = { home() }
                )
                DUEL -> key(sessionNonce) {
                    DuelScreen(
                        deck, vm.withAi, vm.duelMode == "速度优先", vm.aiLevel,
                        onBack = { exitConfirm = true },
                        paused = exitConfirm,
                        onAgain = { vm.start(DUEL) },
                        onHome = { home() },
                        onCompleted = vm::markCompleted
                    )
                }
            }
            if (bank.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    PinyinText("题库读取失败", fontSize = 24.sp)
                    PinyinText("请确认 questions.json 已打包进入应用。")
                }
            }
        }
        if (exitConfirm) {
            KidExitDialog(
                isExitApp = screen == HOME,
                onStay = { exitConfirm = false },
                onConfirm = {
                    exitConfirm = false
                    if (screen == HOME) activity?.finish() else home()
                }
            )
        }
        if (vm.noQuestions) {
            KnowledgeDialog(onDismissRequest = { vm.noQuestions = false }) {
                StoryCard(Modifier.fillMaxWidth(), PaleMint) {
                    PinyinText("📭 还没有匹配的题目", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Ink)
                    PinyinText("当前年级、领域或主题的组合没有题目，可以回到设置里放宽范围。", color = Ink)
                    LargeAction("⚙️ 前往设置", {
                        vm.noQuestions = false; vm.openSettings()
                    }, Modifier.fillMaxWidth())
                    KidPill("先留在首页", { vm.noQuestions = false }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}
