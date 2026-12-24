package com.kuota.app.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class ExpenseKind(val value: String) {
    SINGLE("single"),
    INSTALLMENTS("installments"),
    FIXED("fixed");

    companion object {
        fun fromValue(raw: String?): ExpenseKind =
            entries.firstOrNull { it.value == raw } ?: SINGLE
    }
}

enum class IndexType(val value: String) {
    NONE("none"),
    IPC("ipc"),
    ICL("icl");

    companion object {
        fun fromValue(raw: String?): IndexType =
            entries.firstOrNull { it.value == raw } ?: NONE
    }
}

enum class ClosingRuleType(val value: String) {
    FIXED_DAY("fixed_day"),
    NTH_WEEKDAY("nth_weekday");

    companion object {
        fun fromValue(raw: String?): ClosingRuleType =
            entries.firstOrNull { it.value == raw } ?: FIXED_DAY
    }
}

enum class PayPeriodType(val value: String) {
    MONTHLY("monthly"),
    WEEKLY("weekly"),
    BIWEEKLY("biweekly");

    companion object {
        fun fromValue(raw: String?): PayPeriodType =
            entries.firstOrNull { it.value == raw } ?: BIWEEKLY
    }
}

enum class AccentId(val id: String, val label: String, val hex: Long) {
    INDIGO("indigo", "Índigo", 0xFF2563EB),
    EMERALD("emerald", "Esmeralda", 0xFF10B981),
    ROSE("rose", "Rosa", 0xFFF43F5E),
    AMBER("amber", "Ámbar", 0xFFF59E0B),
    VIOLET("violet", "Violeta", 0xFF8B5CF6),
    CYAN("cyan", "Cian", 0xFF06B6D4);

    companion object {
        fun fromId(raw: String?): AccentId =
            entries.firstOrNull { it.id == raw } ?: INDIGO
    }
}

data class PaymentSpaceRecord(
    val id: String,
    val name: String,
    val spaceType: String,
    val ownerId: String,
    val householdId: String? = null,
)

data class CardRecord(
    val id: String,
    val userId: String? = null,
    val name: String,
    val dueDay: Int,
    val closingDay: Int? = null,
    val closingRuleType: ClosingRuleType = ClosingRuleType.FIXED_DAY,
    val closingOrdinal: Int? = null,
    val closingWeekday: Int? = null,
    val dueOffsetDays: Int? = null,
    val colorHex: String = "#2563EB",
    val network: String = "other",
    val spaceId: String? = null,
)

data class PaymentDateConfig(
    val id: String,
    val dayOfMonth: Int,
    val label: String,
    val cardIds: List<String> = emptyList(),
)

data class ExpensePlanRecord(
    val id: String,
    val paymentMethodId: String? = null,
    val spaceId: String? = null,
    val paymentDateId: String? = null,
    val description: String,
    val category: String = "General",
    val purchaseDate: String? = null,
    val kind: ExpenseKind = ExpenseKind.SINGLE,
    val installmentAmount: Double = 0.0,
    val totalInstallments: Int = 1,
    val startYear: Int,
    val startMonth: Int,
    val startInstallment: Int = 1,
    val endedAtKey: String? = null,
    val indexType: IndexType = IndexType.NONE,
    val indexPeriodMonths: Int? = null,
)

data class ExpenseInstallmentRecord(
    val id: String,
    val planId: String,
    val paymentMethodId: String? = null,
    val year: Int,
    val month: Int,
    val installmentNumber: Int,
    val amount: Double,
    val isPaid: Boolean = false,
)

data class FixedExpenseValueRecord(
    val id: String,
    val planId: String,
    val effectiveYear: Int,
    val effectiveMonth: Int,
    val amount: Double,
    val source: String = "manual",
)

data class FixedExpenseCardOverrideRecord(
    val id: String,
    val planId: String,
    val year: Int,
    val month: Int,
    val paymentMethodId: String?,
)

