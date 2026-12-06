package com.example.util

/**
 * Top-level destinations shown in Tideway's bottom navigation bar / rail.
 * Order is user-customizable and persisted via DataStore.
 */
enum class NavSection(val route: String) {
    TIDES("tides"),
    WEATHER("weather"),
    UV("uv"),
    WATER("water"),
    ;

    companion object {
        val DEFAULT_ORDER: List<NavSection> = listOf(TIDES, WEATHER, UV, WATER)

        fun parseOrder(raw: String?): List<NavSection> {
            if (raw.isNullOrBlank()) return DEFAULT_ORDER
            val parsed = raw.split(",")
                .mapNotNull { token -> entries.firstOrNull { it.route == token.trim() } }
                .distinct()
            val missing = DEFAULT_ORDER.filterNot { it in parsed }
            return parsed + missing
        }

        fun serializeOrder(order: List<NavSection>): String {
            val normalized = order.distinct() + DEFAULT_ORDER.filterNot { it in order }
            return normalized.joinToString(",") { it.route }
        }

        /**
         * Moves [section] up (delta = -1) or down (delta = +1) relative to [visibleSections],
         * preserving the relative placement of any currently hidden sections (e.g., Water outside Vancouver).
         */
        fun moveSection(
            order: List<NavSection>,
            section: NavSection,
            delta: Int,
            visibleSections: Set<NavSection> = DEFAULT_ORDER.toSet(),
        ): List<NavSection> {
            val normalized = parseOrder(serializeOrder(order)).toMutableList()
            val visibleList = normalized.filter { it in visibleSections }
            val currentVisibleIdx = visibleList.indexOf(section)
            if (currentVisibleIdx == -1) return normalized

            val targetVisibleIdx = (currentVisibleIdx + delta).coerceIn(0, visibleList.lastIndex)
            if (targetVisibleIdx == currentVisibleIdx) return normalized

            val targetSection = visibleList[targetVisibleIdx]
            val fromIdx = normalized.indexOf(section)
            val toIdx = normalized.indexOf(targetSection)
            if (fromIdx == -1 || toIdx == -1) return normalized

            normalized[fromIdx] = targetSection
            normalized[toIdx] = section
            return normalized
        }

        /**
         * Applies a reordered list of currently visible sections back onto the full [order],
         * keeping hidden sections in their original slot indices.
         */
        fun applyVisibleOrder(
            fullOrder: List<NavSection>,
            reorderedVisible: List<NavSection>,
        ): List<NavSection> {
            val normalized = parseOrder(serializeOrder(fullOrder)).toMutableList()
            val visibleSet = reorderedVisible.toSet()
            var nextVisibleIdx = 0
            for (i in normalized.indices) {
                if (normalized[i] in visibleSet && nextVisibleIdx < reorderedVisible.size) {
                    normalized[i] = reorderedVisible[nextVisibleIdx++]
                }
            }
            return parseOrder(serializeOrder(normalized))
        }
    }
}
