package com.kuota.app.domain

import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

data class WorkEntryInput(
    val dayOfMonth: Int,
    val hoursWorked: Double,
)

data class WorkMonthParams(
    val hourlyRate: Double,
    val monotributoAmount: Double,
    val monotributoQuincena: Int = 1,
    val q1Extras: Double = 0.0,
    val q2Extras: Double = 0.0,
)

data class WorkMonthSummary(
    val q1Hours: Double,
    val q2Hours: Double,
    val q1Pay: Double,
    val q2Pay: Double,
    val q1ToInvoice: Double,
    val q2ToInvoice: Double,
    val q1Total: Double,
    val q2Total: Double,
    val monthTotal: Double,
)

data class CardSummary(
    val id: String,
    val name: String,
    val dueDay: Int,
    val totalAmount: Double,
    val paidAmount: Double,
)

data class ResolvedCardDates(
    val closingDate: LocalDate?,
    val dueDate: LocalDate,
)

data class SalaryCalculationResult(
    val basePay: Double,
    val itemsTotal: Double,
    val toInvoice: Double,
    val sideJobsTotal: Double,
    val grandTotal: Double,
)

data class CurrencySideJobTotals(
    val collected: Double = 0.0,
    val pending: Double = 0.0,
    val collectedWave1: Double = 0.0,
    val collectedWave2: Double = 0.0,
    val pendingWave1: Double = 0.0,
    val pendingWave2: Double = 0.0,
    val total: Double = 0.0,
)

data class ForeignCurrencySideJobTotals(
    val currency: String,
    val totals: CurrencySideJobTotals,
)

data class SideJobsMonthSummary(
    val profileCurrency: CurrencySideJobTotals,
    val byCurrency: Map<String, CurrencySideJobTotals>,
    val foreignCurrencies: List<ForeignCurrencySideJobTotals>,
)

object Calculations {
    private val monthNames = listOf(
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre",
    )

    fun getMonthName(month: Int): String =
        monthNames.getOrElse((month - 1).coerceIn(0, 11)) { "Mes" }

    fun getMonthKey(year: Int, month: Int): String =
        String.format(Locale.US, "%04d-%02d", year, month)

    fun calculateWorkMonth(
        entries: List<WorkEntryInput>,
        params: WorkMonthParams,
    ): WorkMonthSummary {
        val q1Hours = entries.filter { it.dayOfMonth <= 15 }.sumOf { it.hoursWorked }
        val q2Hours = entries.filter { it.dayOfMonth > 15 }.sumOf { it.hoursWorked }

        val q1Pay = q1Hours * params.hourlyRate
        val q2Pay = q2Hours * params.hourlyRate
        val q1ToInvoice = q1Pay + if (params.monotributoQuincena == 1) params.monotributoAmount else 0.0
        val q2ToInvoice = q2Pay + if (params.monotributoQuincena == 2) params.monotributoAmount else 0.0
        val q1Total = q1Pay + params.q1Extras
        val q2Total = q2Pay + params.q2Extras

        return WorkMonthSummary(
            q1Hours = q1Hours,
            q2Hours = q2Hours,
            q1Pay = q1Pay,
            q2Pay = q2Pay,
            q1ToInvoice = q1ToInvoice,
            q2ToInvoice = q2ToInvoice,
            q1Total = q1Total,
            q2Total = q2Total,
            monthTotal = q1Total + q2Total,
        )
    }

    fun sortCardsByDueDate(cards: List<CardSummary>): List<CardSummary> =
        cards.sortedWith(compareBy<CardSummary> { it.dueDay }.thenBy { it.name })

    private fun jsDayToDayOfWeek(jsWeekday: Int): DayOfWeek = when (jsWeekday) {
        0 -> DayOfWeek.SUNDAY
        1 -> DayOfWeek.MONDAY
        2 -> DayOfWeek.TUESDAY
        3 -> DayOfWeek.WEDNESDAY
        4 -> DayOfWeek.THURSDAY
        5 -> DayOfWeek.FRIDAY
        else -> DayOfWeek.SATURDAY
    }