data class IndexRateRecord(
    val indexName: IndexType,
    val year: Int,
    val month: Int,
    val value: Double,
)

@Serializable
data class WorkEntryRecord(
    val id: String,
    val day: Int,
    val inTime: String = "07:00",
    val outTime: String = "17:00",
    val hours: Double,
    val notes: String = "",
)

data class IncomeItemRecord(
    val id: String,
    val name: String,
    val mode: String, // "fixed" | "percent"
    val value: Double,
    val isDefault: Boolean = false,
    val quincena: Int = 1,
    val effectiveYear: Int? = null,
    val effectiveMonth: Int? = null,
    val endedAtKey: String? = null,
)

@Serializable
data class SalaryPeriodSettlement(
    val periodIndex: Int,
    val hourlyRate: Double,
    val extrasAmount: Double = 0.0,
    val invoiced: Boolean = false,
    val invoicedAmount: Double? = null,
    val invoicedAt: String? = null,
    val extrasCollected: Boolean = false,
    val extrasCollectedAt: String? = null,
)

@Serializable
data class SalaryMonthSnapshot(
    val monthKey: String,
    val payPeriod: String,
    val periods: List<SalaryPeriodSettlement> = emptyList(),
    val totalHours: Double = 0.0,
    val totalInvoiced: Double = 0.0,
    val totalExtrasCollected: Double = 0.0,
    val closedAt: String = "",
)

enum class SideJobPayFrequency(val value: String) {
    PER_ENTRY("per_entry"),
    WEEKLY("weekly"),
    BIWEEKLY("biweekly"),
    MONTHLY("monthly");

    companion object {
        fun fromValue(raw: String?): SideJobPayFrequency =
            entries.firstOrNull { it.value == raw } ?: PER_ENTRY
    }
}

data class SideJobRecord(
    val id: String,
    val name: String,
    val client: String = "",
    val rateType: String = "fixed",
    val defaultRate: Double = 0.0,
    val payFrequency: SideJobPayFrequency = SideJobPayFrequency.PER_ENTRY,
    val payDay1: Int? = null,
    val payDay2: Int? = null,
    val payWeekday: Int? = null, // 0 = Sunday .. 6 = Saturday
    val payInArrears: Boolean = true,
    val currency: String = "ARS",
    val isActive: Boolean = true,
)

data class SideJobEntryRecord(
    val id: String,
    val sideJobId: String,
    val description: String,
    val rateType: String = "fixed",
    val hours: Double = 0.0,
    val hourlyRate: Double = 0.0,
    val amount: Double,
    val currency: String = "ARS",
    val collected: Boolean = false,
    val collectedAt: String? = null,
    val entryDate: String = "",
    val expectedPayDate: String? = null,
    val notes: String = "",
)

data class SpaceInviteMemberRecord(
    val id: String,
    val spaceId: String,
    val email: String,
    val role: String = "editor",
    val status: String = "pending",
    val inviterName: String = "",
    val inviterEmail: String = "",
)

data class UserProfileSettings(
    val fullName: String = "",
    val currency: String = "ARS",
    val currencyFormat: String = "es-AR",
    val defaultHourlyRate: Double = 7500.0,
    val defaultStartTime: String = "07:00",
    val defaultEndTime: String = "17:00",
    val includeHolidaysInAuto: Boolean = false,
    val salaryEnabled: Boolean = false,
    val payPeriod: PayPeriodType = PayPeriodType.BIWEEKLY,
    val accentId: AccentId = AccentId.INDIGO,
    val carryOverByMonth: Map<String, Double> = emptyMap(),
)

data class MonotributoCategory(
    val categoria: String,
    val total: Double,
)

data class IibbProvince(
    val id: String,
    val label: String,
    val amounts: Map<String, Double>,
)

