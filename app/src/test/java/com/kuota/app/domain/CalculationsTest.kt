package com.kuota.app.domain

import com.kuota.app.data.GitHubUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test
    fun resolveCardDatesForMonth_handlesPenultimateAndMonthRollover() {
        val card = CardRecord(
            id = "bna",
            name = "bna visa",
            dueDay = 1,
            closingRuleType = ClosingRuleType.NTH_WEEKDAY,
            closingOrdinal = -2,
            closingWeekday = 4, // Thursday
            dueOffsetDays = 13,
        )
        // Dec 2026: penultimate Thursday is Dec 24; +13d -> Jan 6, 2027, so uses Nov 19 + 13d = Dec 2
        val dec = Calculations.resolveCardDatesForMonth(card, 2026, 12)
        assertEquals(12, dec.dueDate.monthValue)
        assertEquals(2, dec.dueDate.dayOfMonth)
    }

    @Test
    fun fixedPlanLifecycleAndIndexation_workCorrectly() {
        val plan = ExpensePlanRecord(
            id = "p1",
            description = "Alquiler",
            kind = ExpenseKind.FIXED,
            installmentAmount = 100000.0,
            startYear = 2026,
            startMonth = 12,
            endedAtKey = "2027-06",
            indexType = IndexType.IPC,
            indexPeriodMonths = 4,
        )
        assertFalse(Calculations.isFixedPlanActiveInMonth(plan, 2026, 11))
        assertTrue(Calculations.isFixedPlanActiveInMonth(plan, 2026, 12))
        assertTrue(Calculations.isFixedPlanActiveInMonth(plan, 2027, 5))
        assertFalse(Calculations.isFixedPlanActiveInMonth(plan, 2027, 6))

        val rates = listOf(
            IndexRateRecord(IndexType.IPC, 2026, 12, 2.0),
            IndexRateRecord(IndexType.IPC, 2027, 1, 2.0),
            IndexRateRecord(IndexType.IPC, 2027, 2, 2.0),
            IndexRateRecord(IndexType.IPC, 2027, 3, 2.0),
        )
        assertEquals(100000.0, Calculations.resolveFixedAmountForMonth(plan, emptyList(), rates, 2027, 3), 0.01)
        assertEquals(108243.22, Calculations.resolveFixedAmountForMonth(plan, emptyList(), rates, 2027, 4), 0.01)
    }

    @Test
    fun githubUpdater_parsesReleaseRedirectAndComparesSemver() {
        val tag = GitHubUpdater.extractTagFromLocation("https://github.com/ValeryJL/kuota-android/releases/tag/v1.2.0")
        assertEquals("v1.2.0", tag)
        assertTrue(GitHubUpdater.compareSemver("1.2.0", "0.1.0") > 0)
        assertEquals(0, GitHubUpdater.compareSemver("0.1.0", "0.1.0"))
        assertTrue(GitHubUpdater.compareSemver("0.1.0", "0.2.0") < 0)
    }
}
