package com.kuota.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kuota.app.domain.Calculations
import com.kuota.app.domain.CardSummary
import com.kuota.app.domain.WorkEntryInput
import com.kuota.app.domain.WorkMonthParams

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
            MaterialTheme(colorScheme = darkColorScheme()) {
                KuotaApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KuotaApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    val cards = remember {
        Calculations.sortCardsByDueDate(
            listOf(
                CardSummary("1", "Alquiler", 1, 583600.0, 583600.0),
                CardSummary("2", "bna master", 5, 132885.26, 132885.26),
                CardSummary("3", "bna visa", 5, 131790.04, 131790.04),
                CardSummary("4", "carrefour", 5, 89384.25, 0.0),
                CardSummary("5", "mp", 17, 268822.81, 0.0),
            ),
        )
    }
    val workSummary = remember {
        Calculations.calculateWorkMonth(
            entries = listOf(WorkEntryInput(1, 89.0), WorkEntryInput(16, 101.0)),
            params = WorkMonthParams(hourlyRate = 7500.0, monotributoAmount = 75099.08),
        )
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Kuota") }) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Text("💳") },
                    label = { Text("Tarjetas") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Text("📅") },
                    label = { Text("Pagos 1/15") },
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Text("⏱️") },
                    label = { Text("Horas") },
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (selectedTab) {
                0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(cards, key = { it.id }) { card ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(card.name, style = MaterialTheme.typography.titleMedium)
                                    Text("Vence día ${card.dueDay}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    "$${"%.2f".format(card.totalAmount - card.paidAmount)}",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                    }
                }
                1 -> Text("Plan de pagos configurable (ej. día 1 y día 15)")
                else -> Text("Total mes: $${"%.2f".format(workSummary.monthTotal)}")
            }
        }
    }
}
