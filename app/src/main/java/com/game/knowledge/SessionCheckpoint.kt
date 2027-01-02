package com.game.knowledge

import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal data class SessionCheckpoint(
    val mode: String,
    val questionIds: List<String>,
    val index: Int,
    val revealed: Boolean,
    val score: Int,
    val mistakeIds: List<String>,
    val targeted: Boolean,
    val remainingIds: List<String>,
    val savedAtMs: Long
) {
    val isValid: Boolean
        get() = (mode == SCREEN_STUDY || mode == SCREEN_QUIZ) &&
            questionIds.isNotEmpty() &&
            index in questionIds.indices &&
            score in 0..questionIds.size

    fun modeLabel(): String = if (mode == SCREEN_STUDY) "科普" else "闯关"
    fun summary(): String = "继续上次探险（${modeLabel()} · 第 ${index + 1}/${questionIds.size} 题）"
}

/**
 * Atomic single-round checkpoint store in app-private storage.
 * Uses pure-Kotlin UTF-8 encoding so it runs identically on Android and JVM tests.
 */
internal class SessionCheckpointStore(private val file: File) {
    private val version = "1"

    fun load(): SessionCheckpoint? = runCatching {
        if (!file.isFile) return null
        val map = parseKv(file.readText(Charsets.UTF_8))
        if (map["version"] != version) return null
        val checkpoint = SessionCheckpoint(
            mode = map["mode"] ?: return null,
            questionIds = decodeList(map["questionIds"]),
            index = map["index"]?.toIntOrNull() ?: return null,
            revealed = map["revealed"].toBoolean(),
            score = map["score"]?.toIntOrNull() ?: 0,
            mistakeIds = decodeList(map["mistakeIds"]),
            targeted = map["targeted"].toBoolean(),
            remainingIds = decodeList(map["remainingIds"]),
            savedAtMs = map["savedAtMs"]?.toLongOrNull() ?: 0L
        )
        checkpoint.takeIf { it.isValid }
    }.getOrNull()

    fun save(checkpoint: SessionCheckpoint) {
        if (!checkpoint.isValid) {
            clear()
            return
        }
        val text = buildString {
            appendLine("version=$version")
            appendLine("mode=${enc(checkpoint.mode)}")
            appendLine("questionIds=${encodeList(checkpoint.questionIds)}")
            appendLine("index=${checkpoint.index}")
            appendLine("revealed=${checkpoint.revealed}")
            appendLine("score=${checkpoint.score}")
            appendLine("mistakeIds=${encodeList(checkpoint.mistakeIds)}")
            appendLine("targeted=${checkpoint.targeted}")
            appendLine("remainingIds=${encodeList(checkpoint.remainingIds)}")
            appendLine("savedAtMs=${checkpoint.savedAtMs}")
        }
        atomicWrite(file, text)
    }

    fun resolveQuestions(checkpoint: SessionCheckpoint, bank: List<KnowledgeQuestion>): List<KnowledgeQuestion> {
        val byId = bank.associateBy { it.id }
        return checkpoint.questionIds.mapNotNull { byId[it] }
    }

    fun resolveByIds(ids: List<String>, bank: List<KnowledgeQuestion>): List<KnowledgeQuestion> {
        val byId = bank.associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }

    fun clear() {
        runCatching { file.delete() }
        runCatching { File(file.parentFile, file.name + ".tmp").delete() }
    }
}

internal fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
internal fun dec(value: String): String = URLDecoder.decode(value, "UTF-8")

internal fun encodeList(items: List<String>): String =
    items.joinToString(",") { enc(it) }

internal fun decodeList(raw: String?): List<String> =
    raw.orEmpty().split(',').filter { it.isNotEmpty() }.map(::dec)

internal fun parseKv(text: String): Map<String, String> =
    text.lineSequence()
        .mapNotNull { line ->
            val sep = line.indexOf('=')
            if (sep <= 0) null else line.substring(0, sep) to line.substring(sep + 1)
        }
        .toMap()

internal fun atomicWrite(file: File, text: String) {
    runCatching {
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(text, Charsets.UTF_8)
        Files.move(
            temp.toPath(),
            file.toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE
        )
    }.onFailure {
        runCatching {
            val temp = File(file.parentFile, file.name + ".tmp")
            if (temp.isFile) Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
