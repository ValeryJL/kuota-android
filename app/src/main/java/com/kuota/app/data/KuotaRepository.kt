package com.kuota.app.data

import com.kuota.app.BuildConfig
import com.kuota.app.domain.AccentId
import com.kuota.app.domain.ArgentinaDatosIndexRow
import com.kuota.app.domain.Calculations
import com.kuota.app.domain.CardRecord
import com.kuota.app.domain.ClosingRuleType
import com.kuota.app.domain.ExpenseInstallmentRecord
import com.kuota.app.domain.ExpenseKind
import com.kuota.app.domain.ExpensePlanRecord
import com.kuota.app.domain.FixedExpenseCardOverrideRecord
import com.kuota.app.domain.FixedExpenseValueRecord
import com.kuota.app.domain.IncomeItemRecord
import com.kuota.app.domain.IndexRateRecord
import com.kuota.app.domain.IndexType
import com.kuota.app.domain.KuotaState
import com.kuota.app.domain.MonotributoApiResponse
import com.kuota.app.domain.MonotributoCategory
import com.kuota.app.domain.PayPeriodType
import com.kuota.app.domain.PaymentDateConfig
import com.kuota.app.domain.PaymentSpaceRecord
import com.kuota.app.domain.SalaryMonthSnapshot
import com.kuota.app.domain.SalaryPeriodSettlement
import com.kuota.app.domain.SideJobEntryRecord
import com.kuota.app.domain.SideJobPayFrequency
import com.kuota.app.domain.SideJobRecord
import com.kuota.app.domain.SpaceInviteMemberRecord
import com.kuota.app.domain.UserProfileSettings
import com.kuota.app.domain.WorkEntryRecord
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant
import java.util.UUID

object KuotaRepository {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val httpClient = OkHttpClient()

    private val db get() = SupabaseClientProvider.client.postgrest
    private val auth get() = SupabaseClientProvider.client.auth