    private fun getNthWeekdayOfMonth(year: Int, month: Int, ordinal: Int, jsWeekday: Int): LocalDate {
        val targetDow = jsDayToDayOfWeek(jsWeekday)
        val ym = YearMonth.of(year, month)
        if (ordinal < 0) {
            val lastDay = ym.atEndOfMonth()
            val diff = (lastDay.dayOfWeek.value - targetDow.value + 7) % 7
            return lastDay.minusDays(diff.toLong()).plusWeeks((ordinal + 1).toLong())
        }
        val firstDay = ym.atDay(1)
        val offset = (targetDow.value - firstDay.dayOfWeek.value + 7) % 7
        return firstDay.plusDays(offset.toLong()).plusWeeks((ordinal - 1).toLong())
    }

    private fun computeNthWeekdayDueDate(
        card: CardRecord,
        closingYear: Int,
        closingMonth: Int,
    ): ResolvedCardDates {
        val closingDate = getNthWeekdayOfMonth(
            closingYear,
            closingMonth,
            card.closingOrdinal ?: 3,
            card.closingWeekday ?: 4,
        )
        val offset = card.dueOffsetDays ?: 13
        var dueDate = closingDate.plusDays(offset.toLong())
        if (dueDate.dayOfWeek == DayOfWeek.SATURDAY) {
            dueDate = dueDate.minusDays(1)
        } else if (dueDate.dayOfWeek == DayOfWeek.SUNDAY) {
            dueDate = dueDate.minusDays(2)
        }
        return ResolvedCardDates(closingDate = closingDate, dueDate = dueDate)
    }

    fun resolveCardDatesForMonth(card: CardRecord, year: Int, month: Int): ResolvedCardDates {
        if (
            card.closingRuleType == ClosingRuleType.NTH_WEEKDAY &&
            card.closingOrdinal != null &&
            card.closingWeekday != null
        ) {
            val current = computeNthWeekdayDueDate(card, year, month)
            val dueTotal = current.dueDate.year * 12 + (current.dueDate.monthValue - 1)
            val targetTotal = year * 12 + (month - 1)
            if (dueTotal > targetTotal) {
                val prevYm = YearMonth.of(year, month).minusMonths(1)
                return computeNthWeekdayDueDate(card, prevYm.year, prevYm.monthValue)
            }
            return current
        }

        val ym = YearMonth.of(year, month)
        val daysInMonth = ym.lengthOfMonth()
        val dueDate = LocalDate.of(year, month, min(card.dueDay.coerceAtLeast(1), daysInMonth))
        val closingDate = card.closingDay?.let {
            LocalDate.of(year, month, min(it.coerceAtLeast(1), daysInMonth))
        }
        return ResolvedCardDates(closingDate = closingDate, dueDate = dueDate)
    }

    fun sortCardRecordsByDueDate(cards: List<CardRecord>, year: Int, month: Int): List<CardRecord> =
        cards.sortedWith(
            compareBy<CardRecord> { resolveCardDatesForMonth(it, year, month).dueDate }
                .thenBy { it.name.lowercase(Locale.ROOT) },
        )

    fun isFixedPlanActiveInMonth(plan: ExpensePlanRecord, year: Int, month: Int): Boolean {
        if (plan.kind != ExpenseKind.FIXED) return false
        val targetKey = getMonthKey(year, month)
        val startKey = getMonthKey(plan.startYear, plan.startMonth)
        if (targetKey < startKey) return false
        val endKey = plan.endedAtKey
        if (endKey != null && targetKey >= endKey) return false
        return true
    }

    fun isIncomeItemActiveInMonth(item: IncomeItemRecord, year: Int, month: Int): Boolean {
        val targetKey = getMonthKey(year, month)
        if (item.effectiveYear != null && item.effectiveMonth != null) {
            val startKey = getMonthKey(item.effectiveYear, item.effectiveMonth)
            if (targetKey < startKey) return false
        }
        val endKey = item.endedAtKey
        if (endKey != null && targetKey >= endKey) return false
        return true
    }

