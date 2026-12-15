package com.example.timetable

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import android.widget.CheckBox
import android.content.Intent
import android.net.Uri
import org.json.JSONObject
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

    private var shownWeek: Int = 1

    private lateinit var titleView: TextView
    private lateinit var contentView: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shownWeek = currentWeek().coerceIn(1, 20)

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
        val actions2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        actions2.addView(Button(this).apply {
            text = "自动导课"
            setOnClickListener { showImportDialog() }
        })
        actions2.addView(Button(this).apply {
            text = "设置周数/时间"
            setOnClickListener { showSettingsDialog() }
        })
        root.addView(actions2)

        contentView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(ScrollView(this).apply { addView(contentView) })

        setContentView(root)
        render()
    }

    private fun currentWeek(): Int = teachingWeek(LocalDate.now())

    private fun week1Monday(): LocalDate {
        val raw = try { getSharedPreferences("settings", Context.MODE_PRIVATE).getString("week1_monday", null) } catch (e: Exception) { null }
        return try { if (raw.isNullOrEmpty()) TimetableData.WEEK1_MONDAY else LocalDate.parse(raw) }
        catch (e: Exception) { TimetableData.WEEK1_MONDAY }
    }

    private fun periodTimes(): Map<String, String> {
        val raw = try { getSharedPreferences("settings", Context.MODE_PRIVATE).getString("period_times", null) } catch (e: Exception) { null }
        if (raw.isNullOrEmpty()) return TimetableData.PERIOD_TIMES
        val map = mutableMapOf<String, String>()
        for (line in raw.split("\n")) {
            val parts = line.split("=", limit = 2)
            if (parts.size == 2) map[parts[0].trim()] = parts[1].trim()
        }
        return if (map.isEmpty()) TimetableData.PERIOD_TIMES else map
    }

    private fun teachingWeek(day: LocalDate): Int {
        val days = ChronoUnit.DAYS.between(week1Monday(), day)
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
        val hideExamples = try { getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("hide_examples", false) } catch (e: Exception) { false }
        val allCourses = (if (hideExamples) emptyList() else TimetableData.COURSES) + loadUserCourses()
        for (course in allCourses) {
            if (course.weekday != weekday) continue
            for (session in course.sessions) {
                if (sessionMatches(session, week)) {
                    val key = "${course.periods.first}-${course.periods.last}"
                    result.add(
                        Entry(
                            periods = key,
                            time = periodTimes()[key] ?: "",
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
        try { renderInternal() } catch (e: Exception) {
            contentView.removeAllViews()
            contentView.addView(TextView(this).apply {
                text = "出错了，请截图发给 Yozi：\n" + e.stackTraceToString()
                textSize = 13f
                setTextColor(Color.RED)
            })
        }
    }

    private fun renderInternal() {
        val today = LocalDate.now()
        val todayWeekday = today.dayOfWeek.value // 1=周一 ... 7=周日
        val monday = week1Monday().plusWeeks((shownWeek - 1).toLong())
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
        val raw = try { getSharedPreferences("user_courses", Context.MODE_PRIVATE).getString("courses", "") ?: "" } catch (e: Exception) { "" }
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


    private fun showSettingsDialog() {
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(10))
        }
        val currentWeekInput = EditText(this).apply {
            hint = "本周是第几周，如 15"
            setText(currentWeek().toString())
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }
        val week1Input = EditText(this).apply {
            hint = "第1周周一日期，如 2026-09-07"
            setText(week1Monday().toString())
        }
        layout.addView(TextView(this).apply { text = "确认本周对应课表周数" })
        layout.addView(currentWeekInput)
        layout.addView(TextView(this).apply { text = "或直接修改第1周周一日期（填了本周周数会按它校准）" })
        layout.addView(week1Input)
        layout.addView(TextView(this).apply { text = "修改节次时间" })
        val timeInputs = mutableMapOf<String, EditText>()
        for ((key, value) in periodTimes().toSortedMap(compareBy { it.substringBefore("-").toIntOrNull() ?: 99 })) {
            val input = EditText(this).apply { hint = "第${key}节，如 08:40-10:05"; setText(value) }
            timeInputs[key] = input
            layout.addView(TextView(this).apply { text = "第${key}节" })
            layout.addView(input)
        }
        val hideBox = CheckBox(this).apply {
            text = "隐藏示例课程"
            isChecked = prefs.getBoolean("hide_examples", false)
        }
        layout.addView(hideBox)
        val scroll = ScrollView(this).apply { addView(layout) }
        AlertDialog.Builder(this)
            .setTitle("设置周数和时间")
            .setView(scroll)
            .setPositiveButton("保存") { _, _ ->
                val editor = prefs.edit()
                val cw = currentWeekInput.text.toString().toIntOrNull()
                if (cw != null && cw in 1..30) {
                    val today = LocalDate.now()
                    val mondayThisWeek = today.minusDays((today.dayOfWeek.value - 1).toLong())
                    val calibrated = mondayThisWeek.minusWeeks((cw - 1).toLong())
                    editor.putString("week1_monday", calibrated.toString())
                } else {
                    try { editor.putString("week1_monday", LocalDate.parse(week1Input.text.toString().trim()).toString()) }
                    catch (e: Exception) { Toast.makeText(this, "日期格式不对，如 2026-09-07", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                }
                editor.putString("period_times", timeInputs.entries.joinToString("\n") { "${it.key}=${it.value.text.toString().trim()}" })
                editor.putBoolean("hide_examples", hideBox.isChecked)
                editor.apply()
                shownWeek = currentWeek().coerceIn(1, 20)
                Toast.makeText(this, "已保存，本周是第${currentWeek()}周", Toast.LENGTH_SHORT).show()
                render()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showImportDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(10))
        }
        layout.addView(TextView(this).apply {
            text = "把课表 JSON 粘贴进来，或选择课表文件，App 会自动导入全部课程，并同步第1周日期和节次时间。导入后会隐藏示例课程。格式同仓库 examples/timetable.example.json。"
        })
        val input = EditText(this).apply {
            hint = "粘贴课表 JSON"
            minLines = 6
        }
        layout.addView(input)
        layout.addView(Button(this).apply {
            text = "选择课表文件导入"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                startActivityForResult(intent, 1001)
            }
        })
        AlertDialog.Builder(this)
            .setTitle("自动导课")
            .setView(ScrollView(this).apply { addView(layout) })
            .setPositiveButton("导入粘贴内容") { _, _ -> importTimetableJson(input.text.toString()) }
            .setNegativeButton("取消", null)
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1001 && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return
            try {
                val text = contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
                importTimetableJson(text)
            } catch (e: Exception) {
                Toast.makeText(this, "读取文件失败：${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun importTimetableJson(text: String) {
        try {
            val root = JSONObject(text.trim())
            val courses = root.getJSONArray("courses")
            val lines = mutableListOf<String>()
            for (i in 0 until courses.length()) {
                val c = courses.getJSONObject(i)
                val periods = c.getJSONArray("periods")
                val sessions = c.getJSONArray("sessions")
                for (j in 0 until sessions.length()) {
                    val sess = sessions.getJSONObject(j)
                    val weeksArr = sess.getJSONArray("weeks")
                    var weeks = (0 until weeksArr.length()).map { weeksArr.getInt(it) }
                    when (sess.optString("parity", "all")) {
                        "odd" -> weeks = weeks.filter { it % 2 == 1 }
                        "even" -> weeks = weeks.filter { it % 2 == 0 }
                    }
                    if (weeks.isEmpty()) continue
                    lines.add(listOf(
                        c.getString("name").replace("|", " "),
                        c.getInt("weekday").toString(),
                        periods.getInt(0).toString(),
                        periods.getInt(1).toString(),
                        sess.optString("room", "").replace("|", " ") + "@@" + c.optString("teacher", "").replace("|", " "),
                        weeks.joinToString(",")
                    ).joinToString("|"))
                }
            }
            if (lines.isEmpty()) throw IllegalArgumentException("没有解析到课程")
            getSharedPreferences("user_courses", Context.MODE_PRIVATE).edit()
                .putString("courses", lines.joinToString("\n")).apply()
            val editor = getSharedPreferences("settings", Context.MODE_PRIVATE).edit()
            val w1 = root.optString("week1_monday", "")
            if (w1.isNotEmpty()) editor.putString("week1_monday", LocalDate.parse(w1).toString())
            val times = root.optJSONObject("period_times")
            if (times != null) {
                val entries = mutableListOf<String>()
                val keys = times.keys()
                while (keys.hasNext()) { val k = keys.next(); entries.add("$k=${times.getString(k)}") }
                if (entries.isNotEmpty()) editor.putString("period_times", entries.joinToString("\n"))
            }
            editor.putBoolean("hide_examples", true).apply()
            shownWeek = currentWeek().coerceIn(1, 20)
            Toast.makeText(this, "自动导课成功：${lines.size} 条课程安排", Toast.LENGTH_LONG).show()
            render()
        } catch (e: Exception) {
            Toast.makeText(this, "导入失败，请检查 JSON 格式：${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private val WEEKDAY_NAMES = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    }
}
