package com.kuota.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class ProfileDto(
    val id: String,
    @SerialName("full_name") val fullName: String? = null,
    val currency: String? = null,
    @SerialName("currency_format") val currencyFormat: String? = null,
    @SerialName("default_hourly_rate") val defaultHourlyRate: Double? = null,
    @SerialName("default_start_time") val defaultStartTime: String? = null,
    @SerialName("default_end_time") val defaultEndTime: String? = null,
    @SerialName("include_holidays_in_auto") val includeHolidaysInAuto: Boolean? = null,
    @SerialName("carry_over_by_month") val carryOverByMonth: Map<String, Double>? = null,
    @SerialName("pay_period") val payPeriod: String? = null,
    @SerialName("salary_enabled") val salaryEnabled: Boolean? = null,
    @SerialName("accent_id") val accentId: String? = null,
)

@Serializable
data class PaymentSpaceDto(
    val id: String,
    val name: String,
    @SerialName("space_type") val spaceType: String = "family",
    @SerialName("owner_id") val ownerId: String,
    @SerialName("household_id") val householdId: String? = null,
)

@Serializable
data class PaymentMethodDto(
    val id: String,
    @SerialName("user_id") val userId: String? = null,
    val name: String,
    @SerialName("due_day") val dueDay: Int = 1,
    @SerialName("closing_day") val closingDay: Int? = null,
    @SerialName("closing_rule_type") val closingRuleType: String? = null,
    @SerialName("closing_ordinal") val closingOrdinal: Int? = null,
    @SerialName("closing_weekday") val closingWeekday: Int? = null,
    @SerialName("due_offset_days") val dueOffsetDays: Int? = null,
    @SerialName("color_hex") val colorHex: String? = null,
    val network: String? = null,
    @SerialName("space_id") val spaceId: String? = null,
    @SerialName("is_active") val isActive: Boolean = true,
)

@Serializable
data class PaymentDateDto(
    val id: String,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("day_of_month") val dayOfMonth: Int,
    val label: String? = null,
    @SerialName("sort_order") val sortOrder: Int? = null,
)

@Serializable
data class PaymentDateCardDto(
    @SerialName("payment_date_id") val paymentDateId: String,
    @SerialName("payment_method_id") val paymentMethodId: String,
)

@Serializable
data class ExpensePlanDto(
    val id: String,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("payment_method_id") val paymentMethodId: String? = null,
    @SerialName("space_id") val spaceId: String? = null,
    @SerialName("payment_date_id") val paymentDateId: String? = null,
    val description: String,
    val category: String? = null,
    @SerialName("purchase_date") val purchaseDate: String? = null,
    val kind: String? = null,
    @SerialName("installment_amount") val installmentAmount: Double = 0.0,
    @SerialName("total_installments") val totalInstallments: Int = 1,
    @SerialName("start_year") val startYear: Int,
    @SerialName("start_month") val startMonth: Int,
    @SerialName("start_installment") val startInstallment: Int = 1,
    @SerialName("is_recurring_fixed") val isRecurringFixed: Boolean? = null,
    @SerialName("ended_at_key") val endedAtKey: String? = null,
    @SerialName("index_type") val indexType: String? = null,
    @SerialName("index_period_months") val indexPeriodMonths: Int? = null,
)

@Serializable
data class ExpenseInstallmentDto(
    val id: String,
    @SerialName("plan_id") val planId: String,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("payment_method_id") val paymentMethodId: String? = null,
    val year: Int,
    val month: Int,
    @SerialName("installment_number") val installmentNumber: Int,
    val amount: Double = 0.0,
    @SerialName("is_paid") val isPaid: Boolean = false,
)

@Serializable
data class FixedExpenseValueDto(
    val id: String? = null,
    @SerialName("plan_id") val planId: String,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("effective_year") val effectiveYear: Int,
    @SerialName("effective_month") val effectiveMonth: Int,
    val amount: Double = 0.0,
    val source: String = "manual",
)

@Serializable
data class FixedExpenseCardOverrideDto(
    val id: String,
    @SerialName("plan_id") val planId: String,
    @SerialName("user_id") val userId: String? = null,
    val year: Int,
    val month: Int,
    @SerialName("payment_method_id") val paymentMethodId: String? = null,
)

@Serializable
data class IncomeItemDto(
    val id: String,
    @SerialName("user_id") val userId: String? = null,
    val name: String,
    val mode: String = "fixed",
    val value: Double = 0.0,
    @SerialName("is_default") val isDefault: Boolean = false,
    val quincena: Int = 1,
    @SerialName("effective_year") val effectiveYear: Int? = null,
    @SerialName("effective_month") val effectiveMonth: Int? = null,
    @SerialName("ended_at_key") val endedAtKey: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class SalaryMonthStateDto(
    @SerialName("user_id") val userId: String,
    @SerialName("month_key") val monthKey: String,
    val entries: JsonElement? = null,
    val periods: JsonElement? = null,
    val holidays: JsonElement? = null,
    val snapshot: JsonElement? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class SideJobDto(
    val id: String,
    @SerialName("user_id") val userId: String? = null,
    val name: String,
    val client: String? = null,
    @SerialName("rate_type") val rateType: String? = null,
    @SerialName("default_rate") val defaultRate: Double? = null,
    @SerialName("pay_frequency") val payFrequency: String? = null,
    @SerialName("pay_day_1") val payDay1: Int? = null,
    @SerialName("pay_day_2") val payDay2: Int? = null,
    @SerialName("pay_weekday") val payWeekday: Int? = null,
    @SerialName("pay_in_arrears") val payInArrears: Boolean? = null,
    val currency: String? = null,
    @SerialName("is_active") val isActive: Boolean? = null,
)

@Serializable
data class SideJobEntryDto(
    val id: String,
    @SerialName("side_job_id") val sideJobId: String,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("entry_date") val entryDate: String = "",
    @SerialName("expected_pay_date") val expectedPayDate: String? = null,
    val hours: Double? = null,
    val amount: Double = 0.0,
    val description: String? = null,
    val currency: String? = null,
    val collected: Boolean? = null,
    @SerialName("collected_at") val collectedAt: String? = null,
    val notes: String? = null,
)

@Serializable
data class SpaceInviteDto(
    val id: String,
    @SerialName("space_id") val spaceId: String,
    @SerialName("invited_email") val invitedEmail: String,
    val role: String? = null,
    val status: String = "pending",
    @SerialName("inviter_name") val inviterName: String? = null,
    @SerialName("inviter_email") val inviterEmail: String? = null,
)

@Serializable
data class MonthlyBalanceDto(
    @SerialName("user_id") val userId: String,
    val year: Int,
    val month: Int,
    @SerialName("expected_salary") val expectedSalary: Double? = null,
    @SerialName("actual_salary_override") val actualSalaryOverride: Double? = null,
    @SerialName("q1_income") val q1Income: Double = 0.0,
    @SerialName("q2_income") val q2Income: Double = 0.0,
    @SerialName("extras_income") val extrasIncome: Double = 0.0,
    @SerialName("extras_wave1_income") val extrasWave1Income: Double = 0.0,
    @SerialName("extras_wave2_income") val extrasWave2Income: Double = 0.0,
    @SerialName("space_id") val spaceId: String? = null,
)