    fun resolveFixedExpenseValue(
        history: List<FixedExpenseValueRecord>,
        year: Int,
        month: Int,
    ): FixedExpenseValueRecord? {
        val targetKey = year * 12 + month
        var best: FixedExpenseValueRecord? = null
        var bestKey = -1
        for (point in history) {
            val key = point.effectiveYear * 12 + point.effectiveMonth
            if (key <= targetKey && key >= bestKey) {
                best = point
                bestKey = key
            }
        }
        return best
    }

    fun resolveFixedAmountForMonth(
        plan: ExpensePlanRecord,
        planHistory: List<FixedExpenseValueRecord>,
        indexRates: List<IndexRateRecord>,
        year: Int,
        month: Int,
    ): Double {
        val activeVal = resolveFixedExpenseValue(planHistory, year, month)
        val baseAmount = activeVal?.amount ?: plan.installmentAmount
        val periodMonths = plan.indexPeriodMonths ?: 0
        if (plan.indexType == IndexType.NONE || periodMonths <= 0) return baseAmount

        val baseYear = activeVal?.effectiveYear ?: plan.startYear
        val baseMonth = activeVal?.effectiveMonth ?: plan.startMonth
        val baseTotal = baseYear * 12 + (baseMonth - 1)
        val targetTotal = year * 12 + (month - 1)
        val monthsElapsed = targetTotal - baseTotal
        if (monthsElapsed <= 0) return baseAmount

        val periodsElapsed = floor(monthsElapsed.toDouble() / periodMonths).toInt()
        if (periodsElapsed <= 0) return baseAmount

        val matchingRates = indexRates
            .filter { it.indexName == plan.indexType }
            .sortedBy { it.year * 12 + it.month }
        if (matchingRates.isEmpty()) return baseAmount

        val rateByTotal = matchingRates.associate { (it.year * 12 + (it.month - 1)) to it.value }
        val recent = matchingRates.takeLast(3).map { it.value }
        val fallbackRate = recent.average()

        var factor = 1.0
        val totalIndexedMonths = periodsElapsed * periodMonths
        for (k in 0 until totalIndexedMonths) {
            val r = rateByTotal[baseTotal + k] ?: fallbackRate
            factor *= 1.0 + r / 100.0
        }
        return (baseAmount * factor * 100.0).roundToInt() / 100.0
    }

    fun getPeriodIndexForDay(day: Int, payPeriod: PayPeriodType): Int = when (payPeriod) {
        PayPeriodType.MONTHLY -> 1
        PayPeriodType.BIWEEKLY -> if (day <= 15) 1 else 2
        PayPeriodType.WEEKLY -> min(5, ceil(day / 7.0).toInt())
    }

    fun getDefaultArgentinaHolidays(month: Int): List<Int> = when (month) {
        1 -> listOf(1)
        3 -> listOf(24)
        4 -> listOf(2)
        5 -> listOf(1, 25)
        6 -> listOf(17, 20)
        7 -> listOf(9)
        12 -> listOf(8, 25)
        else -> emptyList()
    }

    fun getWorkingDaysInMonth(year: Int, month: Int, holidays: List<Int> = emptyList()): List<Int> {
        val ym = YearMonth.of(year, month)
        val holidaySet = holidays.toSet()
        return (1..ym.lengthOfMonth()).filter { d ->
            val dow = LocalDate.of(year, month, d).dayOfWeek
            dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY && !holidaySet.contains(d)
        }
    }

    fun calculateHoursFromTimes(inTime: String, outTime: String): Double {
        val inParts = inTime.split(":").mapNotNull { it.toIntOrNull() }
        val outParts = outTime.split(":").mapNotNull { it.toIntOrNull() }
        if (inParts.size != 2 || outParts.size != 2) return 0.0
        val diff = outParts[0] * 60 + outParts[1] - (inParts[0] * 60 + inParts[1])
        return if (diff > 0) ((diff / 60.0) * 100.0).roundToInt() / 100.0 else 0.0
    }

