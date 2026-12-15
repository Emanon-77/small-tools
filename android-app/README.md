# 课表 App（Android 源码）

原生 Kotlin 安卓课表 App，通用模板，内置虚构示例数据，不包含任何真实个人信息。

## 功能

- 按教学周换算自动定位当前周（锚点：第 1 周周一日期）
- 今日课程列表：节次、具体时间、课程名、教室、老师
- 本周课表：周一到周日逐日列出课程
- 单周/双周、不同周次换教室
- 左右按钮切换周次

## 改成你自己的课表

编辑 `app/src/main/java/com/example/timetable/TimetableData.kt`：

- `WEEK1_MONDAY`：你学校第 1 周周一的日期
- `PERIOD_TIMES`：节次作息时间
- `COURSES`：课程列表（星期、节次、周次、教室、老师）

## 编译

方式一：GitHub Actions 自动编译（推荐，不用装环境）

仓库的 `.github/workflows/build-apk.yml` 会在每次 push 后自动编译，
在仓库的 Actions 页面下载 `timetable-debug-apk` 产物，解压得到 APK 装到手机即可。
也可以在 Actions 页面手动点 Run workflow 触发。

方式二：本地编译

用 Android Studio 打开本目录，点 Run 即可；或命令行：

```bash
./gradlew assembleDebug
# APK 在 app/build/outputs/apk/debug/
```

## 说明

- 最低安卓版本：Android 8.0（API 26）
- 无第三方依赖，纯原生 Kotlin + 系统控件，包体积小
- debug 版 APK 可直接安装；正式发布请自行配置签名
