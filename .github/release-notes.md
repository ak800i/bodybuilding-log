**Bodybuilding Log**: a workout log compatible with *Bodybuilding Workout Log* (`zev.bodybuilding_log`), with in-depth statistics.

### Install
1. Download `BodybuildingLog-*.apk` below on your phone.
2. Open it and allow "Install unknown apps" for your browser or file manager when Android asks.

Updates install over the previous version and keep your data. Every release is signed with the same key.

### Bring your data from Bodybuilding Workout Log
In the original app, tap **Export → Backup for later restoration** and choose a folder; this writes `bbworkoutlog.db`. **Export to CSV** works too. Then open **Import / Export → Import file** in this app and pick the file. You'll see a preview before anything is written, and you can merge it with existing data or replace it.

### Highlights
- Fixed: on Android 15 and newer (for example Galaxy S23), the **Add exercises** button at the bottom of the exercise picker was hidden off screen. It now always sits above the navigation bar and the keyboard.
- **Skip an exercise** from the workout's ⋮ menu, with an optional reason. The workout moves on to the next exercise, and the skip shows in the overview, the summary, History and that exercise's history. Logging a set on it, or **Undo skip**, clears the skip.
- The workout screen shows the exercise name on its own line, with "Chest · Exercise 1/5 · Set 4" underneath. Swipe left or right to move between exercises.
- The weight and reps fields are more compact, with the same large numbers.
- Tapping the weight, reps or another number field selects the whole number, so you can type the new value directly. Tap again to place the cursor.
- **Save & next** scrolls back to the top so you can see the next exercise's name.
- On the last exercise of a routine, the button now says **Save & finish** and finishes the workout in one tap. If some exercises have no sets yet, it lists them and lets you go to them, finish anyway, or keep going. It no longer jumps back to skipped exercises without telling you.
- The **Rest is over** notification now shows an exclamation mark instead of a stopwatch.
- New **Settings → Rest timer → Repeat until acknowledged** (off by default): the rest-over sound, vibration and notification repeat every 30 s (adjustable) until you open or touch the app, tap **Stop**, or dismiss the notification.
- **Weight** or **Added weight** now appears above **Reps** when logging a set or editing it in a workout or in History.
- On the workout screen, **This workout** and each **History** card show sets from last to first, keeping their original numbers.
- The workout keyboard no longer reopens after choosing a rest duration or returning to the app; tap an input to type.
- In **History → workout → Edit**, exercise and set menus let you replace exercises, reorder exercise groups and sets, or move a single set to another exercise without losing recorded values.
- The **Add exercises** picker now keeps its selected-exercise button above the keyboard and system navigation area.
- In **Routines**, drag the handle to change your **Custom** order, or tap the sort button for **Last used**. **Start workout** follows the same order. Switching modes keeps your custom arrangement.
- Log workouts the same way as before: routines, supersets, rest timer with notification, history, records, measurements.
- Statistics: training volume and frequency trends, a consistency heatmap and streaks, and muscle-group balance. Also day-of-week and time-of-day habits, PR timelines, rep maxes and estimated 1RM charts.
- Routine stats before you start: average, shortest and longest workout duration, expected finish time, last time's numbers, per-exercise targets and muscle recovery. Open them with the insights button on a routine in *Start workout*.
- Workouts you forgot to finish don't skew your stats: durations over 5h are ignored by default. You can change the limit in *Settings → Statistics*.
- CSV export compatible with the original app, plus full JSON backups.
