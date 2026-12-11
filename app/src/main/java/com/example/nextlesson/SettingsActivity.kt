package com.example.nextlesson

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun label(text: String, size: Float = 14f, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text
            textSize = size
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(16), 0, dp(4))
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(24))
        }

        col.addView(label("Следующий урок", 24f, true))
        col.addView(
            label(
                "Расписание по дням недели. Сначала название дня (Понедельник, Вторник...), " +
                    "ниже уроки, по одному на строку.\n" +
                    "Формат: время начала-конца; предмет; кабинет\n" +
                    "Пример: 14:05-14:45; Физика; 2064"
            )
        )

        val schedule = EditText(this).apply {
            setText(Store.scheduleText(this@SettingsActivity))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            gravity = Gravity.TOP or Gravity.START
            minLines = 12
        }
        col.addView(schedule)

        col.addView(label("Прозрачность фона"))
        val opacity = SeekBar(this).apply {
            max = 100
            progress = Store.opacity(this@SettingsActivity)
        }
        col.addView(opacity)

        col.addView(label("Цвет текста (в самом правом положении — белый)"))
        val hue = SeekBar(this).apply {
            max = Store.COLOR_WHITE
            progress = Store.hue(this@SettingsActivity)
        }
        col.addView(hue)

        val preview = TextView(this).apply {
            text = "Алгебра"
            textSize = 22f
            setBackgroundColor(Color.parseColor("#101B3A"))
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        fun refreshPreview() {
            preview.setTextColor(
                if (hue.progress >= Store.COLOR_WHITE) Color.WHITE
                else Color.HSVToColor(floatArrayOf(hue.progress.toFloat(), 0.45f, 1f))
            )
        }
        refreshPreview()
        hue.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) = refreshPreview()
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        col.addView(preview)

        val save = Button(this).apply {
            text = "Сохранить"
            setOnClickListener {
                Store.save(this@SettingsActivity, schedule.text.toString(), opacity.progress, hue.progress)
                Updater.update(this@SettingsActivity)
                val n = Store.parseWeek(schedule.text.toString()).values.sumOf { it.size }
                Toast.makeText(this@SettingsActivity, "Сохранено, уроков: $n", Toast.LENGTH_SHORT).show()
            }
        }
        col.addView(save)

        col.addView(
            label(
                "Чтобы добавить виджет: долгое нажатие на рабочем столе → Виджеты → Следующий урок."
            )
        )

        setContentView(ScrollView(this).apply { addView(col) })

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        Updater.update(this)
    }
}
