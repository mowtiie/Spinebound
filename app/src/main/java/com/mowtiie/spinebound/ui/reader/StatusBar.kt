package com.mowtiie.spinebound.ui.reader

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.domain.model.StatusItem
import java.util.Date
import kotlin.math.roundToInt

// Fixed by the text's size, not by what is in it, so the page above never moves as it changes.
@Composable
internal fun statusBarHeight(): Dp =
    with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() } + 12.dp

// What the bar reads off the book.
internal data class StatusReading(val chapterTitle: String?, val chapterPage: ChapterPage?, val progression: Float)

// The chapter at the left, the page and percent in the middle, the clock and battery at the right.
@Composable
internal fun StatusBar(
    items: Set<StatusItem>,
    chapterTitle: String?,
    chapterPage: ChapterPage?,
    progression: Float,
    color: Color,
    modifier: Modifier = Modifier,
    sidePadding: Dp = 20.dp,
    // Which third was long-pressed: 0, 1 or 2 from the left. Null takes no touches.
    onHeld: ((Int) -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    val currentOnHeld by rememberUpdatedState(onHeld)
    val page = chapterPage?.takeIf { StatusItem.PAGE in items }
        ?.let { stringResource(R.string.status_page, it.page, it.pageCount) }
    val percent = if (StatusItem.PERCENT in items) {
        stringResource(R.string.library_progress_percent, (progression * 100).roundToInt())
    } else {
        null
    }
    val time = if (StatusItem.CLOCK in items) rememberTime() else null
    val battery = if (StatusItem.BATTERY in items) rememberBattery() else null
    val batteryText = battery?.let { stringResource(R.string.status_battery, it) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(statusBarHeight())
            .then(
                if (onHeld == null) {
                    Modifier
                } else {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(
                            onLongPress = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                currentOnHeld?.invoke((it.x * 3 / size.width).toInt().coerceIn(0, 2))
                            }
                        )
                    }
                }
            )
            .padding(horizontal = sidePadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatusText(chapterTitle.takeIf { StatusItem.CHAPTER in items }.orEmpty(), color, Modifier.weight(1f))
        StatusText(listOfNotNull(page, percent).joinToString("  "), color)
        StatusText(
            text = listOfNotNull(time, batteryText).joinToString("  "),
            color = color,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun StatusText(text: String, color: Color, modifier: Modifier = Modifier, textAlign: TextAlign? = null) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign
    )
}

// In the system's 12 or 24 hour form.
@Composable
private fun rememberTime(): String {
    val context = LocalContext.current
    fun now() = DateFormat.getTimeFormat(context).format(Date())
    var time by remember { mutableStateOf(now()) }
    BroadcastEffect(context, Intent.ACTION_TIME_TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED) {
        time = now()
    }
    return time
}

// Percent charged, or null where the device does not say.
@Composable
private fun rememberBattery(): Int? {
    val context = LocalContext.current
    var level by remember { mutableStateOf<Int?>(null) }
    BroadcastEffect(context, Intent.ACTION_BATTERY_CHANGED) { intent ->
        val charge = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val full = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        level = if (charge >= 0 && full > 0) charge * 100 / full else null
    }
    return level
}

@Composable
private fun BroadcastEffect(context: Context, vararg actions: String, onReceive: (Intent) -> Unit) {
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = onReceive(intent)
        }
        val filter = IntentFilter().apply { actions.forEach(::addAction) }
        // The battery's last state is kept by the system and handed over on registering.
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            ?.let(onReceive)
        onDispose { context.unregisterReceiver(receiver) }
    }
}
