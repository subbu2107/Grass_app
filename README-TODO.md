Todo Reminders feature — Quick guide

Overview
- Adds a simple todo/task system with time-based reminders (AlarmManager + BroadcastReceiver).
- Local storage: `SharedPreferences` (JSON via Gson).
- UI: Compose screen with a `CalendarView` and a one-day timeline. Add tasks with category/type and a date/time picker.

Files added
- app/src/main/java/com/example/grovim/todo/Task.kt
- app/src/main/java/com/example/grovim/todo/TaskRepository.kt
- app/src/main/java/com/example/grovim/todo/TodoViewModel.kt
- app/src/main/java/com/example/grovim/todo/TodoScreen.kt
- app/src/main/java/com/example/grovim/todo/NotificationHelper.kt
- app/src/main/java/com/example/grovim/todo/AlarmReceiver.kt
- Updated: app/src/main/AndroidManifest.xml (permission + receiver)
- Updated: app/src/main/java/com/example/grovim/MainActivity.kt (requests notification permission and launches Todo screen)
- Updated: app/build.gradle.kts (adds Gson dependency)

Run steps (Android Studio)
1. Open the project in Android Studio.
2. Sync Gradle (it will pick up the new Gson dependency).
3. Build and run on a device or emulator running API 24+ (targetSdk 36).
4. On Android 13+ you'll be asked for `POST_NOTIFICATIONS` permission — allow it to receive notifications.

How to test reminders
1. Launch the app — it shows a calendar at top and a timeline for the selected day.
2. Tap the floating "Add" button to open the add dialog.
3. Enter a `Title`, optional `Description`, choose date/time (use date picker then time picker), select Category and Type, then Save.
4. The task will appear in the day timeline for the selected date/time.
5. When the scheduled time arrives, a notification will be posted by the `AlarmReceiver`.

Notes & limitations
- Storage uses `SharedPreferences` + Gson for simplicity. For larger apps consider `Room` or `DataStore`.
- Alarms are scheduled with `AlarmManager.setExactAndAllowWhileIdle` for better accuracy but still subject to platform constraints.
- If you uninstall or clear app data, stored tasks and scheduled alarms are lost.

If you want, I can:
- Migrate persistence to `Room` with proper migrations.
- Add recurring tasks and snooze actions.
- Improve calendar UI with a Compose calendar library.

*** End of README ***