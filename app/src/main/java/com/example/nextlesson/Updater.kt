package com.example.nextlesson

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.util.Calendar

object Updater {
    const val ACTION_TICK = "com.example.nextlesson.TICK"
    const val ACTION_REMIND = "com.example.nextlesson.REMIND"
    private const val CHANNEL = "lessons"
    private const val MIN = 60_000L
    private const val DAY = 24 * 60 * MIN

    private val DAY_SHORT = mapOf(
        Calendar.MONDAY to "ПН", Calendar.TUESDAY to "ВТ", Calendar.WEDNESDAY to "СР",
        Calendar.THURSDAY to "ЧТ", Calendar.FRIDAY to "ПТ", Calendar.SATURDAY to "СБ",
        Calendar.SUNDAY to "ВС"
    )

    fun update(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, LessonWidget::class.java))
        if (ids.isNotEmpty()) mgr.updateAppWidget(ids, build(ctx))
        schedule(ctx)
    }

    private fun hm(minutes: Int) = "%02d:%02d".format(minutes / 60, minutes % 60)

    /** День недели (Calendar.DAY_OF_WEEK) через [offset] дней от сегодня. */
    private fun dowAfter(offset: Int): Int {
        val today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        return (today - 1 + offset) % 7 + 1
    }

    private fun roomText(l: Lesson) = if (l.room.isNotBlank()) "Кабинет ${l.room}" else ""

    private fun build(ctx: Context): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget)
        val cal = Calendar.getInstance()
        val now = cal.get(Calendar.HOUR_OF_DAY) * 60 +
            cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f

        val week = Store.week(ctx)
        val today = week[dowAfter(0)] ?: emptyList()
        val current = today.firstOrNull { now >= it.startMin && now < it.endMin }
        val upcoming = today.filter { it.startMin > now }

        var title = ""
        var name = ""
        var room = ""
        var endText = ""
        var progress = 0
        var rest: List<Lesson> = emptyList()

        if (current != null) {
            title = "СЕЙЧАС ИДЁТ УРОК"
            name = current.name
            room = roomText(current)
            endText = "До конца ${hm(current.endMin)}"
            progress = (((now - current.startMin) / (current.endMin - current.startMin)) * 100).toInt()
            rest = upcoming.take(2)
        } else if (upcoming.isNotEmpty()) {
            val n = upcoming[0]
            title = "СЛЕДУЮЩИЙ УРОК"
            name = n.name
            room = roomText(n)
            endText = "Начало ${hm(n.startMin)}"
            rest = upcoming.drop(1).take(2)
        } else {
            // На сегодня всё — ищем ближайший день с уроками
            var off = 1
            var nextDay: List<Lesson> = emptyList()
            while (off <= 7) {
                val l = week[dowAfter(off)]
                if (!l.isNullOrEmpty()) {
                    nextDay = l
                    break
                }
                off++
            }
            if (nextDay.isNotEmpty()) {
                val n = nextDay[0]
                val label = if (off == 1) "ЗАВТРА" else DAY_SHORT[dowAfter(off)] ?: ""
                title = "СЛЕДУЮЩИЙ УРОК · $label"
                name = n.name
                room = roomText(n)
                endText = "Начало ${hm(n.startMin)}"
                rest = nextDay.drop(1).take(2)
            } else {
                title = "УРОКОВ НЕТ"
                name = "Отдыхай"
            }
        }

        val color = Store.textColor(ctx)
        v.setTextViewText(R.id.title, title)
        v.setTextViewText(R.id.endtime, endText)
        v.setTextViewText(R.id.name, name)
        v.setTextViewText(R.id.room, room)
        v.setTextViewText(
            R.id.next,
            rest.joinToString("\n") {
                val r = if (it.room.isNotBlank()) " · каб. ${it.room}" else ""
                "${hm(it.startMin)}–${hm(it.endMin)}$r · ${it.name}"
            }
        )
        v.setProgressBar(R.id.progress, 100, progress.coerceIn(0, 100), false)

        for (id in intArrayOf(R.id.title, R.id.endtime, R.id.name, R.id.room, R.id.next)) {
            v.setTextColor(id, color)
        }
        v.setInt(R.id.bg, "setImageAlpha", Store.opacity(ctx) * 255 / 100)

        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, SettingsActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        v.setOnClickPendingIntent(R.id.root, open)
        return v
    }

    private fun pi(ctx: Context, code: Int, action: String, l: Lesson?): PendingIntent {
        val i = Intent(ctx, LessonWidget::class.java).setAction(action)
        if (l != null) {
            i.putExtra("name", l.name)
            i.putExtra("room", l.room)
        }
        return PendingIntent.getBroadcast(
            ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Ставит будильник на следующее обновление виджета и на ближайшее напоминание. */
    private fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val day0 = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val now = System.currentTimeMillis()
        val week = Store.week(ctx)

        var next = day0 + DAY // в полночь меняется день
        var active = false
        var remindAt = Long.MAX_VALUE
        var remindLesson: Lesson? = null

        for (off in 0..7) {
            val lessons = week[dowAfter(off)] ?: continue
            val dayStart = day0 + off * DAY
            for (l in lessons) {
                val s = dayStart + l.startMin * MIN
                val e = dayStart + l.endMin * MIN
                if (off == 0) {
                    if (s > now) next = minOf(next, s)
                    if (e > now) next = minOf(next, e)
                    if (now in s until e) active = true
                }
                val r = s - 2 * MIN
                if (r > now && r < remindAt) {
                    remindAt = r
                    remindLesson = l
                }
            }
        }
        if (active) next = minOf(next, now + 5 * MIN) // двигаем полоску прогресса

        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi(ctx, 1, ACTION_TICK, null))
        if (remindLesson != null) {
            am.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, remindAt, pi(ctx, 2, ACTION_REMIND, remindLesson)
            )
        } else {
            am.cancel(pi(ctx, 2, ACTION_REMIND, null))
        }
    }

    fun notifyLesson(ctx: Context, name: String, room: String) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Напоминания об уроках", NotificationManager.IMPORTANCE_HIGH)
        )
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, SettingsActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val text = if (room.isNotBlank()) "Кабинет $room · осталось 2 минуты" else "Осталось 2 минуты"
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_agenda)
            .setContentTitle("Скоро урок: $name")
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(1001, n)
    }
}
