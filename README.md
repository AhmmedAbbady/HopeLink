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
javac -encoding UTF-8 -d out -cp out test\DonationCommandTest.java test\Phase2Test.java
java -cp out DonationCommandTest
java -cp out Phase2Test hopelink_data.json
```

The tests write to a temporary folder. `hopelink_data.json` is only copied, never changed.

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
| Tasks, assignments, hours | `VolunteerManager` | 3 > 5-10 |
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

Rules: a donor with donations, or a beneficiary with distributions or assessments, cannot be deleted.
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

## 6. Known limits

- Messages are simulated (printed as `[EMAIL (simulated)]` etc.). Nothing is really sent.
- In a real terminal the password is hidden. In the window (`GuiMain`) and with piped input it is visible,
  because they read normal lines.
- After a damaged data file HopeLink stops without saving. Rename the `.corrupt-...` backup back to
  `hopelink_data.json` to recover. (Phase 1 continued with sample data; Phase 2 stops, so nobody can take over as admin.)
- Undo has one level and works only inside the Donations menu.
- The old Phase 1 demo script marks attendance without starting the event, so that step is now refused (State rule).
- One user at a time; the JSON file is not encrypted (only passwords are hashed).
