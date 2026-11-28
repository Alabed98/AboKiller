package de.abokiller.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Stellt lokale Erinnerungen nach Geräteneustart, Zeitzonen-/Zeitänderungen oder App-Updates
 * über [RescheduleAllRemindersWorker] zuverlässig wieder her.
 * Alle Intent-Extras werden ignoriert; ausschließlich die System-Action-Whitelist wird akzeptiert.
 */
class SystemRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in ALLOWED_ACTIONS) return

        RescheduleAllRemindersWorker.enqueueImmediate(context.applicationContext)
    }

    private companion object {
        val ALLOWED_ACTIONS: Set<String> = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}