    suspend fun loadState(userId: String, year: Int, month: Int): LoadedKuotaData = coroutineScope {
        val profileDef = async {
            runCatching {
                db.from("profiles").select { filter { eq("id", userId) } }.decodeSingleOrNull<ProfileDto>()
            }.getOrNull()
        }
        val spacesDef = async {
            runCatching { db.from("payment_spaces").select().decodeList<PaymentSpaceDto>() }.getOrDefault(emptyList())
        }
        val cardsDef = async {
            runCatching {
                db.from("payment_methods").select { filter { eq("is_active", true) } }.decodeList<PaymentMethodDto>()
            }.getOrDefault(emptyList())
        }
        val payDatesDef = async {
            runCatching {
                db.from("payment_dates").select { order("day_of_month", Order.ASCENDING) }.decodeList<PaymentDateDto>()
            }.getOrDefault(emptyList())
        }
        val payDateCardsDef = async {
            runCatching { db.from("payment_date_cards").select().decodeList<PaymentDateCardDto>() }.getOrDefault(emptyList())
        }
        val plansDef = async {
            runCatching { db.from("expense_plans").select().decodeList<ExpensePlanDto>() }.getOrDefault(emptyList())
        }
        val instDef = async {
            runCatching {
                db.from("expense_installments").select {
                    filter {
                        eq("year", year)
                        eq("month", month)
                    }
                }.decodeList<ExpenseInstallmentDto>()
            }.getOrDefault(emptyList())
        }
        val fixedValDef = async {
            runCatching { db.from("fixed_expense_values").select().decodeList<FixedExpenseValueDto>() }.getOrDefault(emptyList())
        }
        val fixedCardDef = async {
            runCatching {
                db.from("fixed_expense_card_overrides").select {
                    filter {
                        eq("year", year)
                        eq("month", month)
                    }
                }.decodeList<FixedExpenseCardOverrideDto>()
            }.getOrDefault(emptyList())
        }
        val incomeDef = async {
            runCatching { db.from("income_items").select().decodeList<IncomeItemDto>() }.getOrDefault(emptyList())
        }
        val salaryStatesDef = async {
            runCatching {
                db.from("salary_month_states").select { filter { eq("user_id", userId) } }.decodeList<SalaryMonthStateDto>()
            }.getOrDefault(emptyList())
        }
        val sideJobsDef = async {
            runCatching { db.from("side_jobs").select().decodeList<SideJobDto>() }.getOrDefault(emptyList())
        }
        val sideJobEntriesDef = async {
            runCatching { db.from("side_job_entries").select().decodeList<SideJobEntryDto>() }.getOrDefault(emptyList())
        }
        val invitesDef = async {
            runCatching { db.from("space_invites").select().decodeList<SpaceInviteDto>() }.getOrDefault(emptyList())
        }
        val sharedBalDef = async {
            runCatching {
                db.from("monthly_balances").select {
                    filter {
                        neq("user_id", userId)
                    }
                }.decodeList<MonthlyBalanceDto>()
            }.getOrDefault(emptyList())
        }

        val prof = profileDef.await()
        val profile = UserProfileSettings(
            fullName = prof?.fullName.orEmpty(),
            currency = prof?.currency ?: "ARS",
            currencyFormat = prof?.currencyFormat ?: "es-AR",
            defaultHourlyRate = prof?.defaultHourlyRate ?: 7500.0,
            defaultStartTime = prof?.defaultStartTime ?: "07:00",
            defaultEndTime = prof?.defaultEndTime ?: "17:00",
            includeHolidaysInAuto = prof?.includeHolidaysInAuto ?: false,
            payPeriod = PayPeriodType.fromValue(prof?.payPeriod),
            salaryEnabled = prof?.salaryEnabled ?: false,
            accentId = AccentId.fromId(prof?.accentId),
            carryOverByMonth = Calculations.sanitizeCarryOverByMonth(prof?.carryOverByMonth),
        )

        val spaces = spacesDef.await().map {
            PaymentSpaceRecord(
                id = it.id,
                name = it.name,
                spaceType = it.spaceType,
                ownerId = it.ownerId,
                householdId = it.householdId,
            )
        }

        val cards = cardsDef.await().map {
            CardRecord(
                id = it.id,
                userId = it.userId,
                name = it.name,
                dueDay = it.dueDay,
                closingDay = it.closingDay,
                closingRuleType = ClosingRuleType.fromValue(it.closingRuleType),
                closingOrdinal = it.closingOrdinal,
                closingWeekday = it.closingWeekday,
                dueOffsetDays = it.dueOffsetDays,
                colorHex = it.colorHex ?: "#2563EB",
                network = it.network ?: "other",
                spaceId = it.spaceId,
            )
        }

        val links = payDateCardsDef.await()
        val paymentDates = payDatesDef.await().map { pd ->
            PaymentDateConfig(
                id = pd.id,
                dayOfMonth = pd.dayOfMonth,
                label = pd.label?.takeIf { it.isNotBlank() } ?: "Cobro ${pd.dayOfMonth}",
                cardIds = links.filter { it.paymentDateId == pd.id }.map { it.paymentMethodId },
            )
        }

        val plans = plansDef.await().map { p ->
            val kind = when {
                p.kind != null -> ExpenseKind.fromValue(p.kind)
                p.isRecurringFixed == true -> ExpenseKind.FIXED
                p.totalInstallments > 1 -> ExpenseKind.INSTALLMENTS
                else -> ExpenseKind.SINGLE
            }
            ExpensePlanRecord(
                id = p.id,
                paymentMethodId = p.paymentMethodId,
                spaceId = p.spaceId,
                paymentDateId = p.paymentDateId,
                description = p.description,
                category = p.category ?: "General",
                purchaseDate = p.purchaseDate,
                kind = kind,
                installmentAmount = p.installmentAmount,
                totalInstallments = p.totalInstallments,
                startYear = p.startYear,
                startMonth = p.startMonth,
                startInstallment = p.startInstallment,
                endedAtKey = p.endedAtKey,
                indexType = IndexType.fromValue(p.indexType),
                indexPeriodMonths = p.indexPeriodMonths,
            )
        }

        val installments = instDef.await().map { i ->
            ExpenseInstallmentRecord(
                id = i.id,
                planId = i.planId,
                paymentMethodId = i.paymentMethodId,
                year = i.year,
                month = i.month,
                installmentNumber = i.installmentNumber,
                amount = i.amount,
                isPaid = i.isPaid,
            )
        }

        val fixedValues = fixedValDef.await().mapIndexed { idx, fv ->
            FixedExpenseValueRecord(
                id = fv.id ?: "fv-$idx",
                planId = fv.planId,
                effectiveYear = fv.effectiveYear,
                effectiveMonth = fv.effectiveMonth,
                amount = fv.amount,
                source = fv.source,
            )
        }

        val fixedOverrides = fixedCardDef.await().map { fc ->
            FixedExpenseCardOverrideRecord(
                id = fc.id,
                planId = fc.planId,
                year = fc.year,
                month = fc.month,
                paymentMethodId = fc.paymentMethodId,
            )
        }

        val incomeItems = incomeDef.await().map { ii ->
            IncomeItemRecord(
                id = ii.id,
                name = ii.name,
                mode = ii.mode,
                value = ii.value,
                isDefault = ii.isDefault,
                quincena = ii.quincena,
                effectiveYear = ii.effectiveYear,
                effectiveMonth = ii.effectiveMonth,
                endedAtKey = ii.endedAtKey,
            )
        }

        val workEntriesByMonth = mutableMapOf<String, List<WorkEntryRecord>>()
        val salaryPeriodsByMonth = mutableMapOf<String, List<SalaryPeriodSettlement>>()
        val holidaysByMonth = mutableMapOf<String, List<Int>>()
        val salaryHistory = mutableMapOf<String, SalaryMonthSnapshot>()

        for (row in salaryStatesDef.await()) {
            row.entries?.let { el ->
                runCatching { json.decodeFromJsonElement<List<WorkEntryRecord>>(el) }
                    .onSuccess { workEntriesByMonth[row.monthKey] = it }
            }
            row.periods?.let { el ->
                runCatching { json.decodeFromJsonElement<List<SalaryPeriodSettlement>>(el) }
                    .onSuccess { salaryPeriodsByMonth[row.monthKey] = it }
            }
            row.holidays?.let { el ->
                runCatching { json.decodeFromJsonElement<List<Int>>(el) }
                    .onSuccess { holidaysByMonth[row.monthKey] = it }
            }
            row.snapshot?.let { el ->
                runCatching { json.decodeFromJsonElement<SalaryMonthSnapshot>(el) }
                    .onSuccess { salaryHistory[row.monthKey] = it }
            }
        }

        val sideJobs = sideJobsDef.await().map(::mapSideJobDto)
        val sideJobEntries = sideJobEntriesDef.await().map(::mapSideJobEntryDto)

        val members = invitesDef.await()
            .filter { it.status != "declined" }
            .map { inv ->
                SpaceInviteMemberRecord(
                    id = inv.id,
                    spaceId = inv.spaceId,
                    email = inv.invitedEmail,
                    role = inv.role ?: "editor",
                    status = if (inv.status == "accepted") "active" else "pending",
                    inviterName = inv.inviterName.orEmpty(),
                    inviterEmail = inv.inviterEmail.orEmpty(),
                )
            }

        val sharedSummary = aggregateSharedMonthlyBalances(sharedBalDef.await(), year, month)

        LoadedKuotaData(
            profile = profile,
            sharedSpaceIncome = sharedSummary.totalSpaceIncome,
            sharedPrevMonthQ2Income = sharedSummary.prevMonthQ2,
            sharedCurrentMonthQ1Income = sharedSummary.currentMonthQ1,
            sharedCurrentMonthQ2Income = sharedSummary.currentMonthQ2,
            sharedExtrasIncome = sharedSummary.extrasTotal,
            sharedExtrasWave1Income = sharedSummary.extrasWave1,
            sharedExtrasWave2Income = sharedSummary.extrasWave2,
            spaces = spaces,
            cards = cards,
            paymentDates = paymentDates,
            plans = plans,
            installments = installments,
            fixedValues = fixedValues,
            fixedCardOverrides = fixedOverrides,
            incomeItems = incomeItems,
            workEntriesByMonth = workEntriesByMonth,
            salaryPeriodsByMonth = salaryPeriodsByMonth,
            holidaysByMonth = holidaysByMonth,
            salaryHistory = salaryHistory,
            sideJobs = sideJobs,
            sideJobEntries = sideJobEntries,
            spaceMembers = members,
        )
    }

