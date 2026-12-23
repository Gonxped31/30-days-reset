package com.thirtydayreset.app.reminders

import android.content.Context
import com.thirtydayreset.app.AppGraph
import com.thirtydayreset.app.R
import java.time.LocalTime

/** Quiet hours from docs/design/screens.md section 11: nothing from us between 22:30 and 08:00. */
object QuietHours {
    internal val START = LocalTime.of(22, 30)
    private val END = LocalTime.of(8, 0)

    fun isQuiet(time: LocalTime): Boolean = !time.isBefore(START) || time.isBefore(END)
}

/** Turns received kind words into notifications. */
object KindWordNotifier {
    private val presets =
        listOf(R.string.fr07_preset_0, R.string.fr07_preset_1, R.string.fr07_preset_2, R.string.fr07_preset_3)

    suspend fun checkAndNotify(
        context: Context,
        graph: AppGraph,
        now: LocalTime = LocalTime.now(),
    ) {
        // Words wait on the server during quiet hours and arrive at the next check.
        if (QuietHours.isQuiet(now)) return
        graph.kindWords.collect().forEachIndexed { index, word ->
            Notifications.postKindWord(context, index, word.fromName, context.getString(presets[word.presetId]))
        }
    }
}
