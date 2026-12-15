#!/usr/bin/env python3
"""教学周换算 + 今日课程生成。

用法:
    python3 src/today.py examples/timetable.example.json [YYYY-MM-DD]

不给日期则用今天。输出一段可直接推送的中文提醒文本。
"""

import json
import sys
from datetime import date, timedelta

WEEKDAY_NAMES = ["周一", "周二", "周三", "周四", "周五", "周六", "周日"]


def teaching_week(week1_monday: date, day: date) -> int:
    """第 1 周周一为锚点，返回 day 所在的教学周（可为 <=0 或 >20）。"""
    return (day - week1_monday).days // 7 + 1


def session_matches(session: dict, week: int) -> bool:
    if week not in session.get("weeks", []):
        return False
    parity = session.get("parity", "all")
    if parity == "odd" and week % 2 == 0:
        return False
    if parity == "even" and week % 2 == 1:
        return False
    return True


def classes_on(timetable: dict, day: date) -> list[dict]:
    week1 = date.fromisoformat(timetable["week1_monday"])
    week = teaching_week(week1, day)
    weekday = day.isoweekday()  # 1=周一 ... 7=周日
    result = []
    for course in timetable.get("courses", []):
        if course["weekday"] != weekday:
            continue
        for session in course.get("sessions", []):
            if session_matches(session, week):
                start, end = course["periods"]
                result.append(
                    {
                        "periods": f"{start}-{end}",
                        "time": timetable.get("period_times", {}).get(f"{start}-{end}", ""),
                        "name": course["name"],
                        "room": session.get("room", ""),
                        "teacher": course.get("teacher", ""),
                    }
                )
    result.sort(key=lambda c: int(c["periods"].split("-")[0]))
    return result


def format_reminder(timetable: dict, day: date) -> str:
    week1 = date.fromisoformat(timetable["week1_monday"])
    week = teaching_week(week1, day)
    weekday_name = WEEKDAY_NAMES[day.isoweekday() - 1]
    lines = [f"早上好，今天是第{week}周{weekday_name}（{day.isoformat()}）。"]
    classes = classes_on(timetable, day)
    if not classes:
        lines.append("今天课表上没课，可以自由安排。")
    else:
        for c in classes:
            time_part = f" {c['time']}" if c["time"] else ""
            lines.append(f"- 第{c['periods']}节{time_part} {c['name']}，{c['room']}，{c['teacher']}")
    return "\n".join(lines)


def main(argv: list[str]) -> int:
    if len(argv) < 2:
        print(__doc__)
        return 2
    with open(argv[1], encoding="utf-8") as f:
        timetable = json.load(f)
    day = date.fromisoformat(argv[2]) if len(argv) > 2 else date.today()
    print(format_reminder(timetable, day))
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
