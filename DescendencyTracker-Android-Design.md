# DescendencyTracker for Android — Product & Technical Design

Nov 24, 2026 · @Riley

## Overview

The Android app is a phone- and tablet-first version of the DescendencyTracker desktop app: it tracks people, family links and temple ordinance status for a family line, and shows what work is ready now. Its signature feature is **Capture**: tap a field, select or copy text in FamilySearch, Ancestry or any other app, and the field fills itself — usually without leaving the source app.

**Goals**

- Keep the desktop data model and rules, so a backup moves between the two apps unchanged.
- Make entering a person from an online tree take seconds: one tap per field, no retyping.
- Work one-handed on a phone and two-pane on a tablet or foldable.
- Work fully offline; nothing leaves the device unless the user exports it.

**Non-goals for version 1**

- Logging in to FamilySearch or Ancestry, or reading their data through an API.
- Reading web pages automatically (scraping). Every capture starts with the user selecting or copying text.
- Cloud sync between devices. Backup import and export covers moving data in version 1.

The desktop app's touch mode is the starting point for this design: its large tap targets, tap-to-pick status chips, date keypad and action bar carry over directly.

## Data model

The Android app reuses the desktop schema table for table, so the SQLite backup file the desktop app exports opens on Android as-is. Two optional additions support Capture.

| Entity | Key fields | Notes |
| --- | --- | --- |
| Person | preferred name (required), given names, surname, sex, living, birth date text + precision, death date text + precision, FamilySearch PID, reviewed status, notes, root flag | Flags: confirmed no children, confirmed no spouse, non-blood relative, no more findable. Deletes are soft (row kept, marked deleted). |
| Person ordinance status | baptism, confirmation, initiatory, endowment, sealed to parents — each a status plus a reserved flag; ordinance notes | One row per person. |
| Parent–child link | parent, child, child order, notes | A child has at most two parents. |
| Spouse link | person A, person B, marriage date text, marriage notes, sealing-to-spouse status + reserved flag, sealing status date, sealing notes |  |
| Line stewardship | per ancestor line | Carried over unchanged from the desktop app. |
| **New:** external link | person, site (FamilySearch, Ancestry, MyHeritage, Find a Grave, other), URL or record ID | Lets one person hold several online records, not only a FamilySearch PID. |
| **New:** birth place, death place | text on Person | The desktop app has no place fields; captured places need somewhere to go. Add the same columns to the desktop app so backups stay symmetric. |

**Value sets**

- Ordinance status: Complete, Open, Reserved (Open + reserved flag), Blocked 110, Soon 1Y, Soon 2Y, Soon 5Y, Soon 10Y, Not Applicable, Unknown.
- Date precision: Exact, Month + Year, Year Only, Unknown — set automatically from the date text, as on desktop.
- Sex: Male, Female, Unknown. Reviewed status: Not Reviewed, In Progress, Reviewed.

The derived views — work queue, ancestor-line summaries and ordinance eligibility, including the 110-year rule — are computed from these tables. Their rules should be ported from the desktop services together with their unit tests, so both apps give the same answers for the same data.

## Feature parity

Every desktop feature has an Android equivalent. Most become a screen or a sheet, and keyboard shortcuts become gestures or the search screen.

