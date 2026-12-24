package com.kuota.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kuota.app.data.GitHubUpdater
import com.kuota.app.data.KuotaRepository
import com.kuota.app.data.SupabaseClientProvider
import com.kuota.app.data.UpdateCheckResult
import com.kuota.app.domain.AccentId
import com.kuota.app.domain.Calculations
import com.kuota.app.domain.CardRecord
import com.kuota.app.domain.ExpenseInstallmentRecord
import com.kuota.app.domain.ExpenseKind
import com.kuota.app.domain.ExpensePlanRecord
import com.kuota.app.domain.FixedExpenseValueRecord
import com.kuota.app.domain.IncomeItemRecord
import com.kuota.app.domain.IndexType
import com.kuota.app.domain.KuotaState
import com.kuota.app.domain.MonotributoCategory
import com.kuota.app.domain.PayPeriodType
import com.kuota.app.domain.SalaryMonthSnapshot
import com.kuota.app.domain.SalaryPeriodSettlement
import com.kuota.app.domain.UserProfileSettings
import com.kuota.app.domain.WorkEntryRecord
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

enum class AppTab(val label: String) {
    DASHBOARD("Inicio"),
    PAYMENTS("Pagos"),
    CARDS("Tarjetas"),
    SALARY("Horas"),
    ANALYTICS("Analítica"),
    SPACES("Espacios"),
    SETTINGS("Ajustes"),
}

data class KuotaUiState(
    val isAuthenticated: Boolean = false,
    val isDemo: Boolean = false,
    val isLoading: Boolean = false,
    val authBusy: Boolean = false,
    val authError: String? = null,
    val statusMessage: String? = null,
    val userId: String? = null,
    val userEmail: String? = null,
    val year: Int = LocalDate.now().year,
    val month: Int = LocalDate.now().monthValue,
    val activeTab: AppTab = AppTab.DASHBOARD,
    val state: KuotaState = KuotaState(),
    val monotributoCategories: List<MonotributoCategory> = emptyList(),
    val updateResult: UpdateCheckResult? = null,
    val updateChecking: Boolean = false,
    val updateDownloading: Boolean = false,
)

class KuotaViewModel : ViewModel() {
    private val _ui = MutableStateFlow(KuotaUiState())
    val ui: StateFlow<KuotaUiState> = _ui.asStateFlow()
    private var refreshJob: Job? = null
    private val invoicingLocks = mutableSetOf<String>()

