package com.lunaru.controlfinanciero.util

import org.junit.Assert.assertEquals
import org.junit.Test

class AlphabeticalTest {

    @Test
    fun `sorts accents and case like Spanish`() {
        val values = listOf("Zapato", "brazo", "Ácido", "Apple")
        val sorted = values.sortedWith(Alphabetical.comparator { it })
        assertEquals(listOf("Ácido", "Apple", "brazo", "Zapato"), sorted)
    }

    @Test
    fun `sorts full names by name and last name`() {
        data class Persona(val nombre: String, val apellido: String) {
            fun fullName() = "$nombre $apellido"
        }

        val people = listOf(
            Persona("Zoe", "Zambrano"),
            Persona("ángel", "Pérez"),
            Persona("Ana", "Mora"),
            Persona("Ángel", "Gómez"),
        )

        val sorted = people.sortedWith(Alphabetical.comparator { it.fullName() })

        assertEquals(
            listOf("Ana Mora", "Ángel Gómez", "ángel Pérez", "Zoe Zambrano"),
            sorted.map { it.fullName() },
        )
    }

    @Test
    fun `keeps the enye in its Spanish position`() {
        val values = listOf("Oso", "Ñandú", "Nube")
        val sorted = values.sortedWith(Alphabetical.comparator { it })
        assertEquals(listOf("Nube", "Ñandú", "Oso"), sorted)
    }
}