| Desktop feature | Android equivalent | Version |
| --- | --- | --- |
| People list with search and filters (All, Born 110+, 110+ with incomplete ordinances) | People screen: search bar plus filter chips; alphabet fast-scroll | 1 |
| Selected-person header and action bar | Person screen: header card (name, life span, PID chip, relationship to root, family counts) and a bottom action row | 1 |
| Person editor dialog | Full-screen editor with sections; every field can be filled by Capture | 1 |
| Add parent / child / spouse, with Save & Add Another | "+ Parent / + Child / + Spouse" on the person screen; editor keeps a **Save & add another** button | 1 |
| Mirror child to spouse; copy children to new spouse | Same options as switches in the add-relative sheet | 1 |
| Family tab (parents, spouses, children tables) | Family section on the person screen: three card lists; tap a card to go to that person | 1 |
| Ancestry and descendancy trees | Tree screen: expandable list on phones; side-by-side panes on tablets | 1 |
| Work queue with filters and preview | Work Queue tab: card list, filter chips, swipe a card to set its status | 1 |
| Ancestor lines and line workbench | Lines tab: line cards with status; tap for the workbench list with status chips | 2 |
| Ordinance status shortcut keys (C, O, R, B, 1, 2, 5, 0, N, U) | Colour-coded status chips; hardware-keyboard shortcuts kept for tablets with keyboards | 1 |
| Command palette (Ctrl+K) | Global search screen: people and actions | 1 |
| Pinned and recent people | Pinned and Recent rows at the top of People; long-press a person to pin | 1 |
| Set as root | Person screen menu; root shown in the top bar | 1 |
| Copy PID | Tap the PID chip; long-press opens it in FamilySearch | 1 |
| Date keypad, automatic date precision, name splitting, PID paste splitting | Built into the editor; the same parsing code powers Capture | 1 |
| Export and import backup (SQLite file) | Android Storage Access Framework file picker; same file format | 1 |
| Dark mode | Follows the system theme, with an override in Settings | 1 |
| Keyboard / touch mode switch | Not needed: the phone UI is touch-first, and hardware keyboards get shortcuts automatically | — |
| — | **Capture** from FamilySearch, Ancestry or any app (next section) | 1 |

## Capture: tap a field, copy from FamilySearch, auto-fill

Capture works by **arming** a field in the app, then sending text to it from another app. The fastest route never needs the clipboard: the user selects text in FamilySearch or Ancestry and taps **Fill in DescendencyTracker** in the text-selection menu. The text lands in the armed field and the user stays in the source app.

**Capture flow · 3 entry routes, 1 parser**

```mermaid
flowchart LR
    A["Tap capture icon<br/>(arms a field or person queue)"] --> S[CaptureSession]
    R1["Select & Fill<br/>ACTION_PROCESS_TEXT"] --> P[CaptureParser]
    R2["Copy & Return<br/>clipboard read on focus"] --> P
    R3["Share a page<br/>ACTION_SEND"] --> P
    S --> RT[CaptureRouter]
    P --> RT
    RT --> F["Armed field filled<br/>(confirmation + Undo)"]
    RT --> RC["Review card<br/>(multi-fact text)"]
    F --> N["Queue advances to<br/>next empty field"]
```

Whichever way text arrives, it passes through the same parser and lands in the armed field; a person-capture queue then moves on to the next empty field.

### Arming fields

- Every capturable field (name, PID, birth date, birth place, death date, death place, marriage date, notes) has a small capture icon. Tapping it arms that field; the field glows and a banner reads "Waiting for text → Birth date".
- **Capture a person** arms a queue of fields in order: Preferred name → PID → Birth date → Birth place → Death date → Death place. Each capture fills the current field and moves on to the next empty one, so a whole person takes about six selections.
- The armed state persists while the user is in another app, shown as an ongoing notification ("Capturing for Mary Ann Jones · next: Birth date") with **Skip** and **Stop** buttons.
- Arming ends when the queue is finished, when the user taps Stop, or after 15 minutes without a capture.

### Three ways text arrives

| Route | What the user does | How it works on Android | Leaves source app? |
| --- | --- | --- | --- |
| **Select & Fill** (primary) | Long-press text in FamilySearch, Ancestry or Chrome, then tap *Fill in DescendencyTracker* in the selection menu | The app registers for `ACTION_PROCESS_TEXT` (Android 6.0+). The selected text arrives in `EXTRA_PROCESS_TEXT`. A translucent activity fills the armed field, shows a short confirmation and closes. | No |
| **Copy & Return** (fallback) | Copy text anywhere, then switch back to the app (recent apps, back gesture, or split screen) | Android 10+ only lets the focused app read the clipboard, so the app reads it when its window regains focus. It fills the armed field only if the clip is new since arming. | Yes, briefly |
| **Share a page** | Use *Share* on a FamilySearch or Ancestry person page | The app accepts `ACTION_SEND` with text. A FamilySearch person URL yields the PID; any other record URL becomes an external link on the person. | No |

