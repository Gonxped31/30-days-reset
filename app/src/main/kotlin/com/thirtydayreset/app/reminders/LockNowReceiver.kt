package com.thirtydayreset.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.thirtydayreset.app.ResetApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The "Lock now" button on the ongoing unlock notification. It ends the open unlock window exactly
 * as the button on Today does; the blocking engine and the notifications follow from that.
 */
class LockNowReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val pending = goAsync()
        val unlocks = (context.applicationContext as ResetApp).graph.data.unlocks
        CoroutineScope(Dispatchers.IO).launch {
            try {
                unlocks.endUnlock(System.currentTimeMillis())
            } finally {
                pending.finish()
            }
        }
    }
}
