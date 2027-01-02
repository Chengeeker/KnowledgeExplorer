package com.game.knowledge

import android.app.Application
import android.content.res.Configuration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal const val SCREEN_HOME = "home"
internal const val SCREEN_SETTINGS = "settings"
internal const val SCREEN_STUDY = "study"
internal const val SCREEN_QUIZ = "quiz"
internal const val SCREEN_DUEL = "duel"
internal const val SCREEN_JOURNAL = "journal"
internal const val SCREEN_CANTONESE = "cantonese"
internal const val SCREEN_BOARD = "board"

/**
 * Activity-surviving state holder modeled after Math Planet's MathViewModel.
 * Owns WorldAudio and MandarinNarrator so rotation / configuration changes keep
 * background music playing seamlessly instead of tearing down MediaPlayer.
 */
class KnowledgeViewModel(application: Application) : AndroidViewModel(application) {
    val prefs = application.getSharedPreferences("knowledge_game", 0)
    val narrator = MandarinNarrator(application)
    val audio = WorldAudio(application)
    val feedback = KidFeedback(application, audio)
    internal val statsStore = LearningStatsStore(File(application.filesDir, "learning_stats.json"))
    internal val dailyGoal = DailyGoalTracker(prefs)
    internal val journal = LearningJournal(prefs, statsStore, dailyGoal)
    internal val checkpointStore = SessionCheckpointStore(File(application.filesDir, "session_checkpoint.json"))
    internal val boardStore = ExplorerBoardStore(application.filesDir)

    private val isTablet = application.resources.configuration.let { c ->
        c.smallestScreenWidthDp >= 600 ||
            (c.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK) >= Configuration.SCREENLAYOUT_SIZE_LARGE
    }

    var bank by mutableStateOf<List<KnowledgeQuestion>?>(null)
        private set

    var screen by mutableStateOf(SCREEN_HOME)
        private set
    var filter by mutableStateOf(
        QuestionFilter(
            grade = prefs.getInt("grade", 1),
            domain = prefs.getString("domain", "全部") ?: "全部",
            topic = prefs.getString("topic", "全部") ?: "全部",
            includeExtension = prefs.getBoolean("includeExtension", false)
        )
    )
        private set
    var count by mutableIntStateOf(prefs.getInt("count", 10).takeIf { it in listOf(5, 10, 20, 30) } ?: 10)
        private set
    var pcmVoice by mutableStateOf(prefs.getBoolean("pcmVoice", isTablet))
        private set
    var showPinyin by mutableStateOf(prefs.getBoolean("showPinyin", false))
        private set
    var autoRead by mutableStateOf(prefs.getBoolean("autoRead", true))
        private set
    var haptics by mutableStateOf(prefs.getBoolean("haptics", true))
        private set
    var musicEnabled by mutableStateOf(prefs.getBoolean("musicEnabled", true))
        private set
    var musicVolume by mutableIntStateOf(prefs.getInt("musicVolume", 55))
        private set
    var soundEffects by mutableStateOf(prefs.getBoolean("soundEffects", true))
        private set
    var withAi by mutableStateOf(prefs.getBoolean("withAi", false))
        private set
    var duelMode by mutableStateOf(prefs.getString("duelMode", "速度优先") ?: "速度优先")
        private set
    var aiLevel by mutableIntStateOf(prefs.getInt("aiLevel", 0))
        private set

    var deck by mutableStateOf<List<KnowledgeQuestion>>(emptyList())
        private set
    var remaining by mutableStateOf<List<KnowledgeQuestion>>(emptyList())
        private set
    var targeted by mutableStateOf(false)
        private set
    var sessionNonce by mutableIntStateOf(0)
        private set
    var roundCompleted by mutableStateOf(false)
        private set
    var initialIndex by mutableIntStateOf(0)
        private set
    var initialRevealed by mutableStateOf(false)
        private set
    var initialScore by mutableIntStateOf(0)
        private set
    var initialMistakes by mutableStateOf<List<KnowledgeQuestion>>(emptyList())
        private set
    private var settingsReturnScreen = SCREEN_HOME
    var boardVersion by mutableIntStateOf(0)
        private set
    internal var pendingCheckpoint by mutableStateOf<SessionCheckpoint?>(null)
        private set
    private var activeCheckpoint: SessionCheckpoint? = null
    var noQuestions by mutableStateOf(false)