    suspend fun updateProfile(userId: String, profile: UserProfileSettings): Result<Unit> = runCatching {
        db.from("profiles").upsert(
            buildJsonObject {
                put("id", userId)
                put("full_name", profile.fullName)
                put("currency", profile.currency)
                put("currency_format", profile.currencyFormat)
                put("default_hourly_rate", profile.defaultHourlyRate)
                put("default_start_time", profile.defaultStartTime)
                put("default_end_time", profile.defaultEndTime)
                put("include_holidays_in_auto", profile.includeHolidaysInAuto)
                put(
                    "carry_over_by_month",
                    buildJsonObject {
                        Calculations.sanitizeCarryOverByMonth(profile.carryOverByMonth).forEach { (monthKey, amount) ->
                            put(monthKey, amount)
                        }
                    },
                )
                put("pay_period", profile.payPeriod.value)
                put("salary_enabled", profile.salaryEnabled)
                put("accent_id", profile.accentId.id)
            },
        ) {
            onConflict = "id"
        }
        Unit
    }

    suspend fun updateInstallmentPaid(installmentId: String, isPaid: Boolean): Result<Unit> = runCatching {
        db.from("expense_installments").update(
            buildJsonObject {
                put("is_paid", isPaid)
                if (isPaid) {
                    put("paid_at", Instant.now().toString())
                } else {
                    put("paid_at", kotlinx.serialization.json.JsonNull)
                }
            },
        ) {
            filter { eq("id", installmentId) }
        }
        Unit
    }

