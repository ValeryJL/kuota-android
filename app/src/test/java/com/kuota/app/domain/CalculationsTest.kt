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

    @Test
    fun computeExpectedSideJobPayDate_matchesWebScheduleRules() {
        assertEquals("2026-03-10", Calculations.computeExpectedSideJobPayDate("2026-03-10", null))

        val biweekly = SideJobRecord(
            id = "sj-1",
            name = "Freelance",
            payFrequency = SideJobPayFrequency.BIWEEKLY,
            payDay1 = 1,
            payDay2 = 16,
        )
        assertEquals("2026-03-16", Calculations.computeExpectedSideJobPayDate("2026-03-01", biweekly))
        assertEquals("2026-03-16", Calculations.computeExpectedSideJobPayDate("2026-03-15", biweekly))
        assertEquals("2026-04-01", Calculations.computeExpectedSideJobPayDate("2026-03-16", biweekly))
        assertEquals("2027-01-01", Calculations.computeExpectedSideJobPayDate("2026-12-20", biweekly))

        val biweeklyClamped = biweekly.copy(payDay1 = 30, payDay2 = 30)
        assertEquals("2026-02-28", Calculations.computeExpectedSideJobPayDate("2026-02-10", biweeklyClamped))
        assertEquals("2028-02-29", Calculations.computeExpectedSideJobPayDate("2028-02-10", biweeklyClamped))
        assertEquals("2026-02-28", Calculations.computeExpectedSideJobPayDate("2026-01-20", biweeklyClamped))
        assertEquals("2028-02-29", Calculations.computeExpectedSideJobPayDate("2028-01-20", biweeklyClamped))

        val weeklyFri = SideJobRecord(
            id = "sj-2",
            name = "Classes",
            payFrequency = SideJobPayFrequency.WEEKLY,
            payWeekday = 5, // Friday
        )
        assertEquals("2026-03-13", Calculations.computeExpectedSideJobPayDate("2026-03-09", weeklyFri))
        assertEquals("2026-03-13", Calculations.computeExpectedSideJobPayDate("2026-03-13", weeklyFri))
        assertEquals("2026-03-20", Calculations.computeExpectedSideJobPayDate("2026-03-14", weeklyFri))
        assertEquals("2027-01-01", Calculations.computeExpectedSideJobPayDate("2026-12-30", weeklyFri))

        val monthlyArrears = SideJobRecord(
            id = "sj-3",
            name = "Retainer",
            payFrequency = SideJobPayFrequency.MONTHLY,
            payDay1 = 31,
            payInArrears = true,
        )
        assertEquals("2026-02-28", Calculations.computeExpectedSideJobPayDate("2026-01-10", monthlyArrears))
        assertEquals("2028-02-29", Calculations.computeExpectedSideJobPayDate("2028-01-10", monthlyArrears))
        assertEquals(
            "2026-03-20",
            Calculations.computeExpectedSideJobPayDate(
                "2026-03-10",
                monthlyArrears.copy(payDay1 = 20, payInArrears = false),
            ),
        )
    }

    @Test
    fun summarizeSideJobsForMonth_splitsWavesAndCurrenciesIgnoringCollectedAt() {
        val entries = listOf(
            SideJobEntryRecord(
                id = "e1",
                sideJobId = "sj-1",
                description = "W1 ARS collected late",
                amount = 40000.0,
                currency = "ARS",
                collected = true,
                collectedAt = "2026-05-10T10:00:00Z",
                entryDate = "2026-03-25",
                expectedPayDate = "2026-04-01",
            ),
            SideJobEntryRecord(
                id = "e2",
                sideJobId = "sj-1",
                description = "W2 ARS collected",
                amount = 60000.0,
                currency = "ARS",
                collected = true,
                collectedAt = "2026-04-17T10:00:00Z",
                entryDate = "2026-04-10",
                expectedPayDate = "2026-04-16",
            ),
            SideJobEntryRecord(
                id = "e3",
                sideJobId = "sj-1",
                description = "W2 ARS pending",
                amount = 25000.0,
                currency = "ARS",
                collected = false,
                entryDate = "2026-04-12",
                expectedPayDate = "2026-04-20",
            ),
            SideJobEntryRecord(
                id = "e4",
                sideJobId = "sj-2",
                description = "USD collected",
                amount = 300.0,
                currency = "USD",
                collected = true,
                entryDate = "2026-04-05",
                expectedPayDate = "2026-04-05",
            ),
            SideJobEntryRecord(
                id = "e5",
                sideJobId = "sj-1",
                description = "Next month ignored",
                amount = 99999.0,
                currency = "ARS",
                collected = true,
                collectedAt = "2026-04-29T10:00:00Z",
                entryDate = "2026-04-20",
                expectedPayDate = "2026-05-01",
            ),
        )

        assertEquals(1, Calculations.getSideJobWave("2026-04-15"))
        assertEquals(2, Calculations.getSideJobWave("2026-04-16"))
        assertTrue(Calculations.isSideJobEntryInPayMonth(entries[0], "2026-04"))
        assertFalse(Calculations.isSideJobEntryInPayMonth(entries[0], "2026-05"))

        val summary = Calculations.summarizeSideJobsForMonth(entries, "2026-04", "ARS")
        assertEquals(100000.0, summary.profileCurrency.collected, 0.01)
        assertEquals(40000.0, summary.profileCurrency.collectedWave1, 0.01)
        assertEquals(60000.0, summary.profileCurrency.collectedWave2, 0.01)
        assertEquals(25000.0, summary.profileCurrency.pending, 0.01)
        assertEquals(25000.0, summary.profileCurrency.pendingWave2, 0.01)
        assertEquals(1, summary.foreignCurrencies.size)
        assertEquals("USD", summary.foreignCurrencies[0].currency)
        assertEquals(300.0, summary.foreignCurrencies[0].totals.collected, 0.01)
    }

    @Test
    fun carryOverByMonth_sanitizesIsolatesMonthsAndResetsTargetOnly() {
        val sanitized = Calculations.sanitizeCarryOverByMonth(
            mapOf(
                "2026-12" to 15000.5,
                "2027-01" to -3200.25,
                "2027-02" to 0.0,
                "2027-3" to 100.0,
                "invalid" to 500.0,
                "2027-04" to Double.NaN,
                "2027-05" to Double.POSITIVE_INFINITY,
            ),
        )
        assertEquals(
            mapOf(
                "2026-12" to 15000.5,
                "2027-01" to -3200.25,
                "2027-02" to 0.0,
            ),
            sanitized,
        )
        assertEquals(emptyMap<String, Double>(), Calculations.sanitizeCarryOverByMonth(null))

        val initial = emptyMap<String, Double>()
        val decOnly = Calculations.setCarryOverForMonth(initial, "2026-12", 25000.0)
        val decAndJan = Calculations.setCarryOverForMonth(decOnly, "2027-01", 12000.0)
        val allThree = Calculations.setCarryOverForMonth(decAndJan, "2027-02", -500.0)

        assertEquals(emptyMap<String, Double>(), initial)
        assertEquals(mapOf("2026-12" to 25000.0), decOnly)
        assertEquals(
            mapOf("2026-12" to 25000.0, "2027-01" to 12000.0, "2027-02" to -500.0),
            allThree,
        )

        val resetJan = Calculations.setCarryOverForMonth(allThree, "2027-01", null)
        assertEquals(mapOf("2026-12" to 25000.0, "2027-02" to -500.0), resetJan)
        assertEquals(12000.0, allThree["2027-01"] ?: 0.0, 0.01)

        assertEquals(resetJan, Calculations.setCarryOverForMonth(resetJan, "bad-key", 100.0))
        assertEquals(resetJan, Calculations.setCarryOverForMonth(resetJan, "2027-03", Double.NaN))
    }
}
