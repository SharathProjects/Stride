package com.stride.steptracker

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import com.stride.steptracker.data.StrideDatabase
import com.stride.steptracker.data.pretty
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Home screen widget. The tracking service pushes updates; onUpdate covers placement and the periodic refresh. */
class StepWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = StrideDatabase.get(context).dao()
                val goal = dao.setting(StepTrackingService.KEY_GOAL)?.toInt() ?: StepTrackingService.DEFAULT_GOAL
                show(context, dao.dailySteps(LocalDate.now().toString()) ?: 0L, goal)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val PRINTS = 12

        fun show(context: Context, steps: Long, goal: Int) {
            val manager = AppWidgetManager.getInstance(context)
            val widget = ComponentName(context, StepWidget::class.java)
            if (manager.getAppWidgetIds(widget).isEmpty()) return
            manager.updateAppWidget(widget, RemoteViews(context.packageName, R.layout.widget_steps).apply {
                setTextViewText(R.id.widget_steps, steps.pretty())
                setTextViewText(R.id.widget_goal, if (steps < goal) "${(goal - steps).pretty()} to go" else "Goal reached")
                setImageViewBitmap(R.id.widget_prints, prints(steps.toFloat() / goal * PRINTS))
                setOnClickPendingIntent(android.R.id.background, openApp(context))
            })
        }

        fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )

        /** A straight stretch of the app's trail: one row of prints, coloured as far as you've walked. */
        private fun prints(done: Float): Bitmap {
            val step = 60f
            val length = 48f
            val bitmap = Bitmap.createBitmap((step * PRINTS).toInt(), 80, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            fun print(i: Int, color: Int) {
                paint.color = color
                val left = i % 2 == 0
                canvas.save()
                canvas.translate(step * (i + .5f), if (left) 22f else 58f)
                canvas.rotate(if (left) -8f else 8f)
                canvas.drawOval(-length * .5f, -length * .16f, -length * .14f, length * .16f, paint)
                canvas.drawOval(-length * .08f, -length * .21f, length * .5f, length * .21f, paint)
                canvas.restore()
            }
            for (i in 0 until PRINTS) {
                val t = i / (PRINTS - 1f)
                val color = if (t < .5f) ColorUtils.blendARGB(0xFFC6F432.toInt(), 0xFF2CEB5A.toInt(), t * 2)
                    else ColorUtils.blendARGB(0xFF2CEB5A.toInt(), 0xFF0CE8F0.toInt(), t * 2 - 1)
                print(i, ColorUtils.setAlphaComponent(Color.WHITE, 41))
                print(i, ColorUtils.setAlphaComponent(color, ((done - i).coerceIn(0f, 1f) * 255).toInt()))
            }
            return bitmap
        }
    }
}