    suspend fun upsertFixedInstallmentPaid(
        id: String,
        planId: String,
        userId: String,
        paymentMethodId: String?,
        year: Int,
        month: Int,
        amount: Double,
        isPaid: Boolean,
    ) {
        runCatching {
            db.from("expense_installments").upsert(
                ExpenseInstallmentDto(
                    id = id,
                    planId = planId,
                    userId = userId,
                    paymentMethodId = paymentMethodId,
                    year = year,
                    month = month,
                    installmentNumber = 1,
                    amount = amount,
                    isPaid = isPaid,
                ),
            ) {
                onConflict = "plan_id,year,month,installment_number"
            }
        }
    }

    suspend fun insertExpensePlan(userId: String, plan: ExpensePlanRecord) {
        runCatching {
            db.from("expense_plans").insert(
                ExpensePlanDto(
                    id = plan.id,
                    userId = userId,
                    paymentMethodId = plan.paymentMethodId,
                    spaceId = plan.spaceId,
                    paymentDateId = plan.paymentDateId,
                    description = plan.description,
                    category = plan.category,
                    purchaseDate = plan.purchaseDate,
                    kind = plan.kind.value,
                    installmentAmount = plan.installmentAmount,
                    totalInstallments = plan.totalInstallments,
                    startYear = plan.startYear,
                    startMonth = plan.startMonth,
                    startInstallment = plan.startInstallment,
                    isRecurringFixed = plan.kind == ExpenseKind.FIXED,
                    endedAtKey = plan.endedAtKey,
                    indexType = plan.indexType.value,
                    indexPeriodMonths = plan.indexPeriodMonths,
                ),
            )
            if (plan.kind == ExpenseKind.FIXED) {
                upsertFixedValue(userId, plan.id, plan.startYear, plan.startMonth, plan.installmentAmount)
            }
        }
    }

    suspend fun updateExpensePlan(
        planId: String,
        description: String,
        purchaseDate: String?,
        amount: Double,
        indexType: IndexType,
        indexPeriodMonths: Int?,
    ) {
        runCatching {
            db.from("expense_plans").update(
                buildJsonObject {
                    put("description", description)
                    if (purchaseDate != null) put("purchase_date", purchaseDate) else put("purchase_date", null as String?)
                    put("installment_amount", amount)
                    put("index_type", indexType.value)
                    if (indexPeriodMonths != null) put("index_period_months", indexPeriodMonths) else put("index_period_months", null as Int?)
                },
            ) {
                filter { eq("id", planId) }
            }
        }
    }

    suspend fun updateInstallmentAmount(installmentId: String, amount: Double) {
        runCatching {
            db.from("expense_installments").update(
                buildJsonObject { put("amount", amount) },
            ) {
                filter { eq("id", installmentId) }
            }
        }
    }

    suspend fun upsertFixedValue(
        userId: String,
        planId: String,
        year: Int,
        month: Int,
        amount: Double,
    ) {
        runCatching {
            db.from("fixed_expense_values").upsert(
                FixedExpenseValueDto(
                    planId = planId,
                    userId = userId,
                    effectiveYear = year,
                    effectiveMonth = month,
                    amount = amount,
                    source = "manual",
                ),
            ) {
                onConflict = "plan_id,effective_year,effective_month"
            }
        }
    }

    suspend fun endFixedPlanAtMonth(planId: String, endedAtKey: String) {
        runCatching {
            db.from("expense_plans").update(
                buildJsonObject { put("ended_at_key", endedAtKey) },
            ) {
                filter { eq("id", planId) }
            }
        }
    }

    suspend fun deleteExpensePlan(planId: String) {
        runCatching {
            db.from("expense_plans").delete { filter { eq("id", planId) } }
        }
    }

    suspend fun setPlanPaymentDate(planId: String, paymentDateId: String?) {
        runCatching {
            db.from("expense_plans").update(
                buildJsonObject {
                    if (paymentDateId != null) put("payment_date_id", paymentDateId)
                    else put("payment_date_id", null as String?)
                },
            ) {
                filter { eq("id", planId) }
            }
        }
    }

