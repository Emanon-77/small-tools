# 课表 App（Android 源码）

原生 Kotlin 安卓课表 App，通用模板，内置虚构示例数据，不包含任何真实个人信息。

## 功能

- 按教学周换算自动定位当前周（锚点：第 1 周周一日期）
- 今日课程列表：节次、具体时间、课程名、教室、老师
- 本周课表：周一到周日逐日列出课程
- 单周/双周、不同周次换教室
- 左右按钮切换周次
- App 内添加/删除课程（存在手机本地）
- 自动导课：粘贴课表 JSON 或选择课表文件，一次导入全部课程，并同步第1周日期与节次时间（格式见仓库 examples/timetable.example.json）
- 设置周数/时间：确认本周是第几周自动校准，或改第1周周一日期；可修改每节课时间、隐藏示例课程

## 改成你自己的课表

编辑 `app/src/main/java/com/example/timetable/TimetableData.kt`：

- `WEEK1_MONDAY`：你学校第 1 周周一的日期
- `PERIOD_TIMES`：节次作息时间
- `COURSES`：课程列表（星期、节次、周次、教室、老师）

## 编译

方式一：GitHub Actions 自动编译（推荐，不用装环境）

在仓库网页端新建文件 `.github/workflows/build-apk.yml`（内容见下方），
之后每次 push 都会自动编译，在仓库的 Actions 页面下载 `timetable-debug-apk`
产物，解压得到 APK 装到手机即可。也可以在 Actions 页面手动点 Run workflow 触发。

```yaml
name: Build Android APK
on:
  push:
    paths: ["android-app/**", ".github/workflows/build-apk.yml"]
  workflow_dispatch:
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: "17" }
      - uses: gradle/actions/setup-gradle@v4
        with: { gradle-version: "8.7" }
      - name: Build debug APK
        working-directory: android-app
        run: gradle assembleDebug --no-daemon
      - uses: actions/upload-artifact@v4
        with:
          name: timetable-debug-apk
          path: android-app/app/build/outputs/apk/debug/app-debug.apk
```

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