Some apps draw text in ways that offer no selection menu (images, canvas-drawn views, some custom views). For those, Copy & Return is the fallback. Testing on the current FamilySearch and Ancestry Android apps and on Chrome is milestone 1 work (see Build plan).

### After the text arrives

1. The capture parser (next section) cleans the text and recognises its type: PID, date, place, name or free text.
2. If the type fits the armed field, the field is filled. Dates are normalised to "14 Jun 1904" and the precision is set automatically.
3. If it fits a *different* field better — a PID arriving while Name is armed — the app fills the field it fits and keeps the armed field waiting. The confirmation says where the text went.
4. If one selection holds several facts ("John Smith · 1850–1920 · KWJ1-ABC"), the app shows a review card listing each recognised fact and its target field, all ticked. One tap fills them all.
5. Every fill gives a short vibration and an **Undo** in the confirmation. A field the user already typed in is never overwritten silently: the old value appears in the review card for confirmation.

### Optional: built-in browser

A split-screen **Browse** tab can host FamilySearch or Ancestry in an in-app WebView, with the person editor alongside on tablets. Because the app stays in the foreground, it can listen for clipboard changes continuously, and it can add its own *Fill → Birth date* item to the selection menu. The user still signs in to those sites themselves. This route is deferred to version 2 until the sites' terms of use have been reviewed (see Platform constraints).

## Capture parsing rules

One pure-Kotlin parser turns any captured text into typed facts. It has no Android dependencies, so it is unit-tested on its own and can be shared with the desktop app later. It extends the desktop helpers that already exist: date normalisation, date-precision detection, name splitting and PID splitting.

**Clean-up first:** trim; collapse whitespace and line breaks; remove zero-width characters; replace smart quotes; strip leading labels and bullets such as "Birth:", "Born", "b.", "Death", "Died", "d.", "•", "·"; drop status words like "Deceased" and "Living" but note them as a hint for the Living flag.

| Recogniser | Example input | Result |
| --- | --- | --- |
| FamilySearch PID | `kwj1 abc`, `KWJ1-ABC`, `ID: KWJ1-ABC` | PID `KWJ1-ABC` (four + three characters, upper-cased, same rule as desktop) |
| FamilySearch person URL | `https://www.familysearch.org/tree/person/details/KWJ1-ABC` | PID `KWJ1-ABC`, plus an external link |
| Other record URL | an Ancestry, MyHeritage or Find a Grave page, or a FamilySearch `ark:` record link | External link on the person; never treated as a tree PID |
| Exact date | `14 June 1904`, `June 14, 1904`, `6/14/1904`, `1904-06-14` | `14 Jun 1904`, precision Exact |
| Partial date | `June 1904`, `1904` | `Jun 1904` (Month + Year), `1904` (Year Only) |
| Qualified date | `abt 1850`, `circa 1850`, `bef 1900`, `between 1850 and 1855` | Kept as typed with a standard qualifier (`abt 1850`); precision Unknown |
| Life span | `1850–1920`, `1850 - 1920`, `b. 1850 d. 1920` | Birth `1850` and Death `1920` |
| Place | `Springville, Utah, Utah, United States` | Place text, commas kept |
| Name | `MARY ANN JONES`, `Mary Ann Jones` | Preferred name `Mary Ann Jones`; given `Mary Ann`, surname `Jones`. All-caps text is title-cased; mixed case is kept. |
| Sex | `Male`, `Female`, `M`, `F` | Sex |
| Free text | anything else | Notes, only when a notes field is armed; otherwise the user is asked where it goes |

**Multi-fact text.** The parser splits a selection on line breaks and on separators (•, ·, |, tabs). It then classifies each piece, and recognises labelled pairs such as "Birth 14 June 1850 Springville, Utah" as date + place for the same event. The result is the review card described above. If two pieces claim the same field, both are shown and neither is ticked.

**Deciding between types.** A piece that fits more than one type uses the armed field as the tie-breaker. For example, "Jordan" could be a name or a place; with Birth place armed it becomes a place.

