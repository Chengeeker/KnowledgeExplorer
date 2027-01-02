package com.game.knowledge

import java.io.File
import java.util.zip.CRC32

internal data class ExplorerBoardArchive(
    val clearedRoutes: Set<String> = emptySet(),
    val bestTurns: Map<String, Int> = emptyMap(),
    val bestStars: Map<String, Int> = emptyMap(),
    val savedGames: Map<String, BoardGameState> = emptyMap(),
    val generation: Long = 0L
)

/**
 * Dual-slot CRC-verified archive modeled after Math Planet's OrbitArchive.
 * Writes alternate between explorer_board_a.dat and explorer_board_b.dat so
 * a crash mid-write always falls back transparently to the previous valid slot.
 */
internal class ExplorerBoardStore(private val dir: File) {
    private val version = "1"
    private val slotA = File(dir, "explorer_board_a.dat")
    private val slotB = File(dir, "explorer_board_b.dat")

    fun load(): ExplorerBoardArchive {
        val a = readSlot(slotA)
        val b = readSlot(slotB)
        return listOfNotNull(a, b).maxByOrNull { it.generation } ?: ExplorerBoardArchive()
    }

    fun save(archive: ExplorerBoardArchive): ExplorerBoardArchive {
        val next = archive.copy(generation = archive.generation + 1L)
        val target = if (next.generation % 2L == 1L) slotA else slotB
        val payload = encodePayload(next)
        val crc = crc32(payload)
        val wrapper = buildString {
            appendLine("version=$version")
            appendLine("generation=${next.generation}")
            appendLine("crc=$crc")
            appendLine("payload=${enc(payload)}")
        }
        atomicWrite(target, wrapper)
        return next
    }

    private fun readSlot(file: File): ExplorerBoardArchive? = runCatching {
        if (!file.isFile) return null
        val meta = parseKv(file.readText(Charsets.UTF_8))
        if (meta["version"] != version) return null
        val payload = dec(meta["payload"] ?: return null)
        val expectedCrc = meta["crc"]?.toLongOrNull() ?: return null
        if (expectedCrc != crc32(payload)) return null
        val gen = meta["generation"]?.toLongOrNull() ?: return null
        decodePayload(payload, gen)
    }.getOrNull()

    private fun crc32(text: String): Long {
        val crc = CRC32()
        crc.update(text.toByteArray(Charsets.UTF_8))
        return crc.value
    }

    private fun encodePayload(archive: ExplorerBoardArchive): String = buildString {
        appendLine("cleared=${encodeList(archive.clearedRoutes.toList())}")
        val bestEntries = archive.bestTurns.entries.map { (k, v) -> "${enc(k)}:$v" }
        appendLine("bestTurns=${encodeList(bestEntries)}")
        val starEntries = archive.bestStars.entries.map { (k, v) -> "${enc(k)}:$v" }
        appendLine("bestStars=${encodeList(starEntries)}")
        val gameEntries = archive.savedGames.entries.map { (routeId, state) ->
            "${enc(routeId)}:${enc(encodeState(state))}"
        }
        appendLine("games=${encodeList(gameEntries)}")
    }

    private fun decodePayload(payload: String, generation: Long): ExplorerBoardArchive {
        val map = parseKv(payload)
        val cleared = decodeList(map["cleared"]).toSet()
        val best = decodeIntMap(map["bestTurns"])
        val stars = decodeIntMap(map["bestStars"])
        val games = LinkedHashMap<String, BoardGameState>()
        decodeList(map["games"]).forEach { entry ->
            val sep = entry.indexOf(':')
            if (sep > 0) {
                val routeId = dec(entry.substring(0, sep))
                val stateRaw = dec(entry.substring(sep + 1))
                runCatching { decodeState(stateRaw) }.getOrNull()?.let { games[routeId] = it }
            }
        }
        return ExplorerBoardArchive(cleared, best, stars, games, generation)
    }