    suspend fun upsertCard(userId: String, card: CardRecord, isNew: Boolean) {
        runCatching {
            val dto = PaymentMethodDto(
                id = card.id,
                userId = userId,
                name = card.name,
                dueDay = card.dueDay,
                closingDay = card.closingDay,
                closingRuleType = card.closingRuleType.value,
                closingOrdinal = card.closingOrdinal,
                closingWeekday = card.closingWeekday,
                dueOffsetDays = card.dueOffsetDays,
                colorHex = card.colorHex,
                network = card.network,
                spaceId = card.spaceId,
                isActive = true,
            )
            if (isNew) {
                db.from("payment_methods").insert(dto)
            } else {
                db.from("payment_methods").update(dto) { filter { eq("id", card.id) } }
            }
        }
    }

    suspend fun deactivateCard(cardId: String) {
        runCatching {
            db.from("payment_methods").update(buildJsonObject { put("is_active", false) }) {
                filter { eq("id", cardId) }
            }
        }
    }

    suspend fun saveSalaryMonthState(
        userId: String,
        monthKey: String,
        entries: List<WorkEntryRecord>,
        periods: List<SalaryPeriodSettlement>,
        holidays: List<Int>?,
        snapshot: SalaryMonthSnapshot?,
    ) {
        runCatching {
            db.from("salary_month_states").upsert(
                SalaryMonthStateDto(
                    userId = userId,
                    monthKey = monthKey,
                    entries = json.encodeToJsonElement(entries),
                    periods = json.encodeToJsonElement(periods),
                    holidays = holidays?.let { json.encodeToJsonElement(it) },
                    snapshot = snapshot?.let { json.encodeToJsonElement(it) },
                    updatedAt = Instant.now().toString(),
                ),
            ) {
                onConflict = "user_id,month_key"
            }
        }
    }

    suspend fun syncMonthlyBalance(
        userId: String,
        state: KuotaState,
        year: Int,
        month: Int,
    ) {
        val sharedSpace = state.spaces.firstOrNull { it.spaceType != "personal" } ?: return
        val monthKey = Calculations.getMonthKey(year, month)
        val sideJobsSummary = Calculations.summarizeSideJobsForMonth(
            entries = state.sideJobEntries,
            targetMonthKey = monthKey,
            profileCurrency = state.profile.currency,
        )
        val extrasIncome = sideJobsSummary.profileCurrency.collected
        val extrasWave1 = sideJobsSummary.profileCurrency.collectedWave1
        val extrasWave2 = sideJobsSummary.profileCurrency.collectedWave2
        val q1 = if (state.profile.salaryEnabled && state.profile.payPeriod != PayPeriodType.MONTHLY) {
            computeMonthPeriodIncome(state, year, month, 1)
        } else {
            0.0
        }
        val q2 = if (state.profile.salaryEnabled && state.profile.payPeriod != PayPeriodType.MONTHLY) {
            computeMonthPeriodIncome(state, year, month, 2)
        } else {
            0.0
        }
        val monthlySalary = if (state.profile.salaryEnabled && state.profile.payPeriod == PayPeriodType.MONTHLY) {
            val prevYm = java.time.LocalDate.of(year, month, 1).minusMonths(1)
            computeMonthPeriodIncome(state, prevYm.year, prevYm.monthValue, 1)
        } else {
            q1 + q2
        }
        val total = monthlySalary + extrasIncome
        val shouldSync = (state.profile.salaryEnabled && total > 0.0) || extrasIncome > 0.0
        runCatching {
            if (!shouldSync) {
                db.from("monthly_balances").delete {
                    filter {
                        eq("user_id", userId)
                        eq("year", year)
                        eq("month", month)
                    }
                }
            } else {
                db.from("monthly_balances").upsert(
                    MonthlyBalanceDto(
                        userId = userId,
                        year = year,
                        month = month,
                        expectedSalary = total,
                        q1Income = q1,
                        q2Income = q2,
                        extrasIncome = extrasIncome,
                        extrasWave1Income = extrasWave1,
                        extrasWave2Income = extrasWave2,
                        spaceId = sharedSpace.id,
                    ),
                ) {
                    onConflict = "user_id,year,month"
                }
            }
        }
    }

    suspend fun addIncomeItem(userId: String, item: IncomeItemRecord, year: Int, month: Int) {
        runCatching {
            db.from("income_items").insert(
                IncomeItemDto(
                    id = item.id,
                    userId = userId,
                    name = item.name,
                    mode = item.mode,
                    value = item.value,
                    isDefault = item.isDefault,
                    quincena = item.quincena,
                    effectiveYear = item.effectiveYear ?: year,
                    effectiveMonth = item.effectiveMonth ?: month,
                    endedAtKey = item.endedAtKey,
                ),
            )
        }
    }

