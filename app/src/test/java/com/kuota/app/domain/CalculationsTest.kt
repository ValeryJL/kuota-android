package com.kuota.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CalculationsTest {
    @Test
    fun calculateWorkMonth_matchesBiweeklyRules() {
        val summary = Calculations.calculateWorkMonth(
            entries = listOf(
                WorkEntryInput(dayOfMonth = 1, hoursWorked = 89.0),
                WorkEntryInput(dayOfMonth = 16, hoursWorked = 101.0),
            ),
            params = WorkMonthParams(
                hourlyRate = 7500.0,
                monotributoAmount = 64270.78,
                monotributoQuincena = 1,
            ),
        )

        assertEquals(667500.0, summary.q1Pay, 0.01)
        assertEquals(757500.0, summary.q2Pay, 0.01)
        assertEquals(731770.78, summary.q1ToInvoice, 0.01)
        assertEquals(1425000.0, summary.monthTotal, 0.01)
    }

    @Test
    fun sortCardsByDueDate_ordersAscendingByDueDayThenName() {
        val sorted = Calculations.sortCardsByDueDate(
            listOf(
                CardSummary("1", "mp", 17, 268822.81, 0.0),
                CardSummary("2", "bna visa", 5, 131790.04, 131790.04),
                CardSummary("3", "Alquiler", 1, 583600.0, 583600.0),
                CardSummary("4", "bna master", 5, 132885.26, 132885.26),
            ),
        )

        assertEquals(listOf("Alquiler", "bna master", "bna visa", "mp"), sorted.map { it.name })
    }
}
