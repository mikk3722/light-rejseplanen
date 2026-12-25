package io.github.mikk3722.rejser

import kotlinx.serialization.Serializable

private const val MAX_RECENT = 5

/** One tap on the front page: a trip, or the departures from [from] when there is no [to]. */
@Serializable
data class Shortcut(val from: Place, val to: Place? = null, val label: String? = null) {
    val title: String get() = label ?: (to ?: from).name

    val detail: String
        get() = when {
            to == null -> if (label == null) "Afgange" else "Afgange fra ${from.name}"
            label == null -> "fra ${from.name}"
            else -> "${from.name} – ${to.name}"
        }

    fun sameAs(other: Shortcut) = from.id == other.from.id && to?.id == other.to?.id
}

/** The saved ones in the order they were saved, and the latest used that aren't saved. */
data class Shortcuts(val saved: List<Shortcut> = emptyList(), val recent: List<Shortcut> = emptyList()) {
    fun find(shortcut: Shortcut): Shortcut? = saved.firstOrNull { it.sameAs(shortcut) }

    fun save(shortcut: Shortcut) = Shortcuts(
        saved = saved.filterNot { it.sameAs(shortcut) } + shortcut,
        recent = recent.filterNot { it.sameAs(shortcut) },
    )

    fun forget(shortcut: Shortcut) = copy(saved = saved.filterNot { it.sameAs(shortcut) })

    fun used(shortcut: Shortcut) = if (find(shortcut) != null) this else copy(
        recent = (listOf(shortcut) + recent.filterNot { it.sameAs(shortcut) }).take(MAX_RECENT),
    )
}