    suspend fun endOrDeleteIncomeItem(id: String, endedAtKey: String?) {
        runCatching {
            if (endedAtKey == null) {
                db.from("income_items").delete { filter { eq("id", id) } }
            } else {
                db.from("income_items").update(buildJsonObject { put("ended_at_key", endedAtKey) }) {
                    filter { eq("id", id) }
                }
            }
        }
    }

    suspend fun createSpace(userId: String, name: String): PaymentSpaceRecord? = runCatching {
        val id = UUID.randomUUID().toString()
        val dto = PaymentSpaceDto(
            id = id,
            name = name,
            spaceType = "family",
            ownerId = userId,
        )
        db.from("payment_spaces").insert(dto)
        PaymentSpaceRecord(id = id, name = name, spaceType = "family", ownerId = userId)
    }.getOrNull()

    suspend fun inviteSpaceMember(spaceId: String, email: String, inviterName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = auth.currentSessionOrNull()?.accessToken
                    ?: error("Sesión expirada")
                val body = buildJsonObject {
                    put("spaceId", spaceId)
                    put("email", email)
                    put("inviterName", inviterName)
                }.toString().toRequestBody("application/json".toMediaType())

                val req = Request.Builder()
                    .url("${BuildConfig.SUPABASE_URL}/functions/v1/invite-space-member")
                    .header("Authorization", "Bearer $token")
                    .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .post(body)
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("No se pudo invitar (${resp.code})")
                    }
                }
            }
        }

    suspend fun respondSpaceInvite(inviteId: String, accept: Boolean) {
        runCatching {
            db.from("space_invites").update(
                buildJsonObject { put("status", if (accept) "accepted" else "declined") },
            ) {
                filter { eq("id", inviteId) }
            }
        }
    }

    suspend fun fetchIndices(): List<IndexRateRecord> = withContext(Dispatchers.IO) {
        val results = mutableListOf<IndexRateRecord>()
        val endpoints = listOf(
            IndexType.IPC to "https://api.argentinadatos.com/v1/finanzas/indices/inflacion",
            IndexType.ICL to "https://api.argentinadatos.com/v1/finanzas/indices/icl",
        )
        for ((indexType, url) in endpoints) {
            runCatching {
                val req = Request.Builder().url(url).build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    val rows = json.decodeFromString<List<ArgentinaDatosIndexRow>>(body)
                    for (r in rows) {
                        val parts = r.fecha.split("-")
                        val y = parts.getOrNull(0)?.toIntOrNull()
                        val m = parts.getOrNull(1)?.toIntOrNull()
                        if (y != null && m != null) {
                            results.add(IndexRateRecord(indexType, y, m, r.valor))
                        }
                    }
                }
            }
        }
        results
    }

    suspend fun fetchMonotributoCategories(): List<MonotributoCategory> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://categoriasmonotributo.com.ar/datos/categorias-vigentes.json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val body = resp.body?.string().orEmpty()
                val parsed = json.decodeFromString<MonotributoApiResponse>(body)
                parsed.categorias.mapNotNull { item ->
                    val cat = item.categoria ?: return@mapNotNull null
                    val total = item.totalMensual?.servicios ?: item.totalMensual?.ventaCosasMuebles ?: 0.0
                    MonotributoCategory(categoria = cat, total = total)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun getCurrentYearMonth(): Pair<Int, Int> {
        val now = java.time.LocalDate.now()
        return now.year to now.monthValue
    }

    fun computeMonthPeriodIncome(
        state: KuotaState,
        targetYear: Int,
        targetMonth: Int,
        periodIdx: Int,
    ): Double {
        if (!state.profile.salaryEnabled) return 0.0
        val key = Calculations.getMonthKey(targetYear, targetMonth)
        val settlements = state.salaryPeriodsByMonth[key].orEmpty()
        val settlement = settlements.firstOrNull { it.periodIndex == periodIdx }
        if (settlement?.invoiced == true) {
            return (settlement.invoicedAmount ?: 0.0) +
                if (settlement.extrasCollected) settlement.extrasAmount else 0.0
        }

        val entries = state.workEntriesByMonth[key].orEmpty()

        val dailyHours = Calculations.calculateHoursFromTimes(
            state.profile.defaultStartTime,
            state.profile.defaultEndTime,
        ).takeIf { it > 0.0 } ?: 10.0

        val periodHours = if (entries.isNotEmpty()) {
            entries.filter { Calculations.getPeriodIndexForDay(it.day, state.profile.payPeriod) == periodIdx }
                .sumOf { it.hours }
        } else {
            val hols = if (state.profile.includeHolidaysInAuto) emptyList()
            else state.holidaysByMonth[key] ?: Calculations.getDefaultArgentinaHolidays(targetMonth)
            Calculations.getWorkingDaysInMonth(targetYear, targetMonth, hols)
                .count { Calculations.getPeriodIndexForDay(it, state.profile.payPeriod) == periodIdx } * dailyHours
        }

        val rate = settlement?.hourlyRate ?: state.profile.defaultHourlyRate
        val basePay = periodHours * rate
        var itemsSum = 0.0
        for (item in state.incomeItems) {
            if (!Calculations.isIncomeItemActiveInMonth(item, targetYear, targetMonth)) continue
            if (item.quincena != periodIdx) continue
            itemsSum += if (item.mode == "fixed") item.value else (basePay * item.value) / 100.0
        }
        return basePay + itemsSum + (settlement?.extrasAmount ?: 0.0)
    }

    fun createDemoState(year: Int, month: Int): KuotaState {
        val c1 = CardRecord(
            id = "demo-bna-visa",
            name = "bna visa",
            dueDay = 1,
            closingRuleType = ClosingRuleType.NTH_WEEKDAY,
            closingOrdinal = -2,
            closingWeekday = 4,
            dueOffsetDays = 13,
            colorHex = "#2563EB",
            network = "visa",
        )
        val c2 = CardRecord(
            id = "demo-mp",
            name = "mp",
            dueDay = 17,
            closingDay = 10,
            colorHex = "#0EA5E9",
            network = "mp",
        )
        val pd1 = PaymentDateConfig("pd-1", 1, "1.º del mes", listOf(c1.id))
        val pd16 = PaymentDateConfig("pd-16", 16, "16 del mes", listOf(c2.id))
        val p1 = ExpensePlanRecord(
            id = "plan-alquiler",
            paymentMethodId = null,
            paymentDateId = pd1.id,
            description = "Alquiler",
            kind = ExpenseKind.FIXED,
            installmentAmount = 433600.0,
            startYear = year,
            startMonth = month,
        )
        val p2 = ExpensePlanRecord(
            id = "plan-coppel",
            paymentMethodId = c1.id,
            description = "Compra coppel",
            kind = ExpenseKind.INSTALLMENTS,
            installmentAmount = 25210.84,
            totalInstallments = 9,
            startYear = year,
            startMonth = month,
            startInstallment = 3,
        )
        val p3 = ExpensePlanRecord(
            id = "plan-mochila",
            paymentMethodId = c2.id,
            description = "Mochila",
            kind = ExpenseKind.INSTALLMENTS,
            installmentAmount = 3790.87,
            totalInstallments = 12,
            startYear = year,
            startMonth = month,
            startInstallment = 4,
        )
        return KuotaState(
            profile = UserProfileSettings(fullName = "Demo Kuota", salaryEnabled = true),
            cards = listOf(c1, c2),
            paymentDates = listOf(pd1, pd16),
            plans = listOf(p1, p2, p3),
            installments = listOf(
                ExpenseInstallmentRecord("i-1", p1.id, null, year, month, 1, 433600.0, false),
                ExpenseInstallmentRecord("i-2", p2.id, c1.id, year, month, 3, 25210.84, true),
                ExpenseInstallmentRecord("i-3", p3.id, c2.id, year, month, 4, 3790.87, false),
            ),
            incomeItems = listOf(
                IncomeItemRecord("inc-mono", "Monotributo Cat. B", "fixed", 75099.08, true, 1, year, month),
            ),
        )
    }
}

