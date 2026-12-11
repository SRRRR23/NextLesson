package com.example.nextlesson

import android.content.Context
import android.graphics.Color
import java.util.Calendar

data class Lesson(val startMin: Int, val endMin: Int, val name: String, val room: String)

object Store {
    /** Расписание 7г. Заголовок дня, ниже уроки: время; предмет; кабинет */
    val DEFAULT_SCHEDULE = """
Понедельник
14:05-14:45; Разговоры о важном; 1096
15:05-15:45; Музыка; Ураьа 1
16:05-16:45; Математика; 2038
16:50-17:30; Физика; 2064
17:35-18:15; География; 3024
18:20-19:00; Физическая культура; С/зал (м)

Вторник
13:20-14:00; Труд (технология); 2039/2058
14:05-14:45; Труд (технология); 2039/2058
15:05-15:45; Физика; 2064
16:05-16:45; Физика; 2064
16:50-17:30; Математика; 3037
17:35-18:15; Информатика; 3025/3011

Среда
14:05-14:45; Биология; 3047
15:05-15:45; ИЗО; 2038
16:05-16:45; Английский язык; 3040/3042
16:50-17:30; Математика; 3037
17:35-18:15; Родной язык; 3024
18:20-19:00; История; 2058

Четверг
13:20-14:00; Литература; 1073
14:05-14:45; История; 3037
15:05-15:45; Английский язык; 3040/3013
16:05-16:45; Родная литература; 2062
16:50-17:30; Русский язык; 2039
17:35-18:15; Физическая культура; С/зал (6)

Пятница
13:20-14:00; История; 3042
14:05-14:45; Английский язык; 3040/3044
15:05-15:45; Русский язык; 2038
16:05-16:45; Математика; 3039
16:50-17:30; Математика; 3039
17:35-18:15; Русский язык; 3042

Суббота
12:20-13:00; Русский язык; 3037
13:05-13:45; Родной язык; 2062
14:00-14:40; Литература; 1073
14:55-15:35; География; 3024
15:45-16:25; Математика; 2064
16:30-17:14; Математика; 2064

Воскресенье
""".trim()

    /** Положение ползунка цвета, при котором текст белый. */
    const val COLOR_WHITE = 361

    // Приставки названий дней и соответствующие значения Calendar.DAY_OF_WEEK
    private val DAY_PREFIX = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")
    private val DAY_CAL = listOf(
        Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
        Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY
    )

    private fun prefs(c: Context) = c.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    fun scheduleText(c: Context): String =
        prefs(c).getString("schedule_week", DEFAULT_SCHEDULE) ?: DEFAULT_SCHEDULE

    fun opacity(c: Context): Int = prefs(c).getInt("opacity", 90)
    fun hue(c: Context): Int = prefs(c).getInt("hue", COLOR_WHITE)

    fun save(c: Context, schedule: String, opacity: Int, hue: Int) {
        prefs(c).edit()
            .putString("schedule_week", schedule)
            .putInt("opacity", opacity)
            .putInt("hue", hue)
            .apply()
    }

    fun textColor(c: Context): Int {
        val h = hue(c)
        return if (h >= COLOR_WHITE) Color.WHITE
        else Color.HSVToColor(floatArrayOf(h.toFloat(), 0.45f, 1f))
    }

    private val LINE = Regex(
        """^\s*(\d{1,2}):(\d{2})\s*[-–—]\s*(\d{1,2}):(\d{2})\s*;\s*([^;]+?)\s*(?:;\s*(.*?))?\s*$"""
    )

    /** Ключ — Calendar.DAY_OF_WEEK (1 = воскресенье ... 7 = суббота). */
    fun parseWeek(text: String): Map<Int, List<Lesson>> {
        val map = mutableMapOf<Int, MutableList<Lesson>>()
        var day = -1
        for (line in text.lines()) {
            val t = line.trim()
            if (t.isEmpty()) continue
            if (!t.contains(':')) {
                val i = DAY_PREFIX.indexOfFirst { t.lowercase().startsWith(it) }
                if (i >= 0) {
                    day = DAY_CAL[i]
                    continue
                }
            }
            if (day < 0) continue
            val m = LINE.find(line) ?: continue
            val g = m.groupValues
            map.getOrPut(day) { mutableListOf() }.add(
                Lesson(
                    g[1].toInt() * 60 + g[2].toInt(),
                    g[3].toInt() * 60 + g[4].toInt(),
                    g[5],
                    g[6]
                )
            )
        }
        return map.mapValues { (_, v) -> v.sortedBy { it.startMin } }
    }

    fun week(c: Context): Map<Int, List<Lesson>> = parseWeek(scheduleText(c))
}
