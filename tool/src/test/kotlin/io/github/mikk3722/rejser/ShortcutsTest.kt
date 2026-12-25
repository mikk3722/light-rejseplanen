package io.github.mikk3722.rejser

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class ShortcutsTest {
    private val home = Place("1", "Roskilde St.")
    private val work = Place("2", "Nørreport St.")
    private val toWork = Shortcut(home, work)

    @Test
    fun `used trips are remembered, newest first, without repeats`() {
        val stops = (1..6).map { Shortcut(Place("s$it", "Stop $it")) }
        val used = (stops + stops[3]).fold(Shortcuts()) { all, next -> all.used(next) }
        assertEquals(listOf("Stop 4", "Stop 6", "Stop 5", "Stop 3", "Stop 2"), used.recent.map { it.title })
    }

    @Test
    fun `saving moves a trip out of the recent ones`() {
        val saved = Shortcuts().used(toWork).save(toWork.copy(label = "Arbejde"))
        assertEquals(emptyList(), saved.recent)
        assertEquals("Arbejde", saved.find(toWork)?.title)
        assertEquals("Roskilde St. – Nørreport St.", saved.saved.single().detail)
        assertEquals(saved, saved.used(toWork))
        assertEquals(emptyList(), saved.forget(toWork).saved)
        assertEquals(null, saved.find(Shortcut(work, home)))
    }

    @Test
    fun `renaming keeps the place, and moving puts it first`() {
        val both = Shortcuts().save(Shortcut(home)).save(toWork)
        assertEquals(listOf("Hjem", "Nørreport St."), both.save(Shortcut(home).named(" Hjem ")).saved.map { it.title })
        assertEquals(listOf(toWork, Shortcut(home)), both.moveToTop(toWork).saved)
        assertEquals(toWork, toWork.named("Arbejde").named("Nørreport St."))
    }

    @Test
    fun `reads what earlier versions saved`() {
        val saved = """{"from":{"id":"1","name":"Roskilde St.","detail":"Tog, Bus · Roskilde Kommune"},"label":"Hjem"}"""
        val shortcut = Json.decodeFromString(Shortcut.serializer(), saved)
        assertEquals("Hjem", shortcut.title)
        assertEquals("Tog, Bus · Roskilde Kommune", shortcut.from.description)
    }
}