    init {
        if (SupabaseClientProvider.isConfigured) {
            viewModelScope.launch {
                SupabaseClientProvider.client.auth.sessionStatus.collect { status ->
                    when (status) {
                        is SessionStatus.Authenticated -> {
                            val user = status.session.user
                            _ui.update {
                                it.copy(
                                    isAuthenticated = true,
                                    isDemo = false,
                                    userId = user?.id,
                                    userEmail = user?.email,
                                    authError = null,
                                )
                            }
                            refreshFromSupabase()
                        }
                        is SessionStatus.NotAuthenticated -> {
                            if (!_ui.value.isDemo) {
                                refreshJob?.cancel()
                                _ui.update {
                                    it.copy(
                                        isAuthenticated = false,
                                        userId = null,
                                        userEmail = null,
                                        state = KuotaState(),
                                    )
                                }
                            }
                        }
                        is SessionStatus.RefreshFailure -> {
                            _ui.update {
                                it.copy(statusMessage = "No se pudo renovar la sesión; revisá tu conexión.")
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _ui.update { it.copy(activeTab = tab, statusMessage = null) }
    }

    fun shiftMonth(delta: Int) {
        val current = LocalDate.of(_ui.value.year, _ui.value.month, 1).plusMonths(delta.toLong())
        _ui.update { it.copy(year = current.year, month = current.monthValue) }
        if (!_ui.value.isDemo && _ui.value.isAuthenticated) {
            refreshFromSupabase()
        }
    }

    fun enterDemoMode() {
        val (y, m) = _ui.value.year to _ui.value.month
        _ui.update {
            it.copy(
                isAuthenticated = true,
                isDemo = true,
                userId = "demo-user",
                userEmail = "demo@kuota.app",
                state = KuotaRepository.createDemoState(y, m),
                authError = null,
            )
        }
    }

    fun signIn(email: String, password: String) {
        if (!SupabaseClientProvider.isConfigured) {
            _ui.update { it.copy(authError = "Faltan SUPABASE_URL o SUPABASE_ANON_KEY en BuildConfig.") }
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(authBusy = true, authError = null) }
            runCatching {
                SupabaseClientProvider.client.auth.signInWith(Email) {
                    this.email = email.trim()
                    this.password = password
                }
            }.onFailure { err ->
                _ui.update { it.copy(authBusy = false, authError = err.message ?: "Error al iniciar sesión") }
            }.onSuccess {
                _ui.update { it.copy(authBusy = false) }
            }
        }
    }

    fun signUp(email: String, password: String) {
        if (!SupabaseClientProvider.isConfigured) {
            _ui.update { it.copy(authError = "Faltan SUPABASE_URL o SUPABASE_ANON_KEY en BuildConfig.") }
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(authBusy = true, authError = null) }
            runCatching {
                SupabaseClientProvider.client.auth.signUpWith(Email) {
                    this.email = email.trim()
                    this.password = password
                }
            }.onFailure { err ->
                _ui.update { it.copy(authBusy = false, authError = err.message ?: "Error al registrarse") }
            }.onSuccess {
                _ui.update {
                    it.copy(
                        authBusy = false,
                        statusMessage = "Cuenta creada. Si se requiere confirmación, revisá tu correo.",
                    )
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            if (!_ui.value.isDemo && SupabaseClientProvider.isConfigured) {
                runCatching { SupabaseClientProvider.client.auth.signOut() }
            }
            _ui.update {
                KuotaUiState(year = it.year, month = it.month)
            }
        }
    }

    fun refreshFromSupabase() {
        val uid = _ui.value.userId ?: return
        if (_ui.value.isDemo || !SupabaseClientProvider.isConfigured) return
        val y = _ui.value.year
        val m = _ui.value.month
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _ui.update { it.copy(isLoading = true) }
            val loaded = KuotaRepository.loadState(uid, y, m)
            _ui.update { cur ->
                cur.copy(
                    isLoading = false,
                    state = cur.state.copy(
                        profile = loaded.profile,
                        sharedSpaceIncome = loaded.sharedSpaceIncome,
                        sharedPrevMonthQ2Income = loaded.sharedPrevMonthQ2Income,
                        sharedCurrentMonthQ1Income = loaded.sharedCurrentMonthQ1Income,
                        sharedCurrentMonthQ2Income = loaded.sharedCurrentMonthQ2Income,
                        sharedExtrasIncome = loaded.sharedExtrasIncome,
                        sharedExtrasWave1Income = loaded.sharedExtrasWave1Income,
                        sharedExtrasWave2Income = loaded.sharedExtrasWave2Income,
                        spaces = loaded.spaces,
                        cards = loaded.cards,
                        paymentDates = loaded.paymentDates,
                        plans = loaded.plans,
                        installments = loaded.installments,
                        fixedValues = loaded.fixedValues,
                        fixedCardOverrides = loaded.fixedCardOverrides,
                        incomeItems = loaded.incomeItems,
                        workEntriesByMonth = cur.state.workEntriesByMonth + loaded.workEntriesByMonth,
                        salaryPeriodsByMonth = cur.state.salaryPeriodsByMonth + loaded.salaryPeriodsByMonth,
                        holidaysByMonth = cur.state.holidaysByMonth + loaded.holidaysByMonth,
                        salaryHistory = cur.state.salaryHistory + loaded.salaryHistory,
                        sideJobs = loaded.sideJobs,
                        sideJobEntries = loaded.sideJobEntries,
                        spaceMembers = loaded.spaceMembers,
                    ),
                )
            }
        }
    }

    fun updateProfile(transform: (UserProfileSettings) -> UserProfileSettings) {
        val next = transform(_ui.value.state.profile)
        _ui.update { it.copy(state = it.state.copy(profile = next)) }
        val uid = _ui.value.userId
        if (!_ui.value.isDemo && uid != null) {
            viewModelScope.launch {
                KuotaRepository.updateProfile(uid, next).onFailure { err ->
                    _ui.update { it.copy(statusMessage = "Error al guardar perfil: ${err.message}") }
                }
            }
        }
    }

    fun setAccent(accentId: AccentId) {
        updateProfile { it.copy(accentId = accentId) }
    }

    fun setCarryOverOverride(value: Double?) {
        val monthKey = Calculations.getMonthKey(_ui.value.year, _ui.value.month)
        updateProfile { profile ->
            profile.copy(
                carryOverByMonth = Calculations.setCarryOverForMonth(
                    profile.carryOverByMonth,
                    monthKey,
                    value,
                ),
            )
        }
    }

    fun toggleInstallmentPaid(installmentId: String) {
        val cur = _ui.value
        val y = cur.year
        val m = cur.month
        val uid = cur.userId

        if (installmentId.startsWith("fixed:")) {
            val planId = installmentId.split(":").getOrNull(1) ?: return
            val plan = cur.state.plans.firstOrNull { it.id == planId } ?: return
            val amt = Calculations.resolveFixedAmountForMonth(
                plan,
                cur.state.fixedValues.filter { it.planId == planId },
                cur.state.indexRates,
                y,
                m,
            )
            val override = cur.state.fixedCardOverrides.firstOrNull {
                it.planId == planId && it.year == y && it.month == m
            }
            val effectiveCardId = override?.paymentMethodId ?: plan.paymentMethodId
            val newId = UUID.randomUUID().toString()
            val newInst = ExpenseInstallmentRecord(
                id = newId,
                planId = planId,
                paymentMethodId = effectiveCardId,
                year = y,
                month = m,
                installmentNumber = 1,
                amount = amt,
                isPaid = true,
            )
            _ui.update { it.copy(state = it.state.copy(installments = it.state.installments + newInst)) }
            if (!cur.isDemo && uid != null) {
                viewModelScope.launch {
                    KuotaRepository.upsertFixedInstallmentPaid(
                        id = newId,
                        planId = planId,
                        userId = uid,
                        paymentMethodId = effectiveCardId,
                        year = y,
                        month = m,
                        amount = amt,
                        isPaid = true,
                    )
                }
            }
            return
        }

        val target = cur.state.installments.firstOrNull { it.id == installmentId } ?: return
        val nextPaid = !target.isPaid
        _ui.update { state ->
            state.copy(
                state = state.state.copy(
                    installments = state.state.installments.map {
                        if (it.id == installmentId) it.copy(isPaid = nextPaid) else it
                    },
                ),
            )
        }
        if (!cur.isDemo) {
            viewModelScope.launch { KuotaRepository.updateInstallmentPaid(installmentId, nextPaid) }
        }
    }

    fun toggleCardPaid(cardId: String?, markPaid: Boolean) {
        val cur = _ui.value
        val y = cur.year
        val m = cur.month
        val uid = cur.userId

        fun effectiveCardId(planId: String, fallback: String?): String? {
            val ov = cur.state.fixedCardOverrides.firstOrNull {
                it.planId == planId && it.year == y && it.month == m
            }
            return ov?.paymentMethodId ?: fallback
        }

        val affected = cur.state.installments.filter {
            it.year == y && it.month == m && effectiveCardId(it.planId, it.paymentMethodId) == cardId
        }
        val missingFixed = if (markPaid) {
            cur.state.plans.filter { plan ->
                Calculations.isFixedPlanActiveInMonth(plan, y, m) &&
                    effectiveCardId(plan.id, plan.paymentMethodId) == cardId &&
                    cur.state.installments.none { it.planId == plan.id && it.year == y && it.month == m }
            }.map { plan ->
                ExpenseInstallmentRecord(
                    id = UUID.randomUUID().toString(),
                    planId = plan.id,
                    paymentMethodId = cardId,
                    year = y,
                    month = m,
                    installmentNumber = 1,
                    amount = Calculations.resolveFixedAmountForMonth(
                        plan,
                        cur.state.fixedValues.filter { it.planId == plan.id },
                        cur.state.indexRates,
                        y,
                        m,
                    ),
                    isPaid = true,
                )
            }
        } else {
            emptyList()
        }

        _ui.update { state ->
            state.copy(
                state = state.state.copy(
                    installments = state.state.installments.map {
                        if (it.year == y && it.month == m && effectiveCardId(it.planId, it.paymentMethodId) == cardId) {
                            it.copy(isPaid = markPaid)
                        } else {
                            it
                        }
                    } + missingFixed,
                ),
            )
        }

        if (!cur.isDemo && uid != null) {
            viewModelScope.launch {
                affected.forEach { KuotaRepository.updateInstallmentPaid(it.id, markPaid) }
                missingFixed.forEach {
                    KuotaRepository.upsertFixedInstallmentPaid(
                        id = it.id,
                        planId = it.planId,
                        userId = uid,
                        paymentMethodId = it.paymentMethodId,
                        year = it.year,
                        month = it.month,
                        amount = it.amount,
                        isPaid = true,
                    )
                }
            }
        }
    }

    fun createExpense(
        description: String,
        kind: ExpenseKind,
        paymentMethodId: String?,
        spaceId: String?,
        paymentDateId: String?,
        purchaseDate: String?,
        amount: Double,
        totalInstallments: Int,
        startInstallment: Int,
        indexType: IndexType,
        indexPeriodMonths: Int?,
    ) {
        val cur = _ui.value
        val y = cur.year
        val m = cur.month
        val uid = cur.userId
        val planId = UUID.randomUUID().toString()
        val plan = ExpensePlanRecord(
            id = planId,
            paymentMethodId = paymentMethodId,
            spaceId = spaceId,
            paymentDateId = paymentDateId,
            description = description.trim(),
            purchaseDate = purchaseDate,
            kind = kind,
            installmentAmount = amount,
            totalInstallments = if (kind == ExpenseKind.INSTALLMENTS) totalInstallments.coerceAtLeast(2) else 1,
            startYear = y,
            startMonth = m,
            startInstallment = if (kind == ExpenseKind.INSTALLMENTS) startInstallment.coerceAtLeast(1) else 1,
            indexType = if (kind == ExpenseKind.FIXED) indexType else IndexType.NONE,
            indexPeriodMonths = if (kind == ExpenseKind.FIXED && indexType != IndexType.NONE) indexPeriodMonths else null,
        )
        val inst = ExpenseInstallmentRecord(
            id = UUID.randomUUID().toString(),
            planId = planId,
            paymentMethodId = paymentMethodId,
            year = y,
            month = m,
            installmentNumber = plan.startInstallment,
            amount = amount,
            isPaid = false,
        )
        val fv = if (kind == ExpenseKind.FIXED) {
            listOf(FixedExpenseValueRecord(UUID.randomUUID().toString(), planId, y, m, amount, "manual"))
        } else {
            emptyList()
        }

        _ui.update { state ->
            state.copy(
                state = state.state.copy(
                    plans = state.state.plans + plan,
                    installments = state.state.installments + inst,
                    fixedValues = state.state.fixedValues + fv,
                ),
            )
        }
        if (!cur.isDemo && uid != null) {
            viewModelScope.launch {
                KuotaRepository.insertExpensePlan(uid, plan)
                refreshFromSupabase()
            }
        }
    }

    fun updateExpense(
        planId: String,
        installmentId: String,
        description: String,
        purchaseDate: String?,
        amount: Double,
        indexType: IndexType,
        indexPeriodMonths: Int?,
    ) {
        val cur = _ui.value
        val y = cur.year
        val m = cur.month
        val uid = cur.userId
        val monthKey = Calculations.getMonthKey(y, m)
        val existing = cur.state.plans.firstOrNull { it.id == planId } ?: return

        val isLaterFixedMonth = existing.kind == ExpenseKind.FIXED &&
            monthKey > Calculations.getMonthKey(existing.startYear, existing.startMonth)

        if (isLaterFixedMonth) {
            val newPlanId = UUID.randomUUID().toString()
            val nextPeriod = if (indexType == IndexType.NONE) null else (indexPeriodMonths ?: 4)
            val newPlan = existing.copy(
                id = newPlanId,
                description = description.trim(),
                purchaseDate = purchaseDate,
                installmentAmount = amount,
                startYear = y,
                startMonth = m,
                endedAtKey = null,
                indexType = indexType,
                indexPeriodMonths = nextPeriod,
            )
            val newInst = ExpenseInstallmentRecord(
                id = UUID.randomUUID().toString(),
                planId = newPlanId,
                paymentMethodId = existing.paymentMethodId,
                year = y,
                month = m,
                installmentNumber = 1,
                amount = amount,
                isPaid = false,
            )
            val newFv = FixedExpenseValueRecord(UUID.randomUUID().toString(), newPlanId, y, m, amount, "manual")
            _ui.update { state ->
                state.copy(
                    state = state.state.copy(
                        plans = state.state.plans.map {
                            if (it.id == existing.id) it.copy(endedAtKey = monthKey) else it
                        } + newPlan,
                        installments = state.state.installments.filterNot {
                            it.planId == existing.id && (it.year > y || (it.year == y && it.month >= m))
                        } + newInst,
                        fixedValues = state.state.fixedValues + newFv,
                    ),
                )
            }
            if (!cur.isDemo && uid != null) {
                viewModelScope.launch {
                    KuotaRepository.endFixedPlanAtMonth(existing.id, monthKey)
                    KuotaRepository.insertExpensePlan(uid, newPlan)
                    refreshFromSupabase()
                }
            }
            return
        }

        val resolvedPeriod = if (existing.kind == ExpenseKind.FIXED && indexType != IndexType.NONE) {
            indexPeriodMonths ?: existing.indexPeriodMonths ?: 4
        } else {
            null
        }
        _ui.update { state ->
            state.copy(
                state = state.state.copy(
                    plans = state.state.plans.map {
                        if (it.id == planId) {
                            it.copy(
                                description = description.trim(),
                                purchaseDate = purchaseDate,
                                installmentAmount = amount,
                                indexType = if (it.kind == ExpenseKind.FIXED) indexType else it.indexType,
                                indexPeriodMonths = if (it.kind == ExpenseKind.FIXED) resolvedPeriod else it.indexPeriodMonths,
                            )
                        } else {
                            it
                        }
                    },
                    installments = state.state.installments.map {
                        if (it.id == installmentId) it.copy(amount = amount) else it
                    },
                ),
            )
        }
        if (!cur.isDemo && uid != null) {
            viewModelScope.launch {
                KuotaRepository.updateExpensePlan(planId, description.trim(), purchaseDate, amount, indexType, resolvedPeriod)
                if (!installmentId.startsWith("fixed:")) {
                    KuotaRepository.updateInstallmentAmount(installmentId, amount)
                }
                if (existing.kind == ExpenseKind.FIXED) {
                    KuotaRepository.upsertFixedValue(uid, planId, y, m, amount)
                }
            }
        }
    }

    fun deleteExpense(planId: String) {
        val cur = _ui.value
        val y = cur.year
        val m = cur.month
        val monthKey = Calculations.getMonthKey(y, m)
        val target = cur.state.plans.firstOrNull { it.id == planId } ?: return
        val isLaterFixed = target.kind == ExpenseKind.FIXED &&
            monthKey > Calculations.getMonthKey(target.startYear, target.startMonth)

        if (isLaterFixed) {
            _ui.update { state ->
                state.copy(
                    state = state.state.copy(
                        plans = state.state.plans.map {
                            if (it.id == planId) it.copy(endedAtKey = monthKey) else it
                        },
                        installments = state.state.installments.filterNot {
                            it.planId == planId && (it.year > y || (it.year == y && it.month >= m))
                        },
                    ),
                )
            }
            if (!cur.isDemo) {
                viewModelScope.launch { KuotaRepository.endFixedPlanAtMonth(planId, monthKey) }
            }
            return
        }

        _ui.update { state ->
            state.copy(
                state = state.state.copy(
                    plans = state.state.plans.filterNot { it.id == planId },
                    installments = state.state.installments.filterNot { it.planId == planId },
                    fixedValues = state.state.fixedValues.filterNot { it.planId == planId },
                ),
            )
        }
        if (!cur.isDemo) {
            viewModelScope.launch { KuotaRepository.deleteExpensePlan(planId) }
        }
    }

    fun setPlanPaymentDate(planId: String, paymentDateId: String?) {
        _ui.update { state ->
            state.copy(
                state = state.state.copy(
                    plans = state.state.plans.map {
                        if (it.id == planId) it.copy(paymentDateId = paymentDateId) else it
                    },
                ),
            )
        }
        if (!_ui.value.isDemo) {
            viewModelScope.launch { KuotaRepository.setPlanPaymentDate(planId, paymentDateId) }
        }
    }

    fun syncIndices() {
        viewModelScope.launch {
            val rates = KuotaRepository.fetchIndices()
            _ui.update {
                it.copy(
                    state = it.state.copy(indexRates = rates),
                    statusMessage = if (rates.isNotEmpty()) {
                        "Índices sincronizados (${rates.size} registros)"
                    } else {
                        "No se pudieron consultar los índices"
                    },
                )
            }
        }
    }

    fun loadMonotributoCategoriesIfNeeded() {
        if (_ui.value.monotributoCategories.isNotEmpty()) return
        viewModelScope.launch {
            val cats = KuotaRepository.fetchMonotributoCategories()
            _ui.update { it.copy(monotributoCategories = cats) }
        }
    }

    fun saveCard(card: CardRecord, isNew: Boolean) {
        val uid = _ui.value.userId
        val nextCard = if (isNew) card.copy(id = UUID.randomUUID().toString(), userId = uid) else card
        _ui.update { state ->
            state.copy(
                state = state.state.copy(
                    cards = if (isNew) state.state.cards + nextCard
                    else state.state.cards.map { if (it.id == nextCard.id) nextCard else it },
                ),
            )
        }
        if (!_ui.value.isDemo && uid != null) {
            viewModelScope.launch { KuotaRepository.upsertCard(uid, nextCard, isNew) }
        }
    }

    fun deleteCard(cardId: String) {
        _ui.update { state ->
            state.copy(state = state.state.copy(cards = state.state.cards.filterNot { it.id == cardId }))
        }
        if (!_ui.value.isDemo) {
            viewModelScope.launch { KuotaRepository.deactivateCard(cardId) }
        }
    }

    fun setMonthWorkEntries(entries: List<WorkEntryRecord>) {
        val cur = _ui.value
        val mk = Calculations.getMonthKey(cur.year, cur.month)
        val uid = cur.userId
        _ui.update { state ->
            state.copy(
                state = state.state.copy(
                    workEntriesByMonth = state.state.workEntriesByMonth + (mk to entries),
                ),
            )
        }
        if (!cur.isDemo && uid != null) {
            val s = _ui.value.state
            viewModelScope.launch {
                KuotaRepository.saveSalaryMonthState(
                    userId = uid,
                    monthKey = mk,
                    entries = entries,
                    periods = s.salaryPeriodsByMonth[mk].orEmpty(),
                    holidays = s.holidaysByMonth[mk],
                    snapshot = s.salaryHistory[mk],
                )
                KuotaRepository.syncMonthlyBalance(uid, s, cur.year, cur.month)
            }
        }
    }

    fun upsertWorkEntry(day: Int, inTime: String, outTime: String) {
        val cur = _ui.value
        val mk = Calculations.getMonthKey(cur.year, cur.month)
        val hours = Calculations.calculateHoursFromTimes(inTime, outTime)
        if (hours <= 0.0) return
        val existing = cur.state.workEntriesByMonth[mk].orEmpty()
        val updated = existing.filterNot { it.day == day } + WorkEntryRecord(
            id = "w-$mk-$day",
            day = day,
            inTime = inTime.trim(),
            outTime = outTime.trim(),
            hours = hours,
        )
        setMonthWorkEntries(updated.sortedBy { it.day })
    }

    fun removeWorkEntry(day: Int) {
        val cur = _ui.value
        val mk = Calculations.getMonthKey(cur.year, cur.month)
        val existing = cur.state.workEntriesByMonth[mk].orEmpty()
        setMonthWorkEntries(existing.filterNot { it.day == day })
    }

    fun toggleHoliday(day: Int) {
        val cur = _ui.value
        val mk = Calculations.getMonthKey(cur.year, cur.month)
        val currentHols = cur.state.holidaysByMonth[mk] ?: Calculations.getDefaultArgentinaHolidays(cur.month)
        val nextHols = if (currentHols.contains(day)) currentHols - day else (currentHols + day).sorted()
        val uid = cur.userId
        _ui.update { state ->
            state.copy(
                state = state.state.copy(
                    holidaysByMonth = state.state.holidaysByMonth + (mk to nextHols),
                ),
            )
        }
        if (!cur.isDemo && uid != null) {
            val s = _ui.value.state
            viewModelScope.launch {
                KuotaRepository.saveSalaryMonthState(
                    userId = uid,
                    monthKey = mk,
                    entries = s.workEntriesByMonth[mk].orEmpty(),
                    periods = s.salaryPeriodsByMonth[mk].orEmpty(),
                    holidays = nextHols,
                    snapshot = s.salaryHistory[mk],
                )
                KuotaRepository.syncMonthlyBalance(uid, s, cur.year, cur.month)
            }
        }
    }

    fun generateWorkingDaysForCurrentMonth() {
        val cur = _ui.value
        val mk = Calculations.getMonthKey(cur.year, cur.month)
        val hols = if (cur.state.profile.includeHolidaysInAuto) emptyList()
        else cur.state.holidaysByMonth[mk] ?: Calculations.getDefaultArgentinaHolidays(cur.month)
        val hrs = Calculations.calculateHoursFromTimes(
            cur.state.profile.defaultStartTime,
            cur.state.profile.defaultEndTime,
        ).takeIf { it > 0.0 } ?: 10.0

        val entries = Calculations.getWorkingDaysInMonth(cur.year, cur.month, hols).map { d ->
            WorkEntryRecord(
                id = "w-$mk-$d",
                day = d,
                inTime = cur.state.profile.defaultStartTime,
                outTime = cur.state.profile.defaultEndTime,
                hours = hrs,
            )
        }
        setMonthWorkEntries(entries)
    }

    fun invoicePeriod(periodIndex: Int, finalAmount: Double) {
        val cur = _ui.value
        val mk = Calculations.getMonthKey(cur.year, cur.month)
        val lockKey = "$mk:$periodIndex"
        if (!invoicingLocks.add(lockKey)) return
        val uid = cur.userId
        val nowIso = Instant.now().toString()
        val basePeriods = cur.state.salaryPeriodsByMonth[mk] ?: listOf(
            SalaryPeriodSettlement(1, cur.state.profile.defaultHourlyRate),
            SalaryPeriodSettlement(2, cur.state.profile.defaultHourlyRate),
        )
        val nextPeriods = basePeriods.map { s ->
            if (s.periodIndex == periodIndex) {
                s.copy(invoiced = !s.invoiced, invoicedAmount = finalAmount, invoicedAt = nowIso)
            } else {
                s
            }
        }
        val entries = cur.state.workEntriesByMonth[mk].orEmpty()
        val snap = SalaryMonthSnapshot(
            monthKey = mk,
            payPeriod = cur.state.profile.payPeriod.value,
            periods = nextPeriods,
            totalHours = entries.sumOf { it.hours },
            totalInvoiced = nextPeriods.filter { it.invoiced }.sumOf { it.invoicedAmount ?: 0.0 },
            totalExtrasCollected = nextPeriods.filter { it.extrasCollected }.sumOf { it.extrasAmount },
            closedAt = nowIso,
        )
        _ui.update { state ->
            state.copy(
                state = state.state.copy(
                    salaryPeriodsByMonth = state.state.salaryPeriodsByMonth + (mk to nextPeriods),
                    salaryHistory = state.state.salaryHistory + (mk to snap),
                ),
            )
        }
        if (!cur.isDemo && uid != null) {
            viewModelScope.launch {
                try {
                    KuotaRepository.saveSalaryMonthState(
                        userId = uid,
                        monthKey = mk,
                        entries = entries,
                        periods = nextPeriods,
                        holidays = cur.state.holidaysByMonth[mk],
                        snapshot = snap,
                    )
                    KuotaRepository.syncMonthlyBalance(uid, _ui.value.state, cur.year, cur.month)
                } finally {
                    invoicingLocks.remove(lockKey)
                }
            }
        } else {
            invoicingLocks.remove(lockKey)
        }
    }

    fun addIncomeItem(name: String, mode: String, value: Double, quincena: Int) {
        val cur = _ui.value
        val uid = cur.userId
        val item = IncomeItemRecord(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            mode = mode,
            value = value,
            quincena = quincena,
            effectiveYear = cur.year,
            effectiveMonth = cur.month,
        )
        _ui.update { state ->
            state.copy(state = state.state.copy(incomeItems = state.state.incomeItems + item))
        }
        if (!cur.isDemo && uid != null) {
            val s = _ui.value.state
            viewModelScope.launch {
                KuotaRepository.addIncomeItem(uid, item, cur.year, cur.month)
                KuotaRepository.syncMonthlyBalance(uid, s, cur.year, cur.month)
            }
        }
    }

    fun deleteIncomeItem(id: String) {
        val cur = _ui.value
        val uid = cur.userId
        val mk = Calculations.getMonthKey(cur.year, cur.month)
        val target = cur.state.incomeItems.firstOrNull { it.id == id } ?: return
        val startedThisMonth = target.effectiveYear == cur.year && target.effectiveMonth == cur.month
        val isClosed = cur.state.salaryHistory.containsKey(mk)
        if (startedThisMonth && !isClosed) {
            _ui.update { state ->
                state.copy(state = state.state.copy(incomeItems = state.state.incomeItems.filterNot { it.id == id }))
            }
            if (!cur.isDemo) {
                val s = _ui.value.state
                viewModelScope.launch {
                    KuotaRepository.endOrDeleteIncomeItem(id, null)
                    uid?.let { KuotaRepository.syncMonthlyBalance(it, s, cur.year, cur.month) }
                }
            }
        } else {
            _ui.update { state ->
                state.copy(
                    state = state.state.copy(
                        incomeItems = state.state.incomeItems.map {
                            if (it.id == id) it.copy(endedAtKey = mk) else it
                        },
                    ),
                )
            }
            if (!cur.isDemo) {
                val s = _ui.value.state
                viewModelScope.launch {
                    KuotaRepository.endOrDeleteIncomeItem(id, mk)
                    uid?.let { KuotaRepository.syncMonthlyBalance(it, s, cur.year, cur.month) }
                }
            }
        }
    }

    fun createSpace(name: String) {
        val cur = _ui.value
        if (cur.isDemo) return
        val uid = cur.userId ?: return
        viewModelScope.launch {
            val created = KuotaRepository.createSpace(uid, name.trim())
            if (created != null) {
                _ui.update { state ->
                    state.copy(state = state.state.copy(spaces = state.state.spaces + created))
                }
            }
        }
    }

    fun inviteMember(spaceId: String, email: String) {
        val cur = _ui.value
        if (cur.isDemo) return
        viewModelScope.launch {
            KuotaRepository.inviteSpaceMember(
                spaceId = spaceId,
                email = email.trim(),
                inviterName = cur.state.profile.fullName.ifBlank { cur.userEmail.orEmpty() },
            ).onSuccess {
                _ui.update { it.copy(statusMessage = "Invitación enviada a $email") }
                refreshFromSupabase()
            }.onFailure { err ->
                _ui.update { it.copy(statusMessage = err.message) }
            }
        }
    }

    fun respondInvite(inviteId: String, accept: Boolean) {
        if (_ui.value.isDemo) return
        viewModelScope.launch {
            KuotaRepository.respondSpaceInvite(inviteId, accept)
            refreshFromSupabase()
        }
    }

    fun checkForUpdates() {
        viewModelScope.launch {
            _ui.update { it.copy(updateChecking = true) }
            val res = GitHubUpdater.checkForUpdates()
            _ui.update { it.copy(updateChecking = false, updateResult = res) }
        }
    }

    fun installLatestUpdate(context: Context) {
        val url = _ui.value.updateResult?.downloadUrl ?: return
        viewModelScope.launch {
            _ui.update { it.copy(updateDownloading = true) }
            GitHubUpdater.downloadAndInstallApk(context, url)
                .onFailure { err ->
                    _ui.update { it.copy(statusMessage = err.message ?: "Error al instalar actualización") }
                }
            _ui.update { it.copy(updateDownloading = false) }
        }
    }

    fun setSalaryEnabled(enabled: Boolean) {
        updateProfile { it.copy(salaryEnabled = enabled) }
        val updated = _ui.value
        val uid = updated.userId
        if (!updated.isDemo && uid != null) {
            viewModelScope.launch {
                KuotaRepository.syncMonthlyBalance(uid, updated.state, updated.year, updated.month)
            }
        }
    }

    fun setPayPeriod(period: PayPeriodType) {
        updateProfile { it.copy(payPeriod = period) }
    }

    fun setHourlyRate(rate: Double) {
        updateProfile { it.copy(defaultHourlyRate = rate) }
    }
}