    init {
        narrator.onSpeakingChanged = audio::setNarrating
        narrator.setPcmEnabled(pcmVoice)
        feedback.enabled = haptics
        // Configure audio synchronously before any UI frame plays music or cues.
        audio.configure(musicEnabled, musicVolume, soundEffects)
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching { KnowledgeBank.load(application) }.getOrElse { emptyList() }
            }
            bank = loaded
            filter = QuestionFilterChoices.restore(loaded, filter)
            pendingCheckpoint = checkpointStore.load()?.takeIf { cp ->
                checkpointStore.resolveQuestions(cp, loaded).size == cp.questionIds.size
            }
        }
    }

    fun available(): List<KnowledgeQuestion> =
        bank?.let { KnowledgeBank.matching(it, filter) }.orEmpty()

    fun savePrefs() {
        prefs.edit()
            .putInt("grade", filter.grade)
            .putString("domain", filter.domain)
            .putString("topic", filter.topic)
            .remove("kind")
            .putBoolean("includeExtension", filter.includeExtension)
            .putInt("count", count)
            .putBoolean("showPinyin", showPinyin)
            .putBoolean("autoRead", autoRead)
            .putBoolean("pcmVoice", pcmVoice)
            .putBoolean("haptics", haptics)
            .putBoolean("musicEnabled", musicEnabled)
            .putInt("musicVolume", musicVolume)
            .putBoolean("soundEffects", soundEffects)
            .putBoolean("withAi", withAi)
            .putString("duelMode", duelMode)
            .putInt("aiLevel", aiLevel)
            .apply()
    }

    fun navigate(next: String) {
        if (next == SCREEN_CANTONESE || next == SCREEN_HOME) narrator.stop()
        if (next == SCREEN_HOME) {
            audio.setNarrating(false)
            boardVersion++
        }
        screen = next
    }

    fun openSettings() {
        settingsReturnScreen = when (screen) {
            SCREEN_BOARD, SCREEN_JOURNAL, SCREEN_HOME -> screen
            else -> SCREEN_HOME
        }
        screen = SCREEN_SETTINGS
    }

    fun exitSettings() {
        savePrefs()
        narrator.stop()
        val target = settingsReturnScreen
        settingsReturnScreen = SCREEN_HOME
        if (target == SCREEN_HOME) {
            audio.setNarrating(false)
            boardVersion++
        }
        screen = target
    }

    fun boardSummary(): String {
        @Suppress("UNUSED_EXPRESSION") boardVersion
        val archive = boardStore.load()
        val cleared = archive.clearedRoutes.size
        val hasSaved = archive.savedGames.isNotEmpty()
        return when {
            cleared > 0 && hasSaved -> "已通关 $cleared/6 条路线 · 有棋局可续玩"
            cleared > 0 -> "已通关 $cleared/6 条路线 · 继续收集奇观印章"
            hasSaved -> "有未完成棋局可续玩 · 支持 2～4 人同屏"
            else -> "答题领步数卡、收集奇观印章，支持单人 AI 或 2～4 人同屏"
        }
    }

    fun dueCount(pool: List<KnowledgeQuestion>): Int {
        val today = java.time.LocalDate.now().toEpochDay()
        return pool.count { journal.due(it.id, today) }
    }

    fun updateFilter(next: QuestionFilter) {
        val loaded = bank.orEmpty()
        filter = if (loaded.isEmpty()) next else QuestionFilterChoices.restore(loaded, next)
        savePrefs()
    }

    fun updateCount(value: Int) { count = value; savePrefs() }
    fun updateWithAi(value: Boolean) { withAi = value; savePrefs() }
    fun updateDuelMode(value: String) { duelMode = value; savePrefs() }
    fun updateAiLevel(value: Int) { aiLevel = value; savePrefs() }
    fun updateShowPinyin(value: Boolean) { showPinyin = value; savePrefs() }
    fun updateAutoRead(value: Boolean) { autoRead = value; savePrefs() }
    fun updatePcmVoice(value: Boolean) {
        pcmVoice = value
        narrator.setPcmEnabled(value)
        savePrefs()
    }
    fun updateHaptics(value: Boolean) {
        haptics = value
        feedback.enabled = value
        savePrefs()
    }
    fun updateMusicEnabled(value: Boolean) {
        musicEnabled = value
        audio.configure(musicEnabled, musicVolume, soundEffects)
        savePrefs()
    }
    fun updateMusicVolume(value: Int) {
        musicVolume = value
        audio.configure(musicEnabled, musicVolume, soundEffects)
        savePrefs()
    }
    fun updateSoundEffects(value: Boolean) {
        soundEffects = value
        audio.configure(musicEnabled, musicVolume, soundEffects)
        savePrefs()
    }

    fun launchDeck(next: String, selected: List<KnowledgeQuestion>, practice: Boolean = true) {
        if (selected.isEmpty()) { noQuestions = true; return }
        narrator.stop()
        targeted = practice
        remaining = if (practice && next == SCREEN_QUIZ) selected.drop(count) else emptyList()
        deck = selected.take(count)
        initialIndex = 0
        initialRevealed = false
        initialScore = 0
        initialMistakes = emptyList()
        roundCompleted = false
        activeCheckpoint = null
        sessionNonce++
        screen = next
    }

    fun resumeCheckpoint() {
        val loaded = bank.orEmpty()
        val cp = pendingCheckpoint ?: return
        val restored = checkpointStore.resolveQuestions(cp, loaded)
        if (restored.isEmpty()) {
            discardCheckpoint()
            return
        }
        narrator.stop()
        targeted = cp.targeted
        remaining = checkpointStore.resolveByIds(cp.remainingIds, loaded)
        deck = restored
        initialIndex = cp.index.coerceIn(0, restored.lastIndex)
        initialRevealed = cp.revealed
        initialScore = cp.score.coerceIn(0, restored.size)
        initialMistakes = checkpointStore.resolveByIds(cp.mistakeIds, loaded)
        roundCompleted = false
        activeCheckpoint = cp
        sessionNonce++
        screen = cp.mode
    }

    fun discardCheckpoint() {
        pendingCheckpoint = null
        activeCheckpoint = null
        checkpointStore.clear()
    }

    fun updateActiveProgress(mode: String, index: Int, revealed: Boolean, score: Int, mistakes: List<KnowledgeQuestion>) {
        if (deck.isEmpty() || index !in deck.indices) return
        val cp = SessionCheckpoint(
            mode = mode,
            questionIds = deck.map { it.id },
            index = index,
            revealed = revealed,
            score = score,
            mistakeIds = mistakes.map { it.id },
            targeted = targeted,
            remainingIds = remaining.map { it.id },
            savedAtMs = System.currentTimeMillis()
        )
        activeCheckpoint = cp
        pendingCheckpoint = cp
        checkpointStore.save(cp)
    }

    fun persistCheckpointOnPause() {
        if (screen in listOf(SCREEN_STUDY, SCREEN_QUIZ) && !roundCompleted) {
            activeCheckpoint?.let { checkpointStore.save(it) }
        }
    }

    fun retryMistakes(mistakes: List<KnowledgeQuestion>) {
        val pending = remaining
        launchDeck(SCREEN_QUIZ, mistakes.shuffled())
        remaining = pending
    }

    fun start(next: String) {
        val loaded = bank.orEmpty()
        val matchCount = KnowledgeBank.matching(loaded, filter).size
        val ids = prefs.getString("recentQuestionIds", "").orEmpty().split(',').filter { it.isNotBlank() }
        val previous = KnowledgeBank.recentIds(
            ids,
            if (prefs.getBoolean("recentNewestFirst", false)) 0 else minOf(matchCount, count)
        )
        val selected = KnowledgeBank.round(loaded, filter, count, avoidIds = previous)
        if (selected.isEmpty()) { noQuestions = true; return }
        prefs.edit()
            .putBoolean("recentNewestFirst", true)
            .putString(
                "recentQuestionIds",
                (selected.asReversed().map { it.id } + previous).distinct().take(120).joinToString(",")
            )
            .apply()
        launchDeck(next, selected, practice = false)
    }

    fun markCompleted() {
        roundCompleted = true
        if (screen in listOf(SCREEN_STUDY, SCREEN_QUIZ)) {
            discardCheckpoint()
            statsStore.recordRoundCompleted()
        }
    }

    fun recordQuizFinished(correct: Int) {
        prefs.edit()
            .putInt("played", prefs.getInt("played", 0) + 1)
            .putInt("correct", prefs.getInt("correct", 0) + correct)
            .apply()
    }

    override fun onCleared() {
        narrator.onSpeakingChanged = null
        narrator.close()
        audio.close()
        super.onCleared()
    }
}
