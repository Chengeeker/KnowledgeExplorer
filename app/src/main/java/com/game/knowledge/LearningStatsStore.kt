package com.game.knowledge

import java.io.File

internal data class DomainStat(val attempts: Int = 0, val correct: Int = 0) {
    val accuracyPercent: Int
        get() = if (attempts <= 0) 0 else correct * 100 / attempts
}

/**
 * Local-only opt-in learning statistics store (filesDir/learning_stats.dat).
 * Uses pure-Kotlin UTF-8 serialization for full Android & JVM test compatibility.
 */
internal class LearningStatsStore(private val file: File) {
    private val version = "1"
    var enabled: Boolean = true
        private set
    private val stats = LinkedHashMap<String, DomainStat>()
    var totalRounds: Int = 0
        private set

    init {
        load()
    }

    fun snapshot(): Map<String, DomainStat> = stats.toMap()

    fun totalAttempts(): Int = stats.values.sumOf { it.attempts }
    fun totalCorrect(): Int = stats.values.sumOf { it.correct }
    fun overallAccuracyPercent(): Int {
        val a = totalAttempts()
        return if (a <= 0) 0 else totalCorrect() * 100 / a
    }

    fun setRecordingEnabled(value: Boolean) {
        if (enabled == value) return
        enabled = value
        save()
    }

    fun recordAttempt(domain: String, correct: Boolean) {
        if (!enabled || domain.isBlank()) return
        val prev = stats[domain] ?: DomainStat()
        stats[domain] = DomainStat(
            attempts = prev.attempts + 1,
            correct = prev.correct + if (correct) 1 else 0
        )
        save()
    }

    fun recordRoundCompleted() {
        if (!enabled) return
        totalRounds++
        save()
    }

    fun clearAll() {
        stats.clear()
        totalRounds = 0
        save()
    }

    private fun load() {
        runCatching {
            if (!file.isFile) return
            val lines = file.readLines(Charsets.UTF_8)
            val meta = parseKv(lines.joinToString("\n"))
            if (meta["version"] != version) return
            enabled = meta["enabled"]?.toBooleanStrictOrNull() ?: true
            totalRounds = meta["totalRounds"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            decodeList(meta["domains"]).forEach { entry ->
                val parts = entry.split(':')
                if (parts.size == 3) {
                    val domain = dec(parts[0])
                    val attempts = parts[1].toIntOrNull()?.coerceAtLeast(0) ?: 0
                    val correct = parts[2].toIntOrNull()?.coerceAtLeast(0) ?: 0
                    stats[domain] = DomainStat(attempts, correct)
                }
            }
        }
    }

    private fun save() {
        val encodedDomains = stats.entries.map { (domain, stat) ->
            "${enc(domain)}:${stat.attempts}:${stat.correct}"
        }
        val text = buildString {
            appendLine("version=$version")
            appendLine("enabled=$enabled")
            appendLine("totalRounds=$totalRounds")
            appendLine("domains=${encodeList(encodedDomains)}")
        }
        atomicWrite(file, text)
    }
}
