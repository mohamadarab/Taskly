# Taskly

Taskly is an offline-first Android task manager built with Kotlin, Jetpack Compose and Room.

## Current implementation
- Create, edit, complete and delete tasks
- Task notes and due date/time
- Configurable reminder date/time using Android AlarmManager
- Notification channel for task reminders
- Reminder rescheduling after device reboot
- Local Room database; no account or remote server required
- Light/dark theme toggle
- Jalali date formatting for task dates

## Build
The GitHub Actions workflow **Android APK** builds a debug APK with JDK 17 and Gradle 8.11.1 and uploads it as the `Taskly-debug-apk` artifact.

## Status
This is an active development build. A successful CI build verifies compilation and APK packaging, but does not replace physical-device testing. Calendar input is currently through Android's date/time picker; Jalali display conversion is provided in the task list.
