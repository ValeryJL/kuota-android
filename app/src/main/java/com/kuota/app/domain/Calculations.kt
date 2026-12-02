package com.kuota.app.domain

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

object Calculations {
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
}