**Test corpus.** The exact text each site produces when copied is not documented and changes over time. Milestone 1 collects real copied samples from FamilySearch and Ancestry (web and Android apps) into a fixture file. Each fixture records the input and the expected facts; the parser must pass all of them before release, and every new failure report adds a fixture.

## Screens and UX

The app has four bottom-navigation tabs — **People, Work Queue, Lines, Search** — plus a person screen and an editor. On tablets and unfolded foldables, the list and the person screen sit side by side (list–detail layout), like the desktop split panes.

| Screen | Contents | Key interactions |
| --- | --- | --- |
| People | Search bar, filter chips, Pinned and Recent rows, the full list with life span and PID | Tap opens the person; long-press pins; floating **+ Person** button |
| Person | Header card (name, life span, PID chip, relationship to root, family counts); ordinance chips; Family section with Parents, Spouses, Children cards; notes | Bottom action row: Edit, + Parent, + Child, + Spouse, More (Set as root, Pin, Details, Delete). Tap a relative card to move to that person; the back button returns along the path. |
| Editor | Sections as on desktop: Identity, Life details, Ordinances, Relationship status, Notes. Each capturable field has a capture icon; **Capture a person** is at the top. | Save, Save & add another, Undo for the last capture |
| Add relative sheet | Pick an existing person (search) or create a new one; mirror-to-spouse and copy-children switches | New people open the editor already armed for Capture |
| Work Queue | Cards with bucket, name, PID and flag badges; filter chips matching the desktop filters | Swipe right: mark Complete. Swipe left: status sheet. Tap: open the person. |
| Lines | Ancestor-line cards with line status and counts; tap opens the line workbench | Status chips on each work item |
| Trees | Ancestry and descendancy as expandable lists, coloured by attention status as on desktop | Tap selects; long-press sets as root |
| Search | One box over people and actions, like the desktop command palette | Results open the person or run the action |
| Settings | Theme, export and import backup, Capture options (which fields a person-capture queue includes, auto-advance on or off), test-data reset |  |

**Touch rules carried from desktop touch mode:** tap targets at least 48 dp; statuses picked from colour-coded chips, never dropdowns; a date keypad sheet with digits, month names and abt/bef/aft; confirmations shown as short messages with Undo instead of dialogs.

**Accessibility:** every chip and capture icon has a content description ("Capture birth date"); confirmations are announced to TalkBack; colours are never the only signal, since every chip carries its word as well.

## Technical architecture

The app is a single-activity Kotlin app: Jetpack Compose for the UI, Room over SQLite for storage, and one small Capture subsystem that every entry route feeds. The layering mirrors the desktop app (domain → repository → service → UI), so the services port across almost line for line.

| Layer | Choice | Notes |
| --- | --- | --- |
| Language and UI | Kotlin, Jetpack Compose, Material 3 | Adaptive layouts (window size classes) for phone, tablet and foldable |
| Minimum Android version | Android 8.0 (API 26); target the current API level | `ACTION_PROCESS_TEXT` needs 6.0+; the clipboard focus rule applies from 10+ and is handled either way |
| Storage | Room on SQLite, schema matching the desktop tables | Room migrations replace the desktop `SchemaMigrator`; a migration test opens a real desktop backup |
| Domain and rules | Plain Kotlin module `core`: entities, enums, work queue, eligibility, ancestor-line summaries, capture parser | No Android imports; ported from the Java services together with their JUnit tests |
| State | ViewModels exposing `StateFlow`; Hilt for dependency injection |  |
| Capture | `CaptureSession` (singleton holding the armed field or queue), `CaptureParser` (in `core`), `CaptureRouter` (decides which field each fact goes to) | Survives process death by saving the session to DataStore |
| Entry points | `ProcessTextActivity` (translucent, `ACTION_PROCESS_TEXT`); `ShareReceiverActivity` (`ACTION_SEND` text/plain); the clipboard read on window focus in `MainActivity` | The two activities finish within a second and never show full UI |
| Notification | Ongoing "Capturing…" notification with Skip and Stop actions | Needs the `POST_NOTIFICATIONS` permission on Android 13+; Capture still works without it |
| Backup | Storage Access Framework (`CreateDocument` / `OpenDocument`) | Same `.db` file the desktop app writes; a safety copy is made before import, as on desktop |