    private fun decodeIntMap(raw: String?): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        decodeList(raw).forEach { entry ->
            val sep = entry.indexOf(':')
            if (sep > 0) {
                val key = dec(entry.substring(0, sep))
                entry.substring(sep + 1).toIntOrNull()?.let { out[key] = it }
            }
        }
        return out
    }

    private fun encodeState(state: BoardGameState): String = buildString {
        appendLine("routeId=${enc(state.routeId)}")
        appendLine("mode=${state.mode.name}")
        appendLine("currentPlayerIndex=${state.currentPlayerIndex}")
        appendLine("turnNumber=${state.turnNumber}")
        appendLine("phase=${state.phase.name}")
        appendLine("decisionKind=${state.decisionKind.name}")
        appendLine("answeredThisTurn=${state.answeredThisTurn}")
        appendLine("activeQuestionToken=${state.activeQuestionToken ?: ""}")
        appendLine("activeQuestionId=${state.activeQuestionId?.let(::enc) ?: ""}")
        appendLine("winnerId=${state.winnerId ?: ""}")
        appendLine("notice=${enc(state.notice)}")
        appendLine("coachActive=${state.coachActive}")
        appendLine("owners=${encodeList(state.owners.entries.map { "${it.key}:${it.value}" })}")
        appendLine("tileLevels=${encodeList(state.tileLevels.entries.map { "${it.key}:${it.value}" })}")
        val playersEnc = state.players.map { p ->
            listOf(
                p.id.toString(),
                enc(p.name),
                enc(p.avatar),
                p.isAi.toString(),
                p.position.toString(),
                p.coins.toString(),
                encodeList(p.cards.map { it.toString() })
            ).joinToString("|")
        }
        appendLine("players=${encodeList(playersEnc)}")
    }

    private fun decodeState(raw: String): BoardGameState {
        val m = parseKv(raw)
        val players = decodeList(m["players"]).map { row ->
            val parts = row.split('|')
            BoardPlayer(
                id = parts[0].toInt(),
                name = dec(parts[1]),
                avatar = dec(parts[2]),
                isAi = parts[3].toBoolean(),
                position = parts[4].toInt(),
                coins = parts[5].toInt(),
                cards = decodeList(parts.getOrNull(6)).mapNotNull { it.toIntOrNull() }
            )
        }
        val owners = decodePairMap(m["owners"])
        val levels = decodePairMap(m["tileLevels"])
        val decision = m["decisionKind"]?.let { runCatching { BoardDecisionKind.valueOf(it) }.getOrNull() }
            ?: BoardDecisionKind.BUY
        return BoardGameState(
            routeId = dec(m.getValue("routeId")),
            mode = BoardMode.valueOf(m.getValue("mode")),
            players = players,
            currentPlayerIndex = m["currentPlayerIndex"]?.toIntOrNull()?.coerceIn(0, players.lastIndex) ?: 0,
            turnNumber = m["turnNumber"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1,
            phase = BoardPhase.valueOf(m.getValue("phase")),
            decisionKind = decision,
            owners = owners,
            tileLevels = levels,
            activeQuestionToken = m["activeQuestionToken"]?.takeIf { it.isNotEmpty() }?.toLongOrNull(),
            activeQuestionId = m["activeQuestionId"]?.takeIf { it.isNotEmpty() }?.let(::dec),
            answeredThisTurn = m["answeredThisTurn"].toBoolean(),
            winnerId = m["winnerId"]?.takeIf { it.isNotEmpty() }?.toIntOrNull(),
            notice = m["notice"]?.let(::dec).orEmpty(),
            coachActive = m["coachActive"].toBoolean()
        )
    }

    private fun decodePairMap(raw: String?): Map<Int, Int> {
        val out = LinkedHashMap<Int, Int>()
        decodeList(raw).forEach { entry ->
            val parts = entry.split(':')
            if (parts.size == 2) {
                val k = parts[0].toIntOrNull()
                val v = parts[1].toIntOrNull()
                if (k != null && v != null) out[k] = v
            }
        }
        return out
    }
}
