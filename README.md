# HopeLink - Phase 2

Non-profit organization management system (CSE336 Software Design Patterns, Dr. Raghda Essam).
Java 8 or later, standard library only. Console application, plus an optional window (`GuiMain`).

The Phase 1 project in `..\..\HopeLink` was not changed. This folder is the Phase 2 version.

## 1. Run it

Open a terminal **in this folder** (the one with `src`). Java (JDK) must be installed: `javac -version` must work.

```
javac -encoding UTF-8 -d out -sourcepath src src\Main.java src\GuiMain.java
java -cp out Main          (console)
java -cp out GuiMain       (window)
```

Run `javac` again whenever the code changes.

**First run.** The program asks you to create the **admin** account (username 3-20 letters/digits/`_`/`.`,
password at least 6 characters). No password is written in the code. The account you create is saved as a hash.

- With the `hopelink_data.json` in this folder (your Phase 1 data), all your records are kept. Events get a state and
  registrations get ticket codes.
- With no data file, sample data is created. It is saved after the admin account is created.

**Tests** (after compiling `src`):

```
javac -encoding UTF-8 -d out -cp out test\DonationCommandTest.java test\Phase2Test.java test\GuiTest.java
java -cp out DonationCommandTest
java -cp out Phase2Test hopelink_data.json
```

The tests write to a temporary folder. `hopelink_data.json` is only copied, never changed.

**Window test** (opens the HopeLink window and types into it by itself; do not touch it while it runs).
Run both lines one after the other; `guitest.json` must not exist before the first line:

```
java -Dhopelink.db=guitest.json -cp out GuiTest demo_phase2_input.txt gui_run1.txt admin123 staff123
java -Dhopelink.db=guitest.json -cp out GuiTest test\gui_all_options.txt gui_run2.txt admin123 staff123 pass123 newpass1
```

The first line runs the full demo; the second uses every menu option as STAFF, then every admin option as
ADMIN. Each prints `GUI TEST PASSED` when all password prompts were hidden, no password appears in the
window, and there was no input error. Delete `guitest.json*` and `gui_run*.txt` afterwards.

**Full demo:** `java -cp out Main < demo_phase2_input.txt`, run in a folder **without** a data file, because the
script starts with first-time setup (admin / admin123).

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
| Volunteers, skills, availability | `VolunteerController` | 3 > 1-4 |
| Tasks (create, view, edit, delete), assignments, hours | `VolunteerManager` | 3 > 5-10, 12, 13 |
| Match volunteers by skills or availability | `VolunteerManager.findBySkillOrAvailability()` | 3 > 14 |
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

## 4. Demo for the discussion (start from no data file, log in as admin)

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
8. **Impact**: Beneficiaries > 8 twice for "Food Support" > 9 report (count and average).
9. **Proxy + admin pages**: 8 > 2 create `staff1` (STAFF) > 9 logout > log in as staff1 > 8 (Access denied).
   Log in as admin again > 8 > 3 try to make yourself STAFF (refused).
10. **Adapter**: show `Main` (`ConsoleIO.setInput(new ScannerInputAdapter(...))`) and run with
    `< demo_phase2_input.txt`; at the end of the file the adapter returns null and the program exits cleanly.
11. **Persistence**: exit, start again, log in: states, tickets, accounts and assessments are still there.

## 5. Differences from the final UML

- `AbstractMenuController` also has two empty hooks, `onOpen()` and `onClose()`. They are used for the "opened menu"
  log line, for clearing the undo history when leaving Donations, and for the proxy check when opening the admin panel.
- The state classes are in package `model` (see above) so the `~` methods really are package-private.
- `Event.restoreState()` and `Event.restoreRegistration()` exist for loading the file only.
- `EventManager.findByTicket()`, `startEvent()`/`completeEvent()` notify observers (`EVENT_STARTED`, `EVENT_COMPLETED`).
- `UserManager` also has `setFirstAdminSetupAllowed()` and `countActiveAdmins()`. `UserAccount` and `Role` are in `model`.
- `JsonDatabase.load()` can also return `RECOVERED` (see section 6), and `save()` keeps a `.bak` copy.
- `VolunteerManager` has `updateTask()`, `deleteTask()` and `findBySkillOrAvailability()` (not drawn; helpers).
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
- The old Phase 1 demo script marks attendance without starting the event, so that step is now refused (State rule).
- One user at a time; the JSON file is not encrypted (only passwords are hashed).

## 8. Final test results (December 22, 2026)

| Check | Result |
|---|---|
| Compile, Java 8 rules (`--release 8 -Xlint:all`) | no code warnings |
| `DonationCommandTest` (Command, Facade, receipts, saving) | 33 passed, 0 failed |
| `Phase2Test` (Iterator, State, tickets, Adapter, Proxy, accounts, certificates, impact, tasks, search, saving, Phase 1 file, damaged files) | 96 passed, 0 failed |
| `GuiTest` run 1: full demo in the window | passed: 6 of 6 password prompts hidden, no password in the window, no input errors |
| `GuiTest` run 2: every menu option as STAFF, every admin option as ADMIN | passed: same checks; STAFF refused at the admin panel |
| Console full demo, then restart | exit 0, states, tickets, accounts and assessments still there |
| Phase 1 demo script (with a login added) | saved data the same as Phase 1, except attendance marked without starting the event (refused by State) |
| Your Phase 1 `hopelink_data.json` | every Phase 1 record unchanged; event states, ticket codes and the admin account added |
| Damaged file with a good `.bak` / without one | recovered with accounts / new installation with sample data |
