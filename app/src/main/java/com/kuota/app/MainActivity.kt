package com.kuota.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kuota.app.domain.Calculations
import com.kuota.app.ui.AnalyticsScreen
import com.kuota.app.ui.AppTab
import com.kuota.app.ui.AuthScreen
import com.kuota.app.ui.CardsScreen
import com.kuota.app.ui.DashboardScreen
import com.kuota.app.ui.KuotaColors
import com.kuota.app.ui.KuotaTheme
import com.kuota.app.ui.KuotaViewModel
import com.kuota.app.ui.PaymentsScreen
import com.kuota.app.ui.SalaryScreen
import com.kuota.app.ui.SettingsScreen
import com.kuota.app.ui.SpacesScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // ISO 27001: prevent screenshots / recents preview of financial data in release
        if (!BuildConfig.DEBUG) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE,
            )
        }

        setContent {
            val vm: KuotaViewModel = viewModel()
            val ui by vm.ui.collectAsState()

            LaunchedEffect(Unit) {
                if (ui.updateResult == null && !ui.updateChecking) {
                    vm.checkForUpdates()
                }
            }

            KuotaTheme(accentId = ui.state.profile.accentId) {
                if (!ui.isAuthenticated) {
                    AuthScreen(
                        accentId = ui.state.profile.accentId,
                        busy = ui.authBusy,
                        errorMessage = ui.authError,
                        statusMessage = ui.statusMessage,
                        onSelectAccent = vm::setAccent,
                        onSignIn = vm::signIn,
                        onSignUp = vm::signUp,
                        onDemoMode = vm::enterDemoMode,
                    )
                } else {
                    KuotaAppShell(vm = vm)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KuotaAppShell(vm: KuotaViewModel) {
    val ui by vm.ui.collectAsState()
    val context = LocalContext.current

    Scaffold(
        containerColor = KuotaColors.BgPrimary,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = KuotaColors.SurfaceCard,
                        titleContentColor = KuotaColors.TextPrimary,
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.kuota_logo),
                                contentDescription = "Kuota",
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                            Text(
                                text = if (ui.isDemo) "Kuota · Demo" else "Kuota",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    },
                    actions = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { vm.shiftMonth(-1) }) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Mes anterior", tint = KuotaColors.TextSecondary)
                            }
                            Text(
                                text = "${Calculations.getMonthName(ui.month).take(3)} ${ui.year}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = KuotaColors.TextPrimary,
                            )
                            IconButton(onClick = { vm.shiftMonth(1) }) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Mes siguiente", tint = KuotaColors.TextSecondary)
                            }
                        }
                    },
                )
                if (ui.isLoading) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(ui.state.profile.accentId.hex),
                    )
                }
                if (!ui.statusMessage.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(KuotaColors.Emerald.copy(alpha = 0.14f))
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = ui.statusMessage.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = KuotaColors.Emerald,
                        )
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = KuotaColors.SurfaceCard) {
                AppTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        AppTab.DASHBOARD -> Icons.Default.Dashboard
                        AppTab.PAYMENTS -> Icons.Default.Payments
                        AppTab.CARDS -> Icons.Default.CreditCard
                        AppTab.SALARY -> Icons.Default.Schedule
                        AppTab.ANALYTICS -> Icons.Default.BarChart
                        AppTab.SPACES -> Icons.Default.Group
                        AppTab.SETTINGS -> Icons.Default.Settings
                    }
                    NavigationBarItem(
                        selected = ui.activeTab == tab,
                        onClick = { vm.selectTab(tab) },
                        icon = { Icon(icon, contentDescription = tab.label, modifier = Modifier.size(20.dp)) },
                        label = {
                            Text(
                                tab.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (ui.activeTab) {
                AppTab.DASHBOARD -> DashboardScreen(
                    year = ui.year,
                    month = ui.month,
                    state = ui.state,
                    onSetCarryOver = vm::setCarryOverOverride,
                    isRefreshing = ui.isLoading,
                    onRefresh = vm::refreshFromSupabase,
                )
                AppTab.PAYMENTS -> PaymentsScreen(
                    year = ui.year,
                    month = ui.month,
                    state = ui.state,
                    monotributoCategories = ui.monotributoCategories,
                    onLoadMonotributo = vm::loadMonotributoCategoriesIfNeeded,
                    onSyncIndices = vm::syncIndices,
                    onToggleInstallmentPaid = vm::toggleInstallmentPaid,
                    onToggleCardPaid = vm::toggleCardPaid,
                    onCreateExpense = vm::createExpense,
                    onUpdateExpense = vm::updateExpense,
                    onDeleteExpense = vm::deleteExpense,
                    onSetPlanPaymentDate = vm::setPlanPaymentDate,
                )
                AppTab.CARDS -> CardsScreen(
                    year = ui.year,
                    month = ui.month,
                    state = ui.state,
                    currentUserId = ui.userId,
                    onSaveCard = vm::saveCard,
                    onDeleteCard = vm::deleteCard,
                )
                AppTab.SALARY -> SalaryScreen(
                    year = ui.year,
                    month = ui.month,
                    state = ui.state,
                    monotributoCategories = ui.monotributoCategories,
                    onLoadMonotributo = vm::loadMonotributoCategoriesIfNeeded,
                    onToggleSalaryEnabled = vm::setSalaryEnabled,
                    onGenerateWorkingDays = vm::generateWorkingDaysForCurrentMonth,
                    onInvoicePeriod = vm::invoicePeriod,
                    onAddIncomeItem = vm::addIncomeItem,
                    onDeleteIncomeItem = vm::deleteIncomeItem,
                    onUpsertWorkEntry = vm::upsertWorkEntry,
                    onRemoveWorkEntry = vm::removeWorkEntry,
                    onToggleHoliday = vm::toggleHoliday,
                )
                AppTab.ANALYTICS -> AnalyticsScreen(
                    year = ui.year,
                    month = ui.month,
                    state = ui.state,
                )
                AppTab.SPACES -> SpacesScreen(
                    state = ui.state,
                    currentUserEmail = ui.userEmail,
                    onCreateSpace = vm::createSpace,
                    onInviteMember = vm::inviteMember,
                    onRespondInvite = vm::respondInvite,
                )
                AppTab.SETTINGS -> SettingsScreen(
                    state = ui.state,
                    userEmail = ui.userEmail,
                    updateResult = ui.updateResult,
                    updateChecking = ui.updateChecking,
                    updateDownloading = ui.updateDownloading,
                    onSelectAccent = vm::setAccent,
                    onSetPayPeriod = vm::setPayPeriod,
                    onSetHourlyRate = vm::setHourlyRate,
                    onCheckUpdates = vm::checkForUpdates,
                    onInstallUpdate = { vm.installLatestUpdate(context) },
                    onSignOut = vm::signOut,
                )
            }
        }
    }
}