**Why a translucent activity for Select & Fill:** Android delivers the selected text to an activity, not a background service. A transparent, no-history activity can update the session, write to Room, show a confirmation and finish, so the user stays in FamilySearch or Ancestry.

**Why not an accessibility service or a floating bubble:** an accessibility service could read other apps' screens automatically, but Google Play restricts that permission to accessibility tools, and it would read far more than the user chose to share. A floating overlay bubble needs the "display over other apps" permission and still cannot read the clipboard unless it takes focus. Select & Fill gives the same one-tap result without either permission.

## Platform constraints, privacy and terms

Capture is designed so the app only ever sees text the user deliberately selected, copied or shared. That keeps it within Android's clipboard rules, Google Play policy and, most likely, the source sites' terms.

| Constraint | Effect on the design |
| --- | --- |
| Android 10+: only the focused app (or the keyboard) can read the clipboard | Copy & Return reads the clipboard when the app's window regains focus, never in the background. Select & Fill does not use the clipboard at all. |
| Android 12+: a system message appears when an app reads the clipboard | Expected and acceptable; the app reads only while a field is armed, so the message always follows a user action. |
| Android 13+: copied text shows a system preview; apps can mark clips as sensitive | No change needed. The app never writes sensitive data to the clipboard; copied PIDs are not sensitive. |
| Some apps offer no text-selection menu, or hide third-party menu items | Copy & Return covers them. Test results per app go in the release notes. |
| Google Play: the accessibility API is only for accessibility tools; display-over-apps is closely reviewed | Neither permission is used. |
| Living people's data is personal data | Everything stays on the device. There is no analytics on field contents, and no network permission in version 1. Backups are files the user chooses where to save. Android's auto backup is turned off for the database, so family data is not copied to Google Drive without the user's choice. |
| FamilySearch and Ancestry terms of use | The app does not log in, scrape or call their APIs; it receives text the user selects. **Open question:** have someone read both sites' current terms before release, and before building the in-app browser. FamilySearch offers a developer API program; a later version could use it with the user's sign-in instead of capture. |

## Build plan

Build Capture early and prove it against the real FamilySearch and Ancestry apps. It is the one feature with outside unknowns; everything else is a port of working desktop logic.

1. **Spike: prove Capture.** Build a throwaway app with `ProcessTextActivity`, a share receiver and clipboard-on-focus. Test it in the FamilySearch app, the Ancestry app and Chrome on two Android versions (10 and the latest). Collect 50+ real copied samples as parser fixtures. Exit when Select & Fill is confirmed in at least two of the three.
2. **Core module.** Port the entities, enums, work queue, eligibility and ancestor-line services to Kotlin, with their existing unit tests. Write the capture parser against the fixtures.
3. **Storage and backup.** Room schema matching the desktop tables, plus the two new place columns and the external-link table. Import a real desktop backup in an instrumented test. Add the same columns to the desktop app.
4. **People, person and editor screens,** with Capture wired into every field and the person-capture queue.
5. **Family links:** add parent, child and spouse with Save & add another, mirroring and child copying.
6. **Work Queue, Trees and Search.**
7. **Lines and workbench, Settings, polish, accessibility pass, Play release.**

**Testing**

- Unit tests: `core` services (ported) and the parser fixtures.
- Instrumented tests: Room migrations, desktop backup import, `ProcessTextActivity` filling an armed field.
- Manual matrix for each release: Select & Fill and Copy & Return in the FamilySearch app, the Ancestry app and Chrome, on a phone and on a tablet.

**Open questions**

- [ ] Do the current FamilySearch and Ancestry Android apps show third-party items in their text-selection menu? (Answered by milestone 1.)
- [ ] Should a desktop backup and an Android backup be merged, or does import always replace? Desktop import replaces today.
- [ ] Is the in-app browser wanted in version 2, after the terms review?
- [ ] Should the desktop app gain Capture as well? It could listen to its own clipboard while a field is armed, reusing the same parser rules.
