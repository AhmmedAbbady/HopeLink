# HopeLink - Phase 2

Non-profit organization management system (CSE336 Software Design Patterns, Dr. Raghda Essam).
Java 8 or later, standard library only. Console application, plus an optional window (`GuiMain`).

## 1. Run it

Open a terminal **in the project folder** (the one that contains `src`). A Java JDK must be installed:
`javac -version` must work. The commands below are for Windows; on macOS/Linux use `/` instead of `\`.

**Compile** (again whenever the code changes):

```
javac -encoding UTF-8 -d out -sourcepath src src\Main.java src\GuiMain.java
```

**Run**:

```
java -cp out Main          (console version, in the terminal)
java -cp out GuiMain       (window version: the same menus in a window with an input box)
```

Both versions use the data file `hopelink_data.json` in the folder you run them from.

### Demo login accounts

The included `hopelink_data.json` is demonstration data. It already has two accounts:

| Role | Username | Password |
|---|---|---|
| ADMIN | `admin` | `123456` |
| STAFF | `staff_test` | `123456` |

ADMIN can use every menu, including **8. Admin control panel**. STAFF can use every menu except the admin panel
(the Proxy refuses it). Passwords are saved only as salted hashes; no password is written in the code.

### What happens at start-up

| Data file in the folder | What HopeLink does |
|---|---|
| `hopelink_data.json` with accounts (the included demo file) | Loads it and asks you to **log in** |
| A Phase 1 data file (format version 1, no accounts) | Keeps every record, gives events a state and registrations ticket codes, then asks you to **create the first admin** |
| No data file | Creates sample data and asks you to **create the first admin**; the data is saved after that |
| A damaged data file | Loads the last good backup (`.bak`) with its accounts, or, if there is none, starts as a new installation (see section 6) |

First-admin rules: username 3-20 letters, digits, `_` or `.`; password at least 6 characters.

To try a fresh start without touching the demo file, give HopeLink another file name:
`java -Dhopelink.db=trial.json -cp out Main` (delete `trial.json*` afterwards).

### Automated tests

```
javac -encoding UTF-8 -d out -cp out test\DonationCommandTest.java test\Phase2Test.java test\GuiTest.java
java -cp out DonationCommandTest
java -cp out Phase2Test test\phase1_sample_data.json
```

`test\phase1_sample_data.json` is a Phase 1 data file (format version 1, no accounts, no preferences) used to
test loading old data. The tests work on temporary copies; neither data file is changed.

**Window test** (opens the HopeLink window and types into it by itself; do not touch it while it runs).
Run both lines one after the other; `guitest.json` must not exist before the first line:

```
java -Dhopelink.db=guitest.json -cp out GuiTest demo_phase2_input.txt gui_run1.txt admin123 staff123
java -Dhopelink.db=guitest.json -cp out GuiTest test\gui_all_options.txt gui_run2.txt admin123 staff123 pass123 newpass1
```

The first line runs the full demo; the second uses every menu option as STAFF, then every admin option as
ADMIN. Each prints `GUI TEST PASSED` when all password prompts were hidden, no password appears in the
window, and there was no input error. Delete `guitest.json*` and `gui_run*.txt` afterwards.

**Scripted console demo** (starts with first-time setup, admin / admin123, so it uses its own data file):
`java -Dhopelink.db=demo_run.json -cp out Main < demo_phase2_input.txt` (delete `demo_run.json*` afterwards).

## 2. Design patterns

| Pattern | Classes | What it does in HopeLink |
|---|---|---|
| **Command** | `Command`, `CommandInvoker`, `RecordDonationCommand`, `UpdateDonationCommand`, `DeleteDonationCommand`; client `DonationController`; receiver `DonationFacade` | Every donation change is a command object, so the last one can be undone (Donations > 10). |
| **Adapter** | `LineInput` (target), `ScannerInputAdapter` (adapter), `java.util.Scanner` (adaptee), client `ConsoleIO` | `ConsoleIO` needs `readLine()`, but `Scanner` has `hasNextLine()`/`nextLine()`. `Main` calls `ConsoleIO.setInput(new ScannerInputAdapter(...))`. |
| **Facade** | `DonationFacade` over `DonationManager`, `DonationFactory`, the receipt decorators, `JsonDatabase` | One call records, updates, deletes or restores a donation: factory, manager (observers), receipt refresh and save. If saving fails, memory is put back. |
| **Template Method** | `AbstractMenuController` (`final run()`), 8 menu controllers | `run()` fixes the loop: `showMenu()` -> stop on 0 -> `handleChoice()` -> `afterAction(changed)` hook saves. |
| **Iterator** | `DonationManager implements Iterable<Donation>`, `DonationIterator`, client `DonationView.displayDonations(Iterator)` | The view reads donations only with `hasNext()`/`next()`, on a snapshot. `iteratorForDonor(id)` for giving history. |
| **State** | `EventState`, `ScheduledState`, `ActiveState`, `CompletedState`; context `Event` | SCHEDULED: register, start. ACTIVE: attendance/check-in, complete. COMPLETED: nothing changes. Other actions are refused by the state. |
| **Proxy** | `UserAdminService` (subject), `AdminProxy` (proxy), `UserManager` (real subject), `Session` | `AdminController` only knows `UserAdminService`. The proxy calls `requireAdmin()` before every account operation. |
| Strategy | `CommunicationStrategy`, 3 strategies, `CommunicationContext` | Channel chosen at runtime; event reminders use their own context. |
| Observer | `Subject`, `Observer`, `DonationManager`, `EventManager`, `LoggerObserver`, `EmailNotifierObserver` | Donation and event changes (now also start/complete/restore) notify the log and the coordinator. |
| Decorator | `Receipt`, `BasicReceipt`, `ReceiptDecorator` + 3 decorators | Optional receipt sections. |
| Factory | `DonationFactory`, `NotificationFactory` | Creates donation and notification types. |
| Singleton | `SystemLogger`, `JsonDatabase` | One log, one database. |
| MVC | `model`, `view`, `controller` | Views only read/print, controllers decide, models hold data. |

Why the state classes are in package `model`: the diagram marks `Event.changeState()`, `addRegistrationInternal()`
and `markAttendanceInternal()` as package-private (`~`), so only the states can call them. Java allows that only
inside the same package.

## 3. Requirements

| Requirement | Where | Menu |
|---|---|---|
| Donors, donations (online, check, in-kind) | `DonationController`, `DonationFacade`, `DonationFactory` | 1 > 1-9 |
| Undo last donation action | `CommandInvoker` | 1 > 10 |
| Receipts and tax documents | `ReceiptController`, decorators | 2 > 1-4 |
| Volunteers, skills, availability, **preferences** (optional) | `VolunteerController`, `Volunteer.preferences` | 3 > 1-4 |
| Tasks (create, view, edit, delete), assignments, hours | `VolunteerManager` | 3 > 5-10, 12, 13 |
| Assign by qualifications and preferences: find volunteers whose skills, availability or preferences match a word, then assign manually | `VolunteerManager.findBySkillOrAvailability()` | 3 > 14, then 3 > 7 |
| **Volunteer certificates** | `VolunteerManager.generateCertificate()` | 3 > 11 |
| Events CRUD | `EventController`, `EventManager` | 4 > 1-4 |
| Registration and attendance | `EventManager` + State | 4 > 5-8 |
| **Event ticketing** (code on registration, check-in by code) | `Registration.ticketCode`, `markAttendanceByTicket()` | 4 > 5, 11 |
| **Event states** | `EventState` classes | 4 > 9, 10 |
| **Event reminders** (Email or SMS by contact) | `EventController.sendReminders()` | 4 > 12 |
| Beneficiaries, needs, distributions | `BeneficiaryController` | 5 > 1-7 |
| **Program impact assessment** (score 1-5, count + average) | `ImpactAssessment`, `BeneficiaryManager.getProgramImpact()` | 5 > 8-10 |
| Communication: Email, SMS, social media | Strategy classes | 6 |
| System log, CRUD lookup table, database status | `LogController` | 7 |
| **Login, roles ADMIN / STAFF** | `AuthController`, `UserManager`, `Session` | start, 9 |
| **Admin control panel**: account CRUD, reset password, enable/disable, system overview | `AdminController` via `AdminProxy` | 8 |
| JSON saving, Phase 1 files still load | `JsonDatabase` (format version 2) | automatic |

Rules: a task with assignments cannot be deleted. A beneficiary's email can be removed with `-`. A donor with donations, or a beneficiary with distributions or assessments, cannot be deleted.
The last active admin cannot be deleted, disabled or made STAFF. You cannot delete or disable your own account.
Three wrong logins end the program. First-admin setup runs only for a new installation or a Phase 1 file. It never
runs for a Phase 2 file without accounts or after a damaged file.

## 4. Demo for the discussion (included demo data, log in as admin / 123456)

1. **Command + Facade**: Donations > 5 record $500 (Amina, online) > 7 edit it to 750 > 10 undo (back to 500) >
   8 delete it > 10 undo (same ID comes back). Each step prints the observer `>>` lines.
2. **Iterator**: Donations > 6 and > 9 (list printed only through `hasNext()`/`next()`).
3. **Facade + Decorator**: Receipts > 1, switch on all 3 add-ons. Then Donations > 7 change the amount and
   Receipts > 3: the tax amount follows.
4. **Template Method**: open any menu. Show `AbstractMenuController.run()` and one `handleChoice()`.
5. **State + tickets**: Events > 1 create > 5 register (ticket printed) > 7 mark attendance (refused: SCHEDULED) >
   9 start > 5 register (refused: ACTIVE) > 11 type the ticket code (checked in) > 10 complete > 7 (refused).
6. **Reminders**: Events > 12 (email contacts get Email, phone contacts get SMS).
7. **Certificate**: Volunteers > 11, Sara.
   **Preferences**: Volunteers > 3 edit Sara, type `Fundraising events` at "Preferences" > 14 search `events`
   (finds her by preference) > 7 assign her manually.
8. **Impact**: Beneficiaries > 8 twice for "Food Support" > 9 report (count and average).
9. **Proxy + admin pages**: 8 > 2 create `staff1` (STAFF) > 9 logout > log in as staff1 > 8 (Access denied).
   Log in as admin again > 8 > 3 try to make yourself STAFF (refused).
10. **Adapter**: show `Main` (`ConsoleIO.setInput(new ScannerInputAdapter(...))`) and run the scripted console
    demo from section 1; at the end of the file the adapter returns null and the program exits cleanly.
11. **Persistence**: exit, start again, log in: states, tickets, accounts and assessments are still there.

### Volunteer preferences

Each volunteer has optional **preferences**: the kind of work they would like (for example `Events, Outreach`).
They are asked when adding a volunteer (Enter = none) and when editing (Enter = keep, `-` = remove), shown in the
volunteer list (`-` when empty), saved in the data file, and searched by **Volunteers > 14** together with skills
(qualifications) and availability. Staff then assign the chosen volunteer manually with **Volunteers > 7**;
there is no automatic matching. Older data files without preferences load with empty preferences.

## 5. Differences from the final UML

- `AbstractMenuController` also has two empty hooks, `onOpen()` and `onClose()`. They are used for the "opened menu"
  log line, for clearing the undo history when leaving Donations, and for the proxy check when opening the admin panel.
- The state classes are in package `model` (see above) so the `~` methods really are package-private.
- `Event.restoreState()` and `Event.restoreRegistration()` exist for loading the file only.
- `EventManager.findByTicket()`, `startEvent()`/`completeEvent()` notify observers (`EVENT_STARTED`, `EVENT_COMPLETED`).
- `UserManager` also has `setFirstAdminSetupAllowed()` and `countActiveAdmins()`. `UserAccount` and `Role` are in `model`.
- `JsonDatabase.load()` can also return `RECOVERED` (see section 6), and `save()` keeps a `.bak` copy.
- `VolunteerManager` has `updateTask()`, `deleteTask()` and `findBySkillOrAvailability()` (not drawn; helpers).
  The search also matches preferences.
- `Volunteer` has the attribute `preferences : String` with `getPreferences()`/`setPreferences()` (not drawn), and
  `VolunteerManager.addVolunteer()`/`updateVolunteer()` have an extra version that takes preferences.
- `ConsoleIO` has `readPassword()`, `isReadingPassword()` and `disableTerminalMasking()` so the window can hide passwords.

## 6. Damaged data file (SRS FR-DB-06)

Every save first copies the current file to `hopelink_data.json.bak`, so the `.bak` is always the last good
version before the latest save. When `hopelink_data.json` cannot be read:

1. It is renamed to `hopelink_data.json.corrupt-<date-time>` (never deleted).
2. If the `.bak` can be read, it is loaded instead, **with its user accounts**. Nobody can create a new admin.
   The data of the very last save may be missing.
3. If there is no usable `.bak`, HopeLink starts as a **new installation with sample data**, as the SRS says,
   and asks for a new admin. None of the old records or accounts is loaded, so the new admin cannot see or
   change them (the same as deleting the file). Rename the `.corrupt-...` file back to get them.

A readable Phase 2 file that has no accounts never allows a new admin.

## 7. Known limits

- Messages are simulated (printed as `[EMAIL (simulated)]` etc.). Nothing is really sent.
- Passwords are hidden in a real terminal and in the window. With input piped from a file they are read as plain lines.
- Undo has one level and works only inside the Donations menu.
- Resource distributions and impact assessments can be added, viewed and deleted but not edited (they are records;
  delete and add again to correct one).
- Attendance can be marked only after the event is started (State rule); input scripts that skip this step are refused.
- One user at a time; the JSON file is not encrypted (only passwords are hashed).

## 8. Final test results (December 24, 2026)

| Check | Result |
|---|---|
| Compile, Java 8 rules (`--release 8 -Xlint:all`) | no code warnings |
| `DonationCommandTest` (Command, Facade, receipts, saving) | 33 passed, 0 failed |
| `Phase2Test test\phase1_sample_data.json` (Iterator, State, tickets, Adapter, Proxy, accounts, certificates, impact, tasks, search, volunteer preferences, saving, Phase 1 file, damaged files) | 106 passed, 0 failed |
| `GuiTest` run 1: full demo in the window | passed: 6 of 6 password prompts hidden, no password in the window, no input errors |
| `GuiTest` run 2: every menu option as STAFF (including preferences), every admin option as ADMIN | passed: same checks; STAFF refused at the admin panel |
| Console full demo, then restart | exit 0; states, tickets, accounts and assessments still there |
| Volunteer preferences, then restart | added, edited, searched; still there after a restart |
| Included demo `hopelink_data.json` (copy) | loads; `admin` and `staff_test` log in; after saving, every record is unchanged except an empty `preferences` field on each volunteer |
| Fresh clone (compile and every command above) | all pass |
| Damaged file with a good `.bak` / without one | recovered with accounts / new installation with sample data |
