package com.mowtiie.spinebound.ui.components

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldDefaults
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.ThreePaneScaffoldDestinationItem
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.calculateThreePaneScaffoldValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// A list with a detail pane beside it. While there is no detail the list has the whole width.
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun TwoPanes(
    hasDetail: Boolean,
    // The share of the width the list takes while the detail is shown.
    listShare: Float,
    list: @Composable () -> Unit,
    detail: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val partitions = if (hasDetail) 2 else 1
    val directive = calculatePaneScaffoldDirective(currentWindowAdaptiveInfoV2())
        .copy(maxHorizontalPartitions = partitions)
    val role = if (hasDetail) ListDetailPaneScaffoldRole.Detail else ListDetailPaneScaffoldRole.List
    ListDetailPaneScaffold(
        directive = directive,
        value = calculateThreePaneScaffoldValue(
            maxHorizontalPartitions = partitions,
            adaptStrategies = ListDetailPaneScaffoldDefaults.adaptStrategies(),
            currentDestination = ThreePaneScaffoldDestinationItem<Nothing>(role)
        ),
        listPane = { AnimatedPane(Modifier.preferredWidth(listShare)) { list() } },
        detailPane = { AnimatedPane { detail() } },
        modifier = modifier
    )
}