object MonotributoHelper {
    val provinces: List<IibbProvince> = listOf(
        IibbProvince("none", "Solo Nacional (sin IIBB)", emptyMap()),
        IibbProvince(
            "arba_servicios",
            "Buenos Aires (ARBA · Servicios)",
            mapOf(
                "A" to 11505.0, "B" to 18720.0, "C" to 29260.0, "D" to 40685.0,
                "E" to 53850.0, "F" to 76250.0, "G" to 103490.0, "H" to 179010.0,
                "I" to 229420.0, "J" to 302140.0, "K" to 420750.0,
            ),
        ),
        IibbProvince(
            "caba_agip",
            "CABA (AGIP)",
            mapOf(
                "A" to 30025.0, "B" to 43990.0, "C" to 61675.0, "D" to 76570.0,
                "E" to 90070.0, "F" to 112880.0, "G" to 134990.0, "H" to 204810.0,
                "I" to 229250.0, "J" to 262530.0, "K" to 316525.0,
            ),
        ),
        IibbProvince(
            "chaco_atp",
            "Chaco (ATP)",
            mapOf(
                "A" to 10416.0, "B" to 16686.0, "C" to 24125.0, "D" to 38587.0,
                "E" to 51527.0, "F" to 64410.0, "G" to 77281.0, "H" to 115675.0,
                "I" to 138278.0, "J" to 161857.0, "K" to 187053.0,
            ),
        ),
    )

    fun getIibbForCategory(provinceId: String, categoria: String): Double =
        provinces.firstOrNull { it.id == provinceId }
            ?.amounts
            ?.get(categoria.uppercase())
            ?: 0.0
}

data class KuotaState(
    val profile: UserProfileSettings = UserProfileSettings(),
    val sharedSpaceIncome: Double = 0.0,
    val sharedPrevMonthQ2Income: Double = 0.0,
    val sharedCurrentMonthQ1Income: Double = 0.0,
    val sharedCurrentMonthQ2Income: Double = 0.0,
    val sharedExtrasIncome: Double = 0.0,
    val sharedExtrasWave1Income: Double = 0.0,
    val sharedExtrasWave2Income: Double = 0.0,
    val spaces: List<PaymentSpaceRecord> = emptyList(),
    val cards: List<CardRecord> = emptyList(),
    val paymentDates: List<PaymentDateConfig> = emptyList(),
    val plans: List<ExpensePlanRecord> = emptyList(),
    val installments: List<ExpenseInstallmentRecord> = emptyList(),
    val fixedValues: List<FixedExpenseValueRecord> = emptyList(),
    val fixedCardOverrides: List<FixedExpenseCardOverrideRecord> = emptyList(),
    val indexRates: List<IndexRateRecord> = emptyList(),
    val workEntriesByMonth: Map<String, List<WorkEntryRecord>> = emptyMap(),
    val holidaysByMonth: Map<String, List<Int>> = emptyMap(),
    val salaryPeriodsByMonth: Map<String, List<SalaryPeriodSettlement>> = emptyMap(),
    val salaryHistory: Map<String, SalaryMonthSnapshot> = emptyMap(),
    val incomeItems: List<IncomeItemRecord> = emptyList(),
    val sideJobs: List<SideJobRecord> = emptyList(),
    val sideJobEntries: List<SideJobEntryRecord> = emptyList(),
    val spaceMembers: List<SpaceInviteMemberRecord> = emptyList(),
)

@Suppress("unused")
@Serializable
data class MonotributoApiResponse(
    val categorias: List<MonotributoApiItem> = emptyList(),
)

@Suppress("unused")
@Serializable
data class MonotributoApiItem(
    val categoria: String? = null,
    @SerialName("total_mensual")
    val totalMensual: MonotributoTotalMensual? = null,
)

@Suppress("unused")
@Serializable
data class MonotributoTotalMensual(
    val servicios: Double? = null,
    @SerialName("venta_cosas_muebles")
    val ventaCosasMuebles: Double? = null,
)

@Suppress("unused")
@Serializable
data class ArgentinaDatosIndexRow(
    val fecha: String = "",
    val valor: Double = 0.0,
)
