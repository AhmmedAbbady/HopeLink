# HopeLink — Non-Profit Organization Management System (Phase 1)

Java console application · standard library only · data kept in ArrayList / HashMap while running and saved to a **JSON file database** (`hopelink_data.json`).
Entry points: `Main.main(String[])` (console) and `GuiMain.main(String[])` (Swing window). Compiles on Java 8 and later.

Swing is used **only** in `src/GuiMain.java`, an optional launcher that runs the unchanged console application inside a window. No other class imports Swing, JavaFX or AWT.

---

## 1. Class Diagram

- Source: `HopeLink.puml` (PlantUML, titled "HopeLink")
- Rendered: `HopeLink.png`

The diagram covers the whole system (model, managers, patterns, controllers, views, util, Main) with only the important fields and methods. Pattern roles are shown as stereotypes (`<<Strategy>>`, `<<Subject>>`, `<<Decorator>>`, `<<Factory>>`, `<<Singleton>>`) and the controller/view packages are labelled as the MVC layers.

### Classes participating in each pattern

| Pattern | Participants |
|---|---|
| **Strategy** | `CommunicationStrategy` (strategy interface) · `EmailStrategy`, `SMSStrategy`, `SocialMediaStrategy` (concrete strategies) · `CommunicationContext` (context) · client: `CommunicationController` |
| **Observer** | `Observer`, `Subject` (interfaces) · `EventManager`, `DonationManager` (concrete subjects) · `LoggerObserver`, `EmailNotifierObserver` (concrete observers) · wired in `Main` |
| **Decorator** | `Receipt` (component) · `BasicReceipt` (concrete component) · `ReceiptDecorator` (abstract decorator) · `TaxDeductionDecorator`, `ThankYouMessageDecorator`, `OrganizationHeaderDecorator` (concrete decorators) · client: `ReceiptController` |
| **Factory** | `DonationFactory` → `OnlineDonation` / `CheckDonation` / `InKindDonation` (products of `Donation`) · `NotificationFactory` → `EmailNotification` / `SMSNotification` / `SocialMediaNotification` (products of `Notification`) · clients: `DonationController`, `ReceiptController`, the three strategies, `EmailNotifierObserver` |
| **Singleton** | `SystemLogger` (private constructor, `static getInstance()`, `log()`) · used by every controller, `LoggerObserver`, `EmailNotifierObserver`, `Main` · **`JsonDatabase`** (private constructor, `static getInstance()`, `load()`, `save()`) · used by `Main`, the five data controllers and `LogController` |
| **MVC** | **Model:** `model.*` domain classes + `model.managers.*` · **View:** `view.*` (`MainMenuView`, `DonationView`, `ReceiptView`, `VolunteerView`, `EventView`, `BeneficiaryView`, `CommunicationView`, `LogView`, `ConsoleIO`) · **Controller:** `controller.*` (`DonationController`, `ReceiptController`, `VolunteerController`, `EventController`, `BeneficiaryController`, `CommunicationController`, `LogController`) |

---

## 2. CRUD Lookup Table — Donations module

| User Function | Donor | Donation | Receipt | Notification |
|---|:-:|:-:|:-:|:-:|
| Add new donor | C | | | |
| View donor list | R | | | |
| Edit donor info | U | | | |
| Delete donor | D | R | | |
| Record donation | R | C | | C |
| View donations | R | R | | |
| Edit donation | | U | | C |
| Delete donation | | D | D | C |
| Donor giving history | R | R | | |
| Generate receipt | R | R | C | |
| View receipt | | R | R | |
| Send receipt email | R | R | R | C |

C = Create, R = Read, U = Update, D = Delete.
Notes: "Delete donor" reads donations to block deleting a donor who still has donation records. Record / edit / delete donation create a Notification because `DonationManager` notifies `EmailNotifierObserver`, which builds an `EmailNotification` through `NotificationFactory`. Deleting a donation also deletes its stored receipt.

The same table is implemented in `util/LookupTable.java` (`render()` / `print()`) and shown at **Main → 7 System Log → 3**.

---

## 3. Source files

