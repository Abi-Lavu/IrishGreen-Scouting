# BUILT Scouting

Android match-scouting app for BUILT, the IRISH 2026 offseason game. One scout watches one
robot per match. BUILT is 2v2, so each match needs 4 scouts; the team has 6 tablets, so 2 are
spares. Everything is saved on the tablet first and uploads to the "BUILT Scouting" Supabase
project whenever the tablet has Wi-Fi.

## How to run scouting at comps

### Before the event
1. Charge every tablet and battery pack the night before.
2. Install the latest app on all 6 tablets (see "Building the app" below) and open it once on
   each tablet while it has Wi-Fi.
3. On one tablet, scout a test match with a match number of 900 or higher, tap **Sync Now** in
   the side menu, and check the row appears in the Supabase Table Editor
   (`scouting_records`). Delete the test row afterwards.

### At the event
1. Put tablets on charge as soon as you arrive. Keep a battery pack on every tablet in use and
   spares on charge at all times.
2. There is no schedule to download. For every match, each scout taps **Scout a match** and
   enters:
   - the match number (as shown on the field display),
   - the team they are watching (Green, Blue, Yellow, Red, Orange, Raiders or OSCAR),
   - the alliance colour (Red or Blue).
   The scouter name is optional. Tell scouts who to watch before each match so all 4 robots
   are covered and no robot is scouted twice. If a tablet already saved that match and team,
   a red warning appears; check with the scout before carrying on.
3. Make sure scouts have their tablets before the opening ceremony starts. Oversee scouting
   and fix any problems.
4. During a match the scout presses ▶ when AUTO starts. The app runs the AUTO clock (0:20),
   then the end-of-AUTO screen (answer LEAVE, extra FUEL and AUTO malfunction), then the TELEOP
   clock (2:20), which starts when the scout taps **Continue scouting**. After TELEOP the scout
   fills in the summary, including the alliance's FUEL counts and the match result, and taps
   **Submit**.
5. If a robot is not on the field, the scout picks **On Field: No** on the start screen and
   only fills in the alliance FUEL counts and match result.
6. If the app closes or the tablet dies mid-match, reopen it: home asks to resume the match.
   The clock catches up by itself.
7. There is no Wi-Fi at comp, and that is fine: submitted matches wait on the tablet. Do not
   let scouts tap **Sync Now**. When you get a break (lunch, end of day, the hotel), connect
   the tablets to Wi-Fi or a hotspot. They upload by themselves when they connect or when the
   app opens; you can also open the side menu and tap **Sync Now**. The side menu shows how many
   matches are still waiting, e.g. "Sync Now (3 pending)".
8. Come back from lunch 5-10 minutes early so nobody misses the first match after lunch.
9. Write down anything unusual: a replayed match, a tie, or a tablet that scouted the wrong
   robot. Fix those rows in Supabase after the event.
10. Write down the names of people who miss scouting. Seriously.
11. Stop scouting about 5 matches before alliance selection, connect every tablet to Wi-Fi, and
    make sure each tablet's side menu says just "Sync Now", with nothing pending (IMPORTANT).
12. Read the data in the Supabase dashboard (Table Editor, or SQL Editor for averages). FUEL
    points are worked out by the database: AUTO FUEL is 4 points, TELEOP FUEL 2 points.

If you have problems please find me at comp or text me! Scouting will not always go perfectly
and that is ok.

## Building the app

1. Open the project in Android Studio.
2. Add the Supabase keys to `local.properties` (git-ignored, never commit them):
   ```
   SUPABASE_URL=https://<project-ref>.supabase.co
   SUPABASE_ANON_KEY=<publishable key>
   ```
3. Run the `app` configuration on a tablet or the `Pixel_Tablet` emulator.

The database table is defined in `supabase/schema.sql`. If you change the uploaded fields,
change `ScoutDataPayload`, `schema.sql` and `ScoutDataPayload.SCHEMA_VERSION` together.

## Tests

Unit tests run on the computer (no tablet needed):

```
./gradlew testDebugUnitTest
```

or right-click `app/src/test` in Android Studio and pick **Run 'All Tests'**. They check the
match timing and HUB sides against the game manual, that FUEL counters never go below zero,
and that the upload row matches `supabase/schema.sql`.
