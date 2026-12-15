package com.example.timetable

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class MainActivity : Activity() {

    private var shownWeek: Int = currentWeek()

    private lateinit var titleView: TextView
    private lateinit var contentView: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }

        titleView = TextView(this).apply {
            textSize = 22f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        root.addView(titleView)

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
        }
        nav.addView(Button(this).apply {
            text = "‹ 上一周"
            setOnClickListener { if (shownWeek > 1) shownWeek--; render() }
        })
        nav.addView(Button(this).apply {
            text = "回到本周"
            setOnClickListener { shownWeek = currentWeek(); render() }
        })
        nav.addView(Button(this).apply {
            text = "下一周 ›"
            setOnClickListener { if (shownWeek < 20) shownWeek++; render() }
        })
        root.addView(nav)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        actions.addView(Button(this).apply {
            text = "＋ 添加课程"
            setOnClickListener { showAddCourseDialog() }
        })
        actions.addView(Button(this).apply {
            text = "删除我添加的"
            setOnClickListener { showDeleteDialog() }
        })
        root.addView(actions)

        contentView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(ScrollView(this).apply { addView(contentView) })

        setContentView(root)
        render()
    }

    private fun currentWeek(): Int = teachingWeek(LocalDate.now())

    private fun teachingWeek(day: LocalDate): Int {
        val days = ChronoUnit.DAYS.between(TimetableData.WEEK1_MONDAY, day)
        return (Math.floorDiv(days, 7L) + 1).toInt()
    }

    private fun sessionMatches(session: TimetableData.Session, week: Int): Boolean {
        if (week !in session.weeks) return false
        return when (session.parity) {
            TimetableData.Parity.ALL -> true
            TimetableData.Parity.ODD -> week % 2 == 1
            TimetableData.Parity.EVEN -> week % 2 == 0
        }
    }

    private data class Entry(
        val periods: String,
        val time: String,
        val name: String,
        val room: String,
        val teacher: String
    )

    private fun classesOn(week: Int, weekday: Int): List<Entry> {
        val result = mutableListOf<Entry>()
        for (course in TimetableData.COURSES + loadUserCourses()) {
            if (course.weekday != weekday) continue
            for (session in course.sessions) {
                if (sessionMatches(session, week)) {
                    val key = "${course.periods.first}-${course.periods.last}"
                    result.add(
                        Entry(
                            periods = key,
                            time = TimetableData.PERIOD_TIMES[key] ?: "",
                            name = course.name,
                            room = session.room,
                            teacher = course.teacher
                        )
                    )
                }
            }
        }
        return result.sortedBy { it.periods.substringBefore('-').toInt() }
    }

    private fun render() {
        val today = LocalDate.now()
        val todayWeekday = today.dayOfWeek.value // 1=周一 ... 7=周日
        val monday = TimetableData.WEEK1_MONDAY.plusWeeks((shownWeek - 1).toLong())
        val sunday = monday.plusDays(6)
        titleView.text = "第 $shownWeek 周课表\n${monday.monthValue}月${monday.dayOfMonth}日 - ${sunday.monthValue}月${sunday.dayOfMonth}日"
        contentView.removeAllViews()

        if (shownWeek == currentWeek()) {
            addSection("今天（${WEEKDAY_NAMES[todayWeekday - 1]}）", classesOn(shownWeek, todayWeekday), highlight = true)
        }
        for (weekday in 1..7) {
            if (shownWeek == currentWeek() && weekday == todayWeekday) continue
            addSection(WEEKDAY_NAMES[weekday - 1], classesOn(shownWeek, weekday), highlight = false)
        }
    }

    private fun addSection(title: String, entries: List<Entry>, highlight: Boolean) {
        contentView.addView(TextView(this).apply {
            text = title
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(14), 0, dp(6))
            if (highlight) setTextColor(Color.rgb(21, 101, 192))
        })
        if (entries.isEmpty()) {
            contentView.addView(TextView(this).apply {
                text = "没课"
                textSize = 15f
                setTextColor(Color.GRAY)
                setPadding(dp(8), dp(2), 0, dp(2))
            })
            return
        }
        for (e in entries) {
            contentView.addView(TextView(this).apply {
                text = "第${e.periods}节 ${e.time}\n${e.name}\n${e.room} · ${e.teacher}"
                textSize = 15f
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setBackgroundColor(if (highlight) Color.rgb(227, 242, 253) else Color.rgb(245, 245, 245))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            })
        }
    }


    private fun loadUserCourses(): List<TimetableData.Course> {
        val prefs = getSharedPreferences("user_courses", Context.MODE_PRIVATE)
        val raw = prefs.getString("courses", "") ?: ""
        if (raw.isEmpty()) return emptyList()
        return raw.split("\n").mapNotNull { line ->
            val f = line.split("|")
            if (f.size < 6) return@mapNotNull null
            val weeks = parseWeeks(f[5])
            if (weeks.isEmpty()) return@mapNotNull null
            TimetableData.Course(
                name = f[0],
                weekday = f[1].toIntOrNull() ?: return@mapNotNull null,
                periods = (f[2].toIntOrNull() ?: return@mapNotNull null)..(f[3].toIntOrNull() ?: return@mapNotNull null),
                teacher = f[4].substringAfter("@@", ""),
                sessions = listOf(TimetableData.Session(weeks = weeks, room = f[4].substringBefore("@@")))
            )
        }
    }

    private fun parseWeeks(text: String): List<Int> {
        val result = sortedSetOf<Int>()
        for (part in text.split(",", "，", " ")) {
            val t = part.trim()
            if (t.isEmpty()) continue
            if ("-" in t) {
                val a = t.substringBefore("-").toIntOrNull() ?: continue
                val b = t.substringAfter("-").toIntOrNull() ?: continue
                for (w in minOf(a, b)..maxOf(a, b)) result.add(w)
            } else {
                t.toIntOrNull()?.let { result.add(it) }
            }
        }
        return result.filter { it in 1..30 }
    }

    private fun showAddCourseDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(10))
        }
        val nameInput = EditText(this).apply { hint = "课程名（必填）" }
        val roomInput = EditText(this).apply { hint = "教室" }
        val teacherInput = EditText(this).apply { hint = "老师" }
        val weeksInput = EditText(this).apply { hint = "周次，如 1-16 或 3,5,7-10"; setText("1-16") }
        val weekdaySpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, WEEKDAY_NAMES)
        }
        val periodOptions = listOf("1-2", "3-4", "5-6", "7-8", "9-10")
        val periodSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, periodOptions)
        }
        layout.addView(nameInput)
        layout.addView(TextView(this).apply { text = "星期" })
        layout.addView(weekdaySpinner)
        layout.addView(TextView(this).apply { text = "节次" })
        layout.addView(periodSpinner)
        layout.addView(roomInput)
        layout.addView(teacherInput)
        layout.addView(weeksInput)

        AlertDialog.Builder(this)
            .setTitle("添加课程")
            .setView(layout)
            .setPositiveButton("保存") { _, _ ->
                val name = nameInput.text.toString().trim().replace("|", " ").replace("\n", " ")
                val weeks = parseWeeks(weeksInput.text.toString())
                if (name.isEmpty() || weeks.isEmpty()) {
                    Toast.makeText(this, "课程名和周次不能为空", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val period = periodOptions[periodSpinner.selectedItemPosition]
                val room = roomInput.text.toString().trim().replace("|", " ")
                val teacher = teacherInput.text.toString().trim().replace("|", " ")
                val line = listOf(
                    name,
                    (weekdaySpinner.selectedItemPosition + 1).toString(),
                    period.substringBefore("-"),
                    period.substringAfter("-"),
                    room + "@@" + teacher,
                    weeks.joinToString(",")
                ).joinToString("|")
                val prefs = getSharedPreferences("user_courses", Context.MODE_PRIVATE)
                val old = prefs.getString("courses", "") ?: ""
                prefs.edit().putString("courses", if (old.isEmpty()) line else old + "\n" + line).apply()
                Toast.makeText(this, "已添加：$name", Toast.LENGTH_SHORT).show()
                render()
            }
            .setNegativeButton("取消", null)
            .show()
    }


    private fun showDeleteDialog() {
        val prefs = getSharedPreferences("user_courses", Context.MODE_PRIVATE)
        val raw = prefs.getString("courses", "") ?: ""
        val lines = if (raw.isEmpty()) emptyList() else raw.split("\n")
        if (lines.isEmpty()) {
            Toast.makeText(this, "还没有你添加的课程", Toast.LENGTH_SHORT).show()
            return
        }
        val labels = lines.map { line ->
            val f = line.split("|")
            val wd = f.getOrNull(1)?.toIntOrNull()?.let { WEEKDAY_NAMES.getOrNull(it - 1) } ?: ""
            "${f.getOrNull(0) ?: ""}（$wd 第${f.getOrNull(2)}-${f.getOrNull(3)}节）"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("点一门课删除")
            .setItems(labels) { _, which ->
                val rest = lines.filterIndexed { i, _ -> i != which }
                prefs.edit().putString("courses", rest.joinToString("\n")).apply()
                Toast.makeText(this, "已删除", Toast.LENGTH_SHORT).show()
                render()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private val WEEKDAY_NAMES = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    }
}