private fun mapSideJobDto(dto: SideJobDto): SideJobRecord = SideJobRecord(
    id = dto.id,
    name = dto.name,
    client = dto.client.orEmpty(),
    rateType = dto.rateType ?: "fixed",
    defaultRate = dto.defaultRate ?: 0.0,
    payFrequency = SideJobPayFrequency.fromValue(dto.payFrequency),
    payDay1 = dto.payDay1,
    payDay2 = dto.payDay2,
    payWeekday = dto.payWeekday,
    payInArrears = dto.payInArrears ?: true,
    currency = if (dto.currency == "USD") "USD" else "ARS",
    isActive = dto.isActive ?: true,
)

private fun mapSideJobEntryDto(dto: SideJobEntryDto): SideJobEntryRecord {
    val hrs = dto.hours ?: 0.0
    val resolvedDesc = dto.description?.takeIf { it.isNotBlank() }
        ?: dto.notes?.takeIf { it.isNotBlank() }
        ?: "Trabajo aparte"
    return SideJobEntryRecord(
        id = dto.id,
        sideJobId = dto.sideJobId,
        description = resolvedDesc,
        rateType = if (hrs > 0.0) "hourly" else "fixed",
        hours = hrs,
        hourlyRate = if (hrs > 0.0) dto.amount / hrs else 0.0,
        amount = dto.amount,
        currency = if (dto.currency == "USD") "USD" else "ARS",
        collected = dto.collected ?: false,
        collectedAt = dto.collectedAt,
        entryDate = dto.entryDate,
        expectedPayDate = dto.expectedPayDate,
        notes = dto.notes.orEmpty(),
    )
}