    fun calculateFullSalarySummary(
        totalHours: Double,
        hourlyRate: Double,
        incomeItems: List<IncomeItemRecord>,
        sideJobsTotal: Double,
    ): SalaryCalculationResult {
        val basePay = totalHours * hourlyRate
        var itemsTotal = 0.0
        for (item in incomeItems) {
            itemsTotal += if (item.mode == "fixed") item.value else (basePay * item.value) / 100.0
        }
        val toInvoice = basePay + itemsTotal
        return SalaryCalculationResult(
            basePay = basePay,
            itemsTotal = itemsTotal,
            toInvoice = toInvoice,
            sideJobsTotal = sideJobsTotal,
            grandTotal = toInvoice + sideJobsTotal,
        )
    }

    fun formatCurrency(
        amount: Double,
        currency: String = "ARS",
        localeTag: String = "es-AR",
    ): String {
        val locale = Locale.forLanguageTag(localeTag)
        val fmt = NumberFormat.getCurrencyInstance(locale)
        runCatching {
            fmt.currency = java.util.Currency.getInstance(currency)
        }
        fmt.minimumFractionDigits = 2
        fmt.maximumFractionDigits = 2
        return fmt.format(amount)
    }

    private fun parseIsoDateOrNull(iso: String?): LocalDate? {
        val trimmed = iso?.trim().orEmpty()
        if (trimmed.length < 10) return null
        return runCatching { LocalDate.parse(trimmed.substring(0, 10)) }.getOrNull()
    }

    private fun clampDayInMonth(year: Int, month: Int, day: Int): LocalDate {
        val ym = YearMonth.of(year, month)
        return ym.atDay(day.coerceIn(1, ym.lengthOfMonth()))
    }

    /**
     * Computes expected pay date (`YYYY-MM-DD`) matching Kuota Web's `computeExpectedPayDate`:
     * - `BIWEEKLY` (default payDay1=1, payDay2=16): day 1..15 -> payDay2 of M; day 16..end -> payDay1 of M+1.
     * - `WEEKLY`: next date on or after `entryDate` matching `payWeekday` (0=Sunday..6=Saturday).
     * - `MONTHLY`: `payDay1` (default 1) of M+1 if `payInArrears` else M.
     * - `PER_ENTRY` (or missing job): defaults to `entryDate`.
     */
    fun computeExpectedSideJobPayDate(
        entryDate: String,
        job: SideJobRecord? = null,
    ): String {
        val parsed = parseIsoDateOrNull(entryDate) ?: return entryDate
        val frequency = job?.payFrequency ?: SideJobPayFrequency.PER_ENTRY
        val resolved: LocalDate = when (frequency) {
            SideJobPayFrequency.PER_ENTRY -> parsed
            SideJobPayFrequency.BIWEEKLY -> {
                val payDay1 = job?.payDay1 ?: 1
                val payDay2 = job?.payDay2 ?: 16
                if (parsed.dayOfMonth <= 15) {
                    clampDayInMonth(parsed.year, parsed.monthValue, payDay2)
                } else {
                    val nextYm = YearMonth.of(parsed.year, parsed.monthValue).plusMonths(1)
                    clampDayInMonth(nextYm.year, nextYm.monthValue, payDay1)
                }
            }
            SideJobPayFrequency.WEEKLY -> {
                val targetJsWeekday = job?.payWeekday?.takeIf { it in 0..6 } ?: 5
                val targetDow = jsDayToDayOfWeek(targetJsWeekday)
                val currentJsWeekday = parsed.dayOfWeek.value % 7 // Sun=0..Sat=6
                val targetJsNormalized = targetDow.value % 7
                val delta = (targetJsNormalized - currentJsWeekday + 7) % 7
                parsed.plusDays(delta.toLong())
            }
            SideJobPayFrequency.MONTHLY -> {
                val payDay1 = job?.payDay1 ?: 1
                val inArrears = job?.payInArrears ?: true
                val targetYm = if (inArrears) {
                    YearMonth.of(parsed.year, parsed.monthValue).plusMonths(1)
                } else {
                    YearMonth.of(parsed.year, parsed.monthValue)
                }
                clampDayInMonth(targetYm.year, targetYm.monthValue, payDay1)
            }
        }
        return resolved.toString()
    }

