package com.example.timetable

import java.time.LocalDate

/**
 * 课表数据（虚构示例，请替换成你自己的）。
 *
 * weekday: 1=周一 ... 7=周日
 * periods: 起始节 to 结束节
 * parity: ALL=每周, ODD=单周, EVEN=双周
 */
object TimetableData {

    /** 第 1 周周一的日期，教学周换算的锚点。 */
    val WEEK1_MONDAY: LocalDate = LocalDate.of(2026, 9, 7)

    /** 节次作息时间：每节 40 分钟、中间休息 5 分钟的示例。 */
    val PERIOD_TIMES: Map<String, String> = mapOf(
        "1-2" to "08:40-10:05",
        "3-4" to "10:20-11:45",
        "5-6" to "14:40-16:05",
        "7-8" to "16:30-17:55",
        "9-10" to "19:30-20:55"
    )

    enum class Parity { ALL, ODD, EVEN }

    data class Session(
        val weeks: List<Int>,
        val parity: Parity = Parity.ALL,
        val room: String
    )

    data class Course(
        val name: String,
        val weekday: Int,
        val periods: IntRange,
        val teacher: String,
        val sessions: List<Session>
    )

    val COURSES: List<Course> = listOf(
        Course(
            name = "高等数学（示例）",
            weekday = 2,
            periods = 3..4,
            teacher = "张老师",
            sessions = listOf(
                Session(
                    weeks = listOf(3, 4, 6, 7, 8, 9, 13, 14, 15, 16, 17, 18),
                    room = "1#教学楼-101"
                )
            )
        ),
        Course(
            name = "大学英语（示例）",
            weekday = 3,
            periods = 5..6,
            teacher = "李老师",
            sessions = listOf(
                Session(
                    weeks = (3..16).toList(),
                    room = "2#教学楼-205"
                )
            )
        ),
        Course(
            name = "体育（示例）",
            weekday = 4,
            periods = 7..8,
            teacher = "王老师",
            sessions = listOf(
                Session(
                    weeks = listOf(4, 6, 8, 10, 12, 14, 16),
                    parity = Parity.EVEN,
                    room = "田径场"
                )
            )
        ),
        Course(
            name = "程序设计基础（示例）",
            weekday = 5,
            periods = 1..2,
            teacher = "赵老师",
            sessions = listOf(
                Session(
                    weeks = listOf(3, 4, 6, 7, 8, 9),
                    room = "实验楼-机房1"
                ),
                Session(
                    weeks = listOf(13, 17, 18),
                    room = "实验楼-机房2"
                )
            )
        )
    )
}
