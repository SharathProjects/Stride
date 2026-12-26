package com.stride.steptracker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Resumes step counting after the phone restarts or Stride is updated; both stop the service. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (StepTrackingService.canReadActivity(context) && StepTrackingService.hasSensor(context)) StepTrackingService.start(context)
    }
}
