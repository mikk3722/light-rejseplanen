package io.github.mikk3722.rejser

import kotlinx.serialization.Serializable

private const val MAX_RECENT = 5

/** One tap on the front page: a trip, or the departures from [from] when there is no [to]. */
@Serializable
data class Shortcut(val from: Place, val to: Place? = null, val label: String? = null) {
    val title: String get() = label ?: (to ?: from).title

    val detail: String
        get() = when {
            to == null -> if (label == null) texts.departures else texts.departuresFrom(from.title)
            label == null -> texts.from(from.title)
            else -> "${from.title} – ${to.title}"
        }

    /** An empty name, or the one it would have anyway, takes the label away. */
    fun named(name: String): Shortcut {
        val plain = copy(label = null)
        return plain.copy(label = name.trim().takeIf { it.isNotEmpty() && it != plain.title })
    }

    fun sameAs(other: Shortcut) = from.id == other.from.id && to?.id == other.to?.id
}

/** The favourites in the order the user has given them, and the latest used that aren't saved. */
data class Shortcuts(val saved: List<Shortcut> = emptyList(), val recent: List<Shortcut> = emptyList()) {
    fun find(shortcut: Shortcut): Shortcut? = saved.firstOrNull { it.sameAs(shortcut) }

    /** Adds a favourite at the end, or replaces the one there is. */
    fun save(shortcut: Shortcut) = Shortcuts(
        saved = if (find(shortcut) == null) saved + shortcut else saved.map { if (it.sameAs(shortcut)) shortcut else it },
        recent = recent.filterNot { it.sameAs(shortcut) },
    )

    fun moveToTop(shortcut: Shortcut) = copy(saved = saved.sortedByDescending { it.sameAs(shortcut) })

    fun forget(shortcut: Shortcut) = copy(saved = saved.filterNot { it.sameAs(shortcut) })

    fun used(shortcut: Shortcut) = if (find(shortcut) != null) this else copy(
        recent = (listOf(shortcut) + recent.filterNot { it.sameAs(shortcut) }).take(MAX_RECENT),
    )
}
