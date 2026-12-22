# Current Affairs top-up (Group 2 app): runbook

The notes cover news up to `covered_to` in `data/catopup/state.json`. A round adds everything since then.

1. `python3 tools/ca_topup.py start` (or `start YYYY-MM-DD`) - makes `data/catopup/<round>/` with the three briefs
   for the round's dates. If it says there is nothing to add, stop.
2. Research: 6 helpers (web search), one per category job in `jobs.md` (international_a, international_b,
   national_a, national_b, ap_a, ap_b) - "Read data/catopup/<round>/news-helper.md and jobs.md and follow them for
   job <job>; write news_<job>.jsonl in that folder." Each covers its categories thoroughly (typically 5-15 items
   a day), so a day yields roughly 30-60 items before checking, not a handful.
3. Verify: one helper per research file - "Read data/catopup/<round>/verify-helper.md ... your job is news_<job>"
   (split a file of more than 45 items into _a / _b first). Andhra Pradesh items get the same second-source check.
4. `python3 tools/ca_topup.py placejobs <round>` then one helper per job that has items (pa..pg) with
   `place-helper.md`; each ends with `ca_topup.py check <round> <job>` printing ok.
5. `python3 tools/ca_topup.py apply <round>`; `python3 tools/place_and_sort.py --sort-only`;
   `python3 tools/build_plan_mcq.py app/src/group2/assets`; set the MCQ total it printed in
   `app/src/testGroup2/java/com/appsc/prep/Group2Test.kt` (do NOT bump the app version for a round); run `pip install -q scikit-learn` if `place_and_sort.py` says it is missing, and `bash tools/setup_android_sdk.sh` (a fresh cloud
   session may have no Android SDK), then the Group 2 tests with `./gradlew -q --init-script tools/mirror.gradle testGroup2DebugUnitTest -Proborazzi.test.record=true`
   (the init script fetches Maven Central through Google's mirror, because Maven Central answers cloud machines with
   429), then `git checkout -- app/screenshots; git clean -fdq app/screenshots`; commit and push. `apply` also adds the round to
   `data/catopup/ca_update.json`: installed apps (4.20 and later) download that file from the repository's default
   branch by themselves and show the new items from their next start, so a new APK is not needed for every round.
   Never build or send an APK for a round: the owner does not want app files (4 Dec 2026); the app gets the news
   by download only.
   Report the count of items added, MCQs added and items dropped as unverified.

Rules: Group 2 exam level only (one-fact headline items); nothing goes in on one source; pages are named by
topic, never by date; helpers never use the Anthropic API and never run git.

Catch-up (re-cover days already in the app, thinly): `python3 tools/ca_topup.py catchup FROM TO` makes round
`cu_FROM_TO` with the same briefs and 6 research jobs; then steps 2-5 as above. `apply` publishes it in the pack with
the next free date (phones take only a round dated later than everything they have) and leaves `covered_to` as it is.
