package com.mowtiie.spinebound.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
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

// Which of the two keeps its width while the other takes what is left.
enum class FixedPane { LIST, DETAIL }

// A list with a detail pane beside it. While there is no detail the list has the whole width.
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun TwoPanes(
    hasDetail: Boolean,
    fixed: FixedPane,
    list: @Composable () -> Unit,
    detail: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val partitions = if (hasDetail) 2 else 1
    val directive = calculatePaneScaffoldDirective(currentWindowAdaptiveInfoV2())
        .copy(maxHorizontalPartitions = partitions)
    val role = if (hasDetail) ListDetailPaneScaffoldRole.Detail else ListDetailPaneScaffoldRole.List
    val fixedWidth = paneWidth(windowSize().width)
    BoxWithConstraints(modifier) {
        // The scaffold gives spare room to the detail, so a fixed detail is had by sizing the list.
        val listWidth = when (fixed) {
            FixedPane.LIST -> fixedWidth
            FixedPane.DETAIL -> maxWidth - fixedWidth - directive.horizontalPartitionSpacerSize
        }
        ListDetailPaneScaffold(
            directive = directive,
            value = calculateThreePaneScaffoldValue(
                maxHorizontalPartitions = partitions,
                adaptStrategies = ListDetailPaneScaffoldDefaults.adaptStrategies(),
                currentDestination = ThreePaneScaffoldDestinationItem<Nothing>(role)
            ),
            // Alone, the list is given no width: on a narrow window the sum above leaves none, which is not allowed.
            listPane = { AnimatedPane(if (hasDetail) Modifier.preferredWidth(listWidth) else Modifier) { list() } },
            detailPane = { AnimatedPane { detail() } }
        )
    }
}