    /**
     * Effective pay date for a side-job entry (`expectedPayDate` falling back to `entryDate`).
     * Never uses `collectedAt`.
     */
    fun getEffectiveSideJobPayDate(entry: SideJobEntryRecord): String =
        entry.expectedPayDate?.takeIf { it.isNotBlank() } ?: entry.entryDate

    fun isSideJobEntryInPayMonth(entry: SideJobEntryRecord, targetMonthKey: String): Boolean {
        val ref = getEffectiveSideJobPayDate(entry)
        return ref.length >= 7 && ref.substring(0, 7) == targetMonthKey
    }

    /**
     * Routes a side-job pay date to Wave 1 (`day <= 15`) or Wave 2 (`day > 15`).
     */
    fun getSideJobWave(dateStr: String): Int {
        val parsed = parseIsoDateOrNull(dateStr) ?: return 1
        return if (parsed.dayOfMonth <= 15) 1 else 2
    }

    fun getSideJobWave(entry: SideJobEntryRecord): Int =
        getSideJobWave(getEffectiveSideJobPayDate(entry))

    fun summarizeSideJobsForMonth(
        entries: List<SideJobEntryRecord>,
        targetMonthKey: String,
        profileCurrency: String,
    ): SideJobsMonthSummary {
        val buckets = mutableMapOf<String, CurrencySideJobTotals>()
        for (entry in entries) {
            if (!isSideJobEntryInPayMonth(entry, targetMonthKey)) continue
            val cur = entry.currency.ifBlank { profileCurrency.ifBlank { "ARS" } }
            val prev = buckets[cur] ?: CurrencySideJobTotals()
            val wave = getSideJobWave(entry)
            val next = if (entry.collected) {
                prev.copy(
                    collected = prev.collected + entry.amount,
                    collectedWave1 = prev.collectedWave1 + if (wave == 1) entry.amount else 0.0,
                    collectedWave2 = prev.collectedWave2 + if (wave == 2) entry.amount else 0.0,
                    total = prev.total + entry.amount,
                )
            } else {
                prev.copy(
                    pending = prev.pending + entry.amount,
                    pendingWave1 = prev.pendingWave1 + if (wave == 1) entry.amount else 0.0,
                    pendingWave2 = prev.pendingWave2 + if (wave == 2) entry.amount else 0.0,
                    total = prev.total + entry.amount,
                )
            }
            buckets[cur] = next
        }

        val profileTotals = buckets[profileCurrency] ?: CurrencySideJobTotals()
        val foreign = buckets.entries
            .filter { (cur, totals) -> cur != profileCurrency && totals.total > 0.0 }
            .sortedBy { it.key }
            .map { (cur, totals) -> ForeignCurrencySideJobTotals(cur, totals) }

        return SideJobsMonthSummary(
            profileCurrency = profileTotals,
            byCurrency = buckets,
            foreignCurrencies = foreign,
        )
    }

    private val CARRY_OVER_MONTH_KEY_REGEX = Regex("^\\d{4}-\\d{2}$")

    fun sanitizeCarryOverByMonth(raw: Map<String, Double>?): Map<String, Double> {
        if (raw.isNullOrEmpty()) return emptyMap()
        return raw.filter { (key, value) ->
            CARRY_OVER_MONTH_KEY_REGEX.matches(key) && value.isFinite()
        }
    }

    fun setCarryOverForMonth(
        map: Map<String, Double>,
        monthKey: String,
        value: Double?,
    ): Map<String, Double> {
        val next = map.toMutableMap()
        if (value == null) {
            next.remove(monthKey)
            return next
        }
        if (CARRY_OVER_MONTH_KEY_REGEX.matches(monthKey) && value.isFinite()) {
            next[monthKey] = value
        }
        return next
    }
}
