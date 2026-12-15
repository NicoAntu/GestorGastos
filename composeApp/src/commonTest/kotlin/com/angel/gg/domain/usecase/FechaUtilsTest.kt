package com.angel.gg.domain.usecase

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class FechaUtilsTest {

    @Test
    fun fechaInicialConservaElDiaDeHoy() {
        val hoy = LocalDate.of(2026, 12, 4)
        assertEquals("2026-12-04", fechaInicialDelMes(2026, 12, hoy))
    }

    @Test
    fun fechaInicialUsaElDiaDeHoyEnOtroMes() {
        val hoy = LocalDate.of(2026, 12, 4)
        assertEquals("2027-03-04", fechaInicialDelMes(2027, 3, hoy))
    }

    @Test
    fun fechaInicialSeAjustaAlUltimoDiaDelMes() {
        val hoy = LocalDate.of(2027, 1, 31)
        assertEquals("2027-02-28", fechaInicialDelMes(2027, 2, hoy))
    }
}
