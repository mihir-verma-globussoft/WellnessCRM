package com.crm.enhance_wellness.feature.finance.presentation.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val TAB_LABELS = listOf("Transactions", "Gift Cards")

/**
 * Tab host for the Finance section.
 *
 * Both tabs are owned by the `wallet` feature. They arrive as composable slots so this
 * feature does not import from another feature (architecture rule 2) — NavGraph supplies them.
 */
@Composable
fun FinanceTabScreen(
    giftCardsTab: @Composable () -> Unit,
    transactionsTab: @Composable () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 0.dp) {
            TAB_LABELS.forEachIndexed { index, label ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(label) },
                )
            }
        }

        when (selectedTab) {
            0 -> transactionsTab()
            1 -> giftCardsTab()
        }
    }
}
