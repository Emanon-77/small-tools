package com.example.timetable

import android.app.Activity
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
        for (course in TimetableData.COURSES) {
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

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private val WEEKDAY_NAMES = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    }
}