```
src/
├── Main.java
├── GuiMain.java      (optional Swing launcher)
├── model/            Person, Donor, Volunteer, Beneficiary,
│                     Donation, OnlineDonation, CheckDonation, InKindDonation,
│                     Event, Registration, VolunteerTask, VolunteerAssignment, ResourceDistribution,
│                     Receipt, BasicReceipt, ReceiptDecorator, TaxDeductionDecorator,
│                     ThankYouMessageDecorator, OrganizationHeaderDecorator,
│                     Notification, EmailNotification, SMSNotification, SocialMediaNotification
├── model/managers/   DonationManager, VolunteerManager, EventManager, BeneficiaryManager
├── patterns/strategy/   CommunicationStrategy, EmailStrategy, SMSStrategy, SocialMediaStrategy, CommunicationContext
├── patterns/observer/   Observer, Subject, EmailNotifierObserver, LoggerObserver
├── patterns/factory/    DonationFactory, NotificationFactory
├── patterns/singleton/  SystemLogger
├── database/         JsonDatabase (Singleton), Json (JSON reader/writer)
├── controller/       DonationController, VolunteerController, EventController, BeneficiaryController,
│                     CommunicationController, ReceiptController, LogController*
├── view/             MainMenuView, DonationView, VolunteerView, EventView, BeneficiaryView,
│                     CommunicationView, ReceiptView, LogView, ConsoleIO*
└── util/             LookupTable
```
\* Two small additions beyond the required list: `LogController` keeps the System Log menu inside MVC (instead of putting menu logic in `Main`), and `ConsoleIO` holds the single shared `Scanner` plus input-format validation used by all views.

---

## 4. How each pattern is wired in, and where it appears in the menu

### Strategy — Main → 6 Communication
`CommunicationController.selectStrategy()` instantiates `EmailStrategy`, `SMSStrategy` or `SocialMediaStrategy` from the menu choice (1/2/3) and calls `CommunicationContext.setStrategy()`. Sending always goes through `context.send(recipient, message)`, so the controller never knows which channel it is using. Each strategy also validates its own recipient format (email / phone / `@handle`) and knows which contact field of a `Person` to use, which powers the group broadcast (option 3). Every send is logged to the System Log.

### Observer — Main → 4 Events (and Main → 1 Donations)
`EventManager` and `DonationManager` implement `Subject`. In `Main`, a `LoggerObserver` and an `EmailNotifierObserver` are registered on both. Creating, updating or deleting an event, registering an attendee, or marking attendance calls `notifyObservers(...)`; recording, editing or deleting a donation does the same. Each observer immediately prints a `>> [LoggerObserver] ...` / `>> [EmailNotifierObserver] ...` line on the console and writes to `SystemLogger`, so the entries are visible both live and under System Log.

### Decorator — Main → 2 Receipts → 1
`ReceiptController.generateReceipt()` asks for a donation, then shows a toggle menu: 1 Tax deduction, 2 Thank-you, 3 Organization header (with a live cost preview). On "4 Generate" it wraps `new BasicReceipt(donation)` in each selected decorator and prints `getDescription()` and `getCost()`. Base processing cost is $1.00; decorators add $2.00, $0.50 and $0.75. The receipt is stored in `DonationManager`, and option 4 emails it.

### Factory — Main → 1 Donations → 5, and every notification
`DonationController.recordDonation()` maps the menu choice (1 Online / 2 Check / 3 In-kind) to a type code and calls `DonationFactory.createDonation(...)`, which is the only code that runs `new OnlineDonation/CheckDonation/InKindDonation`. The created class name is printed and logged. `NotificationFactory.createNotification(channel, ...)` is used by all three strategies, by `EmailNotifierObserver`, and by "Send receipt email".

### Singleton — Main → 7 System Log
`SystemLogger` has a private constructor and a synchronized `getInstance()`. Every controller holds `SystemLogger.getInstance()` and logs each action; the observers log too. The main menu shows the live entry count, and System Log options 1 / 2 read fresh from the logger each time (full log, last 10).

`JsonDatabase` is the second Singleton: private constructor, synchronized `getInstance()`, one object for the whole app. `Main` attaches the four managers to it once and calls `load()`. After every action in the Donations, Receipts, Volunteers, Events and Beneficiaries menus, the controller calls `JsonDatabase.getInstance().save()`, so every controller writes to the same file through the same object. **System Log → 4** shows the database status (file path, size, last save, record counts) and saves immediately.

### MVC — whole application
- Model: domain objects and managers. No console I/O.
- View: print menus, read input through `ConsoleIO` (Scanner), format output. Views only check input *format* (is it a number, a date, an email); they make no decisions.
- Controller: one per module. Each runs its menu loop, asks its view for input, applies business rules (does the donor exist, can this be deleted, is the volunteer already assigned), calls the managers, and sends results back to the view.
- `Main` builds the models, views and controllers and runs the top-level menu.

---

## 5. How to run

From the project folder (the one containing `src/`):

