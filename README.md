# Rise & Move

Rise & Move is an Android alarm that keeps ringing until its camera verifies the configured exercise goal. Verified reps and whole seconds of movement are saved as you go. Leaving the challenge or locking the phone leaves the alarm active.

## Set up an alarm

1. Open **Rise & Move** and allow exact alarms, notifications, and camera access in **Alarm setup**. If you skip full-screen access on newer Android versions, open the ringing notification to reach the challenge.
2. Tap **Add alarm**. Set the time, label, optional repeat days, and sound. Choose an exercise category, activity, and goal. You can also turn on **Vibrate while ringing**. Use **Test challenge** to check the camera before you save.
3. When the alarm rings, follow the positioning guidance and complete the activity. The sound stops when your goal is reached. If another alarm came due during the challenge, its own challenge follows.

| Category | Activities and goals |
| --- | --- |
| Strength | Push-ups, squats, and side arm raises. Set 1–30 reps. |
| Cardio & movement | Jumping jacks and marching in place use reps. Dance uses 5–120 seconds of detected movement. |
| Yoga | Mountain, Chair, and Tree. Set 5–120 seconds in the detected pose. |
| Breathing | Even breathing and Longer exhale. Set a number of guided cycles. |
| Custom | Name your activity and set 5–120 seconds of detected upper-body movement. |

Camera frames are processed on the device and discarded. Yoga timers advance while the selected pose is detected. For breathing, the camera checks that you stay in view and the screen paces each inhale and exhale. If tracking is lost, move back into view to continue where you left off.

Open **Challenge history** to see your 30 most recent completed alarms with their activity, result, and completion time. Practice sessions stay outside the history.

Use **Skip next** on an enabled repeating alarm to skip its upcoming occurrence. The confirmation shows the skipped time and the following alarm. Editing its label, sound, or exercise keeps the skipped occurrence. Changing the alarm time or repeat days calculates a new schedule.

Use **Duplicate alarm** to start a new alarm with the original settings. Change the time or any other setting, then tap **Save and turn on** to schedule the copy.

Enabled alarms are restored after Android finishes booting and the phone is first unlocked. If an enabled alarm fell due while the phone was off, it runs once when schedules are restored. Android system controls such as force-stop, alarm volume, permission removal, and device shutdown can interrupt app delivery or sound.

## Build and test

Open this folder in Android Studio with JDK 17 and Android SDK Platform 35. On Windows, run `.\gradlew.bat testDebugUnitTest assembleDebug`. On macOS and Linux, run `./gradlew testDebugUnitTest assembleDebug`. The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. The app supports Android 8.0 and later.

The automated checks cover dismissal at the exact goal, persisted partial progress, overlapping alarms, recurring dates, stale deliveries, legacy alarm migration, and pauses in movement tracking.

## Physical-device checks

- Test push-ups, squats, and timed movement in good light. Check that partial reps, stillness, and losing the pose leave the goal incomplete.
- Set an alarm a minute ahead and lock the phone. Check that the sound starts, Back and Home leave the alarm active, and the sound stops at the goal.
- Test a recurring alarm, turn off an upcoming alarm, and reboot before a future alarm to verify Android restores it.