data class SharedBalancesSummary(
    val totalSpaceIncome: Double = 0.0,
    val prevMonthQ2: Double = 0.0,
    val currentMonthQ1: Double = 0.0,
    val currentMonthQ2: Double = 0.0,
    val extrasTotal: Double = 0.0,
    val extrasWave1: Double = 0.0,
    val extrasWave2: Double = 0.0,
)

private fun aggregateSharedMonthlyBalances(
    rows: List<MonthlyBalanceDto>,
    year: Int,
    month: Int,
): SharedBalancesSummary {
    val prevYm = java.time.LocalDate.of(year, month, 1).minusMonths(1)
    var q1Sum = 0.0
    var q2Sum = 0.0
    var extrasSum = 0.0
    var extrasWave1Sum = 0.0
    var extrasWave2Sum = 0.0
    var prevQ2Sum = 0.0

    for (row in rows) {
        val q1 = row.q1Income
        val q2 = row.q2Income
        val extras = row.extrasIncome
        val w1Raw = row.extrasWave1Income
        val w2Raw = row.extrasWave2Income
        val fallback = row.actualSalaryOverride ?: row.expectedSalary ?: 0.0

        val hasWaveSplit = w1Raw > 0.0 || w2Raw > 0.0
        val totalExtrasRow = if (extras > 0.0) extras else w1Raw + w2Raw
        val rowWave1 = w1Raw
        val rowWave2 = if (hasWaveSplit) w2Raw else totalExtrasRow
        val effectiveFallback = if (q1 == 0.0 && q2 == 0.0 && totalExtrasRow == 0.0) fallback else 0.0
        val rowExtrasTotal = totalExtrasRow + effectiveFallback
        val rowWave2Total = rowWave2 + effectiveFallback

        if (row.year == year && row.month == month) {
            q1Sum += q1
            q2Sum += q2
            extrasSum += rowExtrasTotal
            extrasWave1Sum += rowWave1
            extrasWave2Sum += rowWave2Total
        } else if (row.year == prevYm.year && row.month == prevYm.monthValue) {
            prevQ2Sum += if (q2 > 0.0) q2 else effectiveFallback
        }
    }

    return SharedBalancesSummary(
        totalSpaceIncome = q1Sum + q2Sum + extrasSum,
        prevMonthQ2 = prevQ2Sum,
        currentMonthQ1 = q1Sum,
        currentMonthQ2 = q2Sum,
        extrasTotal = extrasSum,
        extrasWave1 = extrasWave1Sum,
        extrasWave2 = extrasWave2Sum,
    )
}

data class LoadedKuotaData(
    val profile: UserProfileSettings,
    val sharedSpaceIncome: Double,
    val sharedPrevMonthQ2Income: Double = 0.0,
    val sharedCurrentMonthQ1Income: Double = 0.0,
    val sharedCurrentMonthQ2Income: Double = 0.0,
    val sharedExtrasIncome: Double = 0.0,
    val sharedExtrasWave1Income: Double = 0.0,
    val sharedExtrasWave2Income: Double = 0.0,
    val spaces: List<PaymentSpaceRecord>,
    val cards: List<CardRecord>,
    val paymentDates: List<PaymentDateConfig>,
    val plans: List<ExpensePlanRecord>,
    val installments: List<ExpenseInstallmentRecord>,
    val fixedValues: List<FixedExpenseValueRecord>,
    val fixedCardOverrides: List<FixedExpenseCardOverrideRecord>,
    val incomeItems: List<IncomeItemRecord>,
    val workEntriesByMonth: Map<String, List<WorkEntryRecord>>,
    val salaryPeriodsByMonth: Map<String, List<SalaryPeriodSettlement>>,
    val holidaysByMonth: Map<String, List<Int>>,
    val salaryHistory: Map<String, SalaryMonthSnapshot>,
    val sideJobs: List<SideJobRecord>,
    val sideJobEntries: List<SideJobEntryRecord>,
    val spaceMembers: List<SpaceInviteMemberRecord>,
)
