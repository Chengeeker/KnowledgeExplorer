package com.game.knowledge

internal enum class BadgeTier(val label: String, val icon: String) {
    EXPLORING("探索中", "🌱"),
    BRONZE("铜星徽章", "🥉"),
    SILVER("银星徽章", "🥈"),
    GOLD("金星徽章", "🥇")
}

internal data class DomainBadge(
    val domain: String,
    val total: Int,
    val explored: Int,
    val mastered: Int,
    val tier: BadgeTier
)

internal object ExplorerBadges {
    fun tierFor(total: Int, explored: Int, mastered: Int): BadgeTier {
        if (total <= 0) return BadgeTier.EXPLORING
        val masteredRatio = mastered.toFloat() / total
        val exploredRatio = explored.toFloat() / total
        return when {
            masteredRatio >= 0.50f -> BadgeTier.GOLD
            masteredRatio >= 0.20f || exploredRatio >= 0.60f -> BadgeTier.SILVER
            explored >= 3 || mastered >= 1 -> BadgeTier.BRONZE
            else -> BadgeTier.EXPLORING
        }
    }

    fun compute(pool: List<KnowledgeQuestion>, journal: LearningJournal): List<DomainBadge> =
        pool.groupBy { it.domain }.toSortedMap().map { (domain, items) ->
            val explored = items.count { journal.learned(it.id) }
            val mastered = items.count { journal.mastered(it.id) }
            DomainBadge(
                domain = domain,
                total = items.size,
                explored = explored,
                mastered = mastered,
                tier = tierFor(items.size, explored, mastered)
            )
        }

    fun rankTitle(totalMastered: Int, totalExplored: Int): String = when {
        totalMastered >= 200 -> "🏆 万象小博士"
        totalMastered >= 80 -> "🌟 百科探险家"
        totalMastered >= 25 -> "🧭 知识领航员"
        totalExplored >= 15 -> "🔎 好奇观察者"
        else -> "🌱 见习小探险"
    }
}