```bash
# compile
mkdir -p out
javac -d out $(find src -name "*.java")        # macOS / Linux
# Windows (PowerShell):  javac -d out (Get-ChildItem -Recurse src -Filter *.java).FullName

# run - console version
java -cp out Main

# run - Swing window version
java -cp out GuiMain
```

**Swing window (`GuiMain`).** Opens a window titled "HopeLink" that shows the same menus and output as the console. Type into the **Input** box and press Enter or click **Send**. The **Quick** buttons send `0`–`10`, `y`, `n`, or an empty Enter (keeps the current value on edit screens, or uses today's date). **Clear screen** empties the display. How it works: `GuiMain` redirects `System.out`/`System.err` into a `JTextArea` and feeds `System.in` from the text field, then calls `Main.main()` on a background thread. MVC, the patterns and all other classes are untouched.

In an IDE, set `GuiMain` (or `Main`) as the main class.

To replay the full demo automatically: `cd out && java Main < ../demo_input.txt`.
(When input is piped, typed values are not echoed, so prompts and outputs run together on one line. Run interactively for a clean view.)

Sample data is loaded **only on the first run** (when `hopelink_data.json` doesn't exist yet): donors #1 Amina Hassan, #2 Omar Khaled; donations #1 (online), #2 (check), #3 (in-kind); volunteers #1 Sara, #2 Youssef; event #1 Winter Clothes Drive with one registration; task #1 with an assignment; beneficiaries #1 Mona (no email), #2 Karim; distribution #1.

---

## 5b. JSON database

| | |
|---|---|
| **File** | `hopelink_data.json`, created in the folder you start the program from (for `java -cp out Main` run in the project folder, that's the project folder). Use another file with `java -Dhopelink.db=path/to/file.json -cp out Main`. |
| **What is saved** | Donors, donations (all three types), receipts (which decorators were switched on), events with registrations and attendance, volunteers, tasks, assignments and hours, beneficiaries, resource distributions, and the next-ID counters, so deleted IDs are never reused. |
| **Not saved** | The System Log and the Communication history; they belong to one session. |
| **When it saves** | Automatically after every action in the five data menus, on exit, and on demand under System Log → 4. It writes to a temporary file first and then replaces the real one, so a crash mid-save can't leave a half-written file. |
| **When it loads** | On start-up. If the file exists, its data is used. If not, the sample data is loaded and saved. |
| **Broken file** | If the file can't be read, it's renamed `hopelink_data.json.corrupt-<date-time>` (not deleted) and the app starts with sample data. Records that point to something missing (for example, a donation whose donor is gone) are skipped with a warning. |
| **Reset to sample data** | Close the program and delete `hopelink_data.json`. |
| **How** | `database/Json.java` is a small JSON reader/writer written for this project (Java has no built-in JSON library, and the brief allows the standard library only). Donations are rebuilt through `DonationFactory` and receipts are rebuilt as decorator chains, so loading uses the same patterns as the menus. Loading does not trigger the observers. |

Example of the file:
```json
{
  "app": "HopeLink",
  "formatVersion": 1,
  "nextIds": { "donor": 4, "donation": 6, ... },
  "donors": [ { "id": 1, "name": "Amina Hassan", "email": "amina.hassan@mail.com", "phone": "+201001112233", "address": "5 Nile St, Cairo" } ],
  "donations": [ { "id": 1, "donorId": 1, "amount": 250, "date": "2026-10-05", "type": "ONLINE", "paymentPlatform": "PayPal", "transactionRef": "TX-88341" } ],
  "receipts": [ { "donationId": 4, "taxDeduction": true, "thankYouMessage": true, "organizationHeader": true } ],
  "events": [ { "id": 1, "name": "Winter Clothes Drive", ..., "registrations": [ ... ] } ],
  ...
}
```

---

## 6. Demo script (numbered menu choices)

Each step is the sequence of menu numbers / values to type. `⏎` = press Enter (keep current value, or use today's date).

| # | Graded item | Input sequence | What you see |
|---|---|---|---|
| 1 | Client req 1 — Donor CRUD (create) | `1` → `1` → `Nour Salem` → `nour@` (rejected) → `nour.salem@mail.com` → `+201007654321` → `9 Zamalek Rd, Cairo` | Validation error, then "Donor #3 added" |
| 2 | Donor CRUD (read) | `2` | Donor list incl. #3 |
| 3 | Donor CRUD (update) | `3` → `3` → `⏎` `⏎` `+201007654322` `⏎` | "Donor #3 updated" |
| 4 | Client req 2 + **Factory** + **Observer** | `5` → `3` → `1` (Online) → `abc` (rejected) → `500` → `⏎` → `Visa` → `TX-90001` | `>> [LoggerObserver]` and `>> [EmailNotifierObserver]` lines, then "OnlineDonation #4 recorded" |
| 5 | Factory (different subclass) | `5` → `3` → `3` (In-kind) → `120` → `2026-11-01` → `20 school bags` → `New` | "InKindDonation #5 recorded" |
| 6 | Donation read / update / delete | `6`; `7` → `5` → `150` → `⏎`; `8` → `5` → `y` | Observers fire on update and delete |
| 7 | Donor delete rule + history | `4` → `3` (blocked: has donation); `9` → `3`; then `0` | Business-rule error; giving history total |
| 8 | Client req 3 — **Decorator** | `2` → `1` → `4` → `1` → `2` → `3` → `4` | Cost preview goes $1.00 → $3.00 → $3.50 → $4.25; full receipt with header, tax and thank-you sections |
| 9 | Receipt view + email (Factory) | `2`; `3` → `4`; `4` → `4`; then `0` | Receipt list; receipt text; `[EMAIL] To: nour.salem@mail.com ...` |
| 10 | Client req 4 — Volunteer CRUD | `3` → `1` → `Hana Ali` → `hana.ali@mail.com` → `+201113334455` → `Photography` → `Fridays`; `2`; `3` → `3` → `⏎ ⏎ ⏎` → `Photography, Social media` → `⏎` | Volunteer #3 added and updated |
| 11 | Client req 5 — Assign with hours | `5` → `Event photography` → `Photograph the charity drive` → `1`; `7` → `3` → `2` → `30` (rejected) → `5` → `⏎`; `7` → `3` → `2` (duplicate blocked); `8`; `9` → `2` → `6`; `4` → `2` → `y`; `0` | Task #2 linked to event #1; assignment recorded; hours totals per volunteer |
| 12 | Client req 6 + 11 — Event CRUD + **Observer** | `4` → `1` → `Charity Gala Dinner` → `2026-12-20` → `Nile Ritz Hall` → `1`; `2`; `3` → `2` → `⏎` → `2026-12-21` → `⏎` → `n` | `EVENT_CREATED` and `EVENT_UPDATED` observer lines |
| 13 | Client req 7 — Registration + attendance | `5` → `2` → `Ahmed Nabil` → `ahmed.n@mail.com`; `5` → `2` → `Dina Farouk` → `+201234567890`; `7` → `2` → `2` → `y`; `6` → `2`; `8`; `0` | Observer lines for each registration / attendance; report shows 2 registered, 1 attended, 50% |
| 14 | Client req 8 — Beneficiary CRUD | `5` → `1` → `Hassan Omar` → `+201066677788` → `⏎` → `Medicine`; `2`; `3` → `3` → `⏎ ⏎` → `hassan.o@mail.com` → `Medicine, Food`; `4` → `2` → `y` | Beneficiary created, updated, #2 deleted |
| 15 | Client req 9 — Resource distribution | `5` → `3` → `Medicine kit` → `1` → `⏎`; `6`; `0` | Distribution list with totals per resource |
| 16 | Client req 10 — **Strategy** | `6` → `2` → `1` (Email) → `bad-address` (rejected) → `amina.hassan@mail.com` → message; `1` → `2` (SMS); `2` → `+201001112233` → message; `1` → `3` (Social); `2` → `@hopelink_fan` → message | Same "send" action produces `[EMAIL]`, `[SMS]` and `[SOCIAL]` output |
| 17 | Strategy broadcast | `3` → `1` (donors) → message; `1` → `1` (Email); `3` → `3` (beneficiaries) → message; `4`; `0` | Mona is skipped under Email (no address); history list |
| 18 | Client req 12 — **Singleton** log + **Lookup table** | `7` → `2`; `3`; `1`; `0` | Last 10 entries; CRUD lookup table; full log with DONATION, FACTORY, OBSERVER, RECEIPT, STRATEGY, COMMUNICATION... entries |
| 19 | Exit | `0` | Goodbye (data saved) |
| 20 | **JSON database** persistence | Start the program again → `7` → `4` | Welcome line says "Data loaded from …"; status lists the saved records. Donor #3 Nour, the decorated receipt, event #2 and its attendance are all still there. |

`demo_input.txt` contains steps 1–19, and `demo_output.txt` is a captured run of it.
**Delete `hopelink_data.json` before the demo** so it starts from the sample data and the IDs match the table.
