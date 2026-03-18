# Custom Reminder Timing Feature - Implementation Summary

## Overview
Successfully implemented a feature that allows users to set custom reminder times when adding tasks. Users can now choose when they want to be notified before the actual task time.

## Changes Made

### 1. Task.kt
- **Added field**: `reminderMinutesBefore: Int = 0`
  - Stores how many minutes before the task time the reminder should trigger
  - Default value of 0 means reminder at task time
  - Examples: 15 = 15 minutes before, 60 = 1 hour before, 1440 = 1 day before

### 2. TodoViewModel.kt
- **Updated `addTask()`**: Now passes `reminderMinutesBefore` to `scheduleAlarm()`
- **Updated `updateTask()`**: Now passes `reminderMinutesBefore` to `scheduleAlarm()`
- **Modified `scheduleAlarm()`**: 
  - Added `reminderMinutesBefore` parameter with default value of 0
  - Calculates actual alarm time: `alarmTimeMillis = timeMillis - (reminderMinutesBefore * 60 * 1000L)`
  - Schedules the alarm at the calculated time instead of the task time

### 3. TodoScreen.kt

#### AddTaskDialog Function
- **Updated signature**: Added `Int` parameter to `onSave` callback for reminder minutes
- **Added state variable**: `var reminderMinutesBefore by remember { mutableStateOf(initialTask?.reminderMinutesBefore ?: 0) }`
- **Added UI section**: "Reminder" selection with preset options:
  - At task time (0 minutes)
  - 5 minutes before
  - 15 minutes before
  - 30 minutes before
  - 1 hour before (60 minutes)
  - 1 day before (1440 minutes)
- **Updated onSave call**: Now passes `reminderMinutesBefore` as the 6th parameter

#### Task Creation/Update
- **Updated callback**: Modified to accept and use `reminderMinutes` parameter
- **Task creation**: Includes `reminderMinutesBefore = reminderMinutes` when creating new tasks
- **Task update**: Includes `reminderMinutesBefore = reminderMinutes` when updating tasks

#### Task Detail Dialog
- **Added reminder display**: Shows the selected reminder timing in a user-friendly format
- **Styled with**: Secondary color to make it visually distinct

## How It Works

1. **User adds/edits a task**: Selects desired reminder time from preset options
2. **Task is saved**: The `reminderMinutesBefore` value is stored with the task
3. **Alarm is scheduled**: ViewModel calculates the actual notification time by subtracting reminder minutes from task time
4. **Notification triggers**: At the calculated time (e.g., 15 minutes before the task), the user receives a notification
5. **User views task**: The detail view shows when the reminder is set (e.g., "Reminder: 15 minutes before")

## Example Scenarios

### Scenario 1: Meeting at 3:00 PM with 15-minute reminder
- Task time: 3:00 PM (15:00)
- Reminder: 15 minutes before
- Notification time: 2:45 PM (14:45)

### Scenario 2: Deadline at 5:00 PM with 1-day reminder
- Task time: Tomorrow 5:00 PM
- Reminder: 1 day before
- Notification time: Today 5:00 PM

## Testing Instructions

1. Open the app in Android Studio
2. Sync Gradle to ensure all dependencies are loaded
3. Build and run on a device/emulator (API 24+)
4. Add a new task:
   - Enter title and description
   - Select date and time
   - **NEW**: Select a reminder option (e.g., "15 min before")
   - Save the task
5. The notification will trigger at the calculated time (task time - reminder offset)
6. View the task details to see the reminder setting displayed

## Notes

- The reminder time is calculated when the alarm is scheduled
- If a task is updated, the old alarm is cancelled and a new one is scheduled with the updated reminder time
- The feature maintains backward compatibility - existing tasks without the field will default to 0 (reminder at task time)
- All reminder calculations are done in milliseconds for precision
