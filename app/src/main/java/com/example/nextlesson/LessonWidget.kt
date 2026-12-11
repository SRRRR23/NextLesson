package com.example.nextlesson

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent

class LessonWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        Updater.update(context)
    }

    override fun onEnabled(context: Context) {
        Updater.update(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Updater.ACTION_REMIND -> {
                Updater.notifyLesson(
                    context,
                    intent.getStringExtra("name") ?: "",
                    intent.getStringExtra("room") ?: ""
                )
                Updater.update(context)
            }
            Updater.ACTION_TICK,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> Updater.update(context)
            else -> super.onReceive(context, intent)
        }
    }
}
