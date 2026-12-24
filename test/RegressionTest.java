import controller.*;
import database.JsonDatabase;
import model.*;
import model.managers.*;
import patterns.adapter.ScannerInputAdapter;
import patterns.command.*;
import patterns.facade.DonationFacade;
import patterns.factory.DonationFactory;
import patterns.observer.Observer;
import patterns.proxy.AdminProxy;
import patterns.singleton.SystemLogger;
import view.*;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

/**
 * Regression tests for the final corrections. Plain Java, no libraries, temporary files only.
 *
 *   javac -encoding UTF-8 -d out -cp out test\RegressionTest.java
 *   java -cp out RegressionTest test\phase1_sample_data.json
 */
public class RegressionTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);
    private static int passed = 0;
    private static int failed = 0;
    private static Path folder;     // holds the data file; can be "broken" so that saving fails
    private static Path dbFile;
    private static Path phase1File;
    private static JsonDatabase db;
    private static DonationManager dm;
    private static VolunteerManager vm;
    private static EventManager em;
    private static BeneficiaryManager bm;
    private static UserManager um;

    public static void main(String[] args) throws Exception {
        phase1File = Paths.get(args[0]).toAbsolutePath();
        folder = Files.createTempDirectory("hopelink-reg").resolve("data");
        Files.createDirectories(folder);
        dbFile = folder.resolve("test.json");
        System.setProperty("hopelink.db", dbFile.toString());
        db = JsonDatabase.getInstance();
        ConsoleIO.disableTerminalMasking();   // passwords come from the test script, never from the terminal

        adminSecurityTests();
        missingFileTests();
        volunteerViewTests();
        donationValidationTests();
        donorFacadeTests();
        rollbackTests();
        unnecessarySaveTests();
        stateTests();

        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    // ------------------------------------------------------------------ 1. admin security
    private static void adminSecurityTests() throws Exception {
        String setup = "boss\nboss123\nboss123\n";

        // genuine first run and genuine Phase 1 upgrade still offer the setup
        Path dir = Files.createTempDirectory("hopelink-reg-main");
        Path fresh = dir.resolve("fresh.json");
        check("first run still creates the first admin", runMain(fresh, setup + "0\n").contains("Admin account 'boss' created"));
        check("... who can log in afterwards", runMain(fresh, "boss\nboss123\n0\n").contains("Welcome, boss"));

        Path old = dir.resolve("old.json");
        Path oldBak = dir.resolve("old.json.bak");
        Files.copy(phase1File, old);
        String out = runMain(old, setup);   // input ends at the main menu, like a closed terminal
        check("Phase 1 upgrade still creates the first admin", out.contains("Phase 1 data found") && out.contains("Admin account 'boss' created"));
        check("after the upgrade the .bak already has the admin", text(oldBak).contains("\"username\": \"boss\""));
        check("... and all Phase 1 records", text(oldBak).contains("Amina Hassan") && text(oldBak).contains("Laila Fathy")
                && text(oldBak).contains("40 winter blankets"));

        write(old, "{ damaged");
        out = runMain(old, "boss\nboss123\n0\n");
        check("damaged file after an upgrade: recovery asks for a login", out.contains("last good backup was loaded")
                && out.contains("Welcome, boss") && !out.contains("FIRST-TIME SETUP"));

        // a .bak without accounts (made by an older build) must not allow a new admin
        Path x = dir.resolve("x.json");
        Files.copy(phase1File, dir.resolve("x.json.bak"));
        write(x, "{ damaged");
        out = runMain(x, "intruder\nintruder1\nintruder1\n0\n");
        check("recovery from a .bak without accounts never offers the setup", !out.contains("FIRST-TIME SETUP")
                && !out.contains("Admin account 'intruder'"));
        check("... and changes neither the .bak nor the damaged file", text(dir.resolve("x.json.bak")).equals(text(phase1File))
                && !Files.exists(x));

        // damaged file without any backup = new installation (SRS rule, unchanged)
        Path y = dir.resolve("y.json");
        write(y, "{ damaged");
        check("damaged file without a backup still starts a new installation",
                runMain(y, setup + "0\n").contains("Admin account 'boss' created"));

        // same rules at class level
        fresh();
        Files.copy(phase1File, dbFile, StandardCopyOption.REPLACE_EXISTING);
        db.load();
        check("Phase 1 main file is legacy", db.loadedLegacyFile());
        Files.copy(phase1File, db.backupFile(), StandardCopyOption.REPLACE_EXISTING);
        write(dbFile, "{ damaged");
        fresh();
        check("Phase 1 backup is RECOVERED but not legacy", db.load() == JsonDatabase.LoadResult.RECOVERED && !db.loadedLegacyFile());
        Files.deleteIfExists(db.backupFile());
        Files.deleteIfExists(dbFile);
    }

    // ------------------------------------------------------------------ missing data file
    private static void missingFileTests() throws Exception {
        String setup = "boss\nboss123\nboss123\n";
        String intruder = "intruder\nintruder1\nintruder1\n0\n";
        Path dir = Files.createTempDirectory("hopelink-reg-missing");
        Path data = dir.resolve("a.json");
        Path bak = dir.resolve("a.json.bak");
        runMain(data, setup + "1\n1\nZeinab\nz@mail.com\n+201001112233\nCairo\n1\nNadia\nn@mail.com\n+201001112244\nCairo\n0\n0\n");
        String backup = text(bak);
        Files.delete(data);

        String out = runMain(data, "boss\nwrong\nboss\nwrong\nboss\nwrong\n");
        check("missing file with a good backup: no setup, and a wrong password is refused", !out.contains("FIRST-TIME SETUP")
                && !out.contains("Welcome,") && !Files.exists(data) && text(bak).equals(backup));
        out = runMain(data, "boss\nboss123\n1\n2\n0\n0\n");
        check("missing file with a good backup: the backup is loaded and the old login works", out.contains("was not found")
                && out.contains("last good backup was loaded") && out.contains("Welcome, boss") && out.contains("Zeinab")
                && !out.contains("sample data"));
        check("... and the data file exists again, with the backup untouched", text(data).contains("Zeinab")
                && text(data).contains("\"username\": \"boss\"") && text(bak).equals(backup));
        check("... so the next start is a normal one", runMain(data, "boss\nboss123\n0\n").contains("Data loaded from"));

        String[] badBackups = {"{ damaged", "", text(phase1File),
                "{\"app\":\"HopeLink\",\"formatVersion\":2,\"donors\":[],\"users\":[]}"};
        String[] names = {"damaged", "empty", "Phase 1", "account-free Phase 2"};
        for (int i = 0; i < badBackups.length; i++) {
            for (boolean mainDamaged : new boolean[]{false, true}) {
                Path file = dir.resolve("b" + i + mainDamaged + ".json");
                Path fileBak = dir.resolve(file.getFileName() + ".bak");
                write(fileBak, badBackups[i]);
                if (mainDamaged) write(file, "{ damaged");
                String first = runMain(file, intruder);
                String second = runMain(file, intruder);   // trying again must not help
                check((mainDamaged ? "damaged" : "missing") + " file with a " + names[i] + " backup: nobody can create an admin",
                        !first.contains("FIRST-TIME SETUP") && !second.contains("FIRST-TIME SETUP")
                        && !first.contains("Admin account 'intruder'") && !second.contains("Admin account 'intruder'")
                        && !Files.exists(file) && text(fileBak).equals(badBackups[i]));
            }
        }
        check("no file and no backup: first-run setup still works",
                runMain(dir.resolve("new.json"), setup + "0\n").contains("Admin account 'boss' created"));

        fresh();
        check("class level: no file and no backup is NO_FILE", db.load() == JsonDatabase.LoadResult.NO_FILE);
        write(db.backupFile(), "{ damaged");
        check("class level: no file and a damaged backup is CORRUPT", db.load() == JsonDatabase.LoadResult.CORRUPT && !um.hasAccounts());
        Files.delete(db.backupFile());
    }

    // ------------------------------------------------------------------ 2. State heading
    private static void volunteerViewTests() throws Exception {
        fresh();
        Event e = em.createEvent("Gala", DAY, "Cairo", "Fundraiser");
        String volunteers = printed(() -> new VolunteerView().displayEvents(em.getAllEvents()));
        String events = printed(() -> new EventView().displayEvents(em.getAllEvents()));
        String[] lines = volunteers.split("\\R");
        String heading = "";
        String row = "";
        for (String line : lines) {
            if (line.startsWith("ID")) heading = line;
            if (line.startsWith("#")) row = line;
        }
        check("volunteer menu event list has a State heading", heading.contains("State"));
        check("State and Stats headings are above their columns", heading.indexOf("State") == row.indexOf(e.getStateName())
                && heading.indexOf("Stats") == row.indexOf("regs:"));
        check("same event list in the Events and Volunteers menus", volunteers.equals(events));
    }

    // ------------------------------------------------------------------ 3. donation amount and date
    private static void donationValidationTests() {
        fresh();
        Donor donor = dm.addDonor("Amina", "amina@mail.com", "+201001112233", "Cairo");
        double[] bad = {0, -5000, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        String[] types = {DonationFactory.ONLINE, DonationFactory.CHECK, DonationFactory.IN_KIND};

        boolean created = false;
        for (String type : types) {
            for (double amount : bad) created |= !refused(() -> DonationFactory.createDonation(type, 1, donor, amount, DAY, "a", "b"));
            created |= !refused(() -> DonationFactory.createDonation(type, 1, donor, 10, null, "a", "b"));
        }
        check("no donation type can be created with a bad amount or without a date", !created);

        Donation d = DonationFactory.createDonation(DonationFactory.ONLINE, dm.reserveDonationId(), donor, 500, DAY, "PayPal", "T");
        dm.addDonation(d);
        boolean changed = false;
        for (double amount : bad) changed |= !refused(() -> d.setAmount(amount));
        changed |= !refused(() -> d.setDate(null));
        check("setAmount() and setDate() refuse bad values", !changed);
        check("the manager refuses a missing date without changing the amount", refused(() -> dm.updateDonation(d, 900, null)));
        check("a refused change keeps the old amount and date", d.getAmount() == 500 && d.getDate().equals(DAY));

        DonationFacade facade = new DonationFacade(dm, db);
        check("the facade refuses bad values too", refused(() -> facade.updateDonation(d.getId(), Double.POSITIVE_INFINITY, DAY))
                && refused(() -> facade.updateDonation(d.getId(), 900, null)) && d.getAmount() == 500);
        d.setAmount(0.01);
        d.setDate(DAY.plusDays(1));
        check("valid values are still accepted", d.getAmount() == 0.01 && d.getDate().equals(DAY.plusDays(1)));
    }

    // ------------------------------------------------------------------ 4. donors through the Facade
    private static void donorFacadeTests() throws Exception {
        fresh();
        DonationFacade facade = new DonationFacade(dm, db);
        CommandInvoker invoker = new CommandInvoker();
        Donor amina = facade.addDonor("Amina", "amina@mail.com", "+201001112233", "Cairo");
        Donor omar = facade.addDonor("Omar", "omar@mail.com", "+201001112244", "Giza");
        Donor hana = facade.addDonor("Hana", "hana@mail.com", "+201001112255", "Cairo");
        check("facade adds donors and saves them", dm.getAllDonors().size() == 3 && text(dbFile).contains("Hana"));

        Donation d = facade.recordDonation("ONLINE", amina.getId(), 500, DAY, "PayPal", "T1");
        facade.generateReceipt(d.getId(), true, true, true);
        facade.updateDonor(amina.getId(), "Amina Ali", "ali@mail.com", "+201001112299", "Alex");
        check("facade edits the donor and saves", dm.findDonor(amina.getId()) == amina && text(dbFile).contains("Amina Ali"));
        String receipt = facade.getReceipt(d.getId()).getDescription();
        check("the decorated receipt follows the new name", receipt.contains("Dear Amina Ali") && receipt.contains("HOPELINK NON-PROFIT")
                && receipt.contains("Tax-deductible amount: $500.00") && facade.getReceipt(d.getId()).getCost() == 4.25);

        check("a donor with donations cannot be deleted", refused(() -> facade.deleteDonor(amina.getId())) && dm.findDonor(amina.getId()) == amina);
        check("unknown donors are refused", refused(() -> facade.deleteDonor(99)) && refused(() -> facade.updateDonor(99, "a", "b", "c", "d")));

        // failed saves: everything is put back
        String before = text(dbFile);
        breakSaving();
        check("add donor fails and is rolled back", refused(() -> facade.addDonor("New", "n@mail.com", "+201001112200", "Giza"))
                && dm.getAllDonors().size() == 3);
        check("edit donor fails and is rolled back", refused(() -> facade.updateDonor(amina.getId(), "Wrong", "w@mail.com", "1234567", "X"))
                && amina.getName().equals("Amina Ali") && amina.getEmail().equals("ali@mail.com")
                && amina.getPhone().equals("+201001112299") && amina.getAddress().equals("Alex"));
        check("... and the receipt still has the right name", facade.getReceipt(d.getId()).getDescription().equals(receipt));
        check("delete donor fails and is rolled back to the same place", refused(() -> facade.deleteDonor(omar.getId()))
                && dm.getAllDonors().get(1) == omar && dm.getAllDonors().size() == 3);
        repairSaving();
        check("the saved file was not touched", text(dbFile).equals(before));

        facade.deleteDonor(omar.getId());
        check("facade deletes a donor without donations and saves", dm.findDonor(omar.getId()) == null && !text(dbFile).contains("Omar"));

        // undo keeps working around donor changes
        invoker.setCommand(new DeleteDonationCommand(facade, d.getId()));
        invoker.execute();
        facade.updateDonor(amina.getId(), "Amina Nabil", "ali@mail.com", "+201001112299", "Alex");
        check("undo delete after a donor edit gives a receipt with the new name", invoker.undo() && dm.findDonation(d.getId()) == d
                && d.getDonor() == amina && facade.getReceipt(d.getId()).getDescription().contains("Dear Amina Nabil"));

        // the real menu
        DonationController menu = new DonationController(dm, facade, invoker, new DonationView());
        String out = printed(() -> { type("1", "Laila", "laila@mail.com", "+201001112266", "Cairo", "3", "5", "Laila F", "", "", "",
                "4", "1", "y", "4", "5", "n", "4", "5", "y", "0"); menu.run(); });
        check("Donations menu: add, edit, refuse, cancel and delete a donor", out.contains("Donor #5 (Laila) added")
                && out.contains("Donor #5 updated") && out.contains("Amina Nabil has 1 donation record(s)")
                && out.contains("Delete cancelled") && out.contains("Donor deleted") && dm.getAllDonors().size() == 2 && dm.findDonor(hana.getId()) == hana);
        breakSaving();
        out = printed(() -> { type("1", "Nour", "nour@mail.com", "+201001112277", "Cairo", "0"); menu.run(); });
        repairSaving();
        check("Donations menu: a failed save shows an error and no success message", out.contains("Nothing was changed")
                && !out.contains("[OK]") && dm.getAllDonors().size() == 2);
    }

    // ------------------------------------------------------------------ 5. failed saves are rolled back
    private static void rollbackTests() throws Exception {
        fresh();
        List<String> heard = new ArrayList<>();
        em.registerObserver((type, message) -> heard.add(type));
        dm.registerObserver((type, message) -> heard.add(type));
        DonationFacade facade = new DonationFacade(dm, db);
        CommandInvoker invoker = new CommandInvoker();
        Session session = new Session();
        um.setFirstAdminSetupAllowed(true);
        UserAccount boss = um.createFirstAdmin("boss", "boss123");
        session.setCurrentUser(boss);
        UserAccount staff = um.createAccount("staff1", "staff123", Role.STAFF);
        Donor amina = dm.addDonor("Amina \"A\" Hassan", "amina@mail.com", "+201001112233", "5 Nile St\\Cairo");
        Donation d = facade.recordDonation("CHECK", amina.getId(), 1234.56, DAY, "0045", "NBE");
        facade.generateReceipt(d.getId(), true, true, true);
        String receipt = facade.getReceipt(d.getId()).getDescription();
        Event gala = em.createEvent("Gala", DAY, "Cairo", "Fundraiser");
        Registration laila = em.registerAttendee(gala, "Laila", "laila@mail.com");
        Event fair = em.createEvent("Fair", DAY, "Giza", "Workshop");
        em.registerAttendee(fair, "Karim", "karim@mail.com");
        em.startEvent(fair.getId());
        Volunteer sara = vm.addVolunteer("Sara", "sara@mail.com", "+201112223344", "First aid", "Weekends", "Events");
        vm.addVolunteer("Omar", "omar@mail.com", "+201112223355", "Cooking", "Fridays");
        vm.assign(sara, vm.createTask("Sort", "Sort clothes", gala), 2.75, DAY);
        vm.createTask("Pack", "Pack boxes", null);
        Beneficiary mona = bm.addBeneficiary("Mona", "", "+201009998877", "Food");
        bm.addBeneficiary("Adel", "", "+201009998866", "Books");
        bm.recordDistribution(mona, "Food parcel", 2, DAY);
        bm.recordAssessment(mona, "Food Support", 4, "ok", DAY);
        check("setup is saved", db.save());

        // the snapshot itself loses nothing
        String all = data();
        db.rollback(db.snapshot());
        check("a snapshot restores every record, ID counter, state, ticket and receipt", data().equals(all)
                && facade.getReceipt(1).getDescription().equals(receipt) && facade.getReceipt(1).getCost() == 4.25);

        // every saving action of every menu that relies on afterAction()
        AbstractMenuController v = new VolunteerController(vm, em, new VolunteerView());
        rolledBack("add volunteer", v, "1", "New", "n@mail.com", "+201112223399", "Art", "Mondays", "");
        rolledBack("edit volunteer", v, "3", "1", "Wrong", "", "", "", "", "-");
        rolledBack("delete volunteer (with assignments)", v, "4", "1", "y");
        rolledBack("create task", v, "5", "T", "D", "0");
        rolledBack("assign volunteer", v, "7", "2", "1", "3", "");
        rolledBack("update hours", v, "9", "1", "9");
        rolledBack("remove assignment", v, "10", "1", "y");
        rolledBack("edit task", v, "12", "1", "Wrong", "", "y", "0");
        rolledBack("delete task", v, "13", "2", "y");
        AbstractMenuController e = new EventController(em, vm, new EventView());
        rolledBack("create event", e, "1", "New", "", "Alex", "1");
        rolledBack("update event", e, "3", "1", "Wrong", "", "", "n");
        rolledBack("delete event (its task stays linked)", e, "4", "1", "y");
        rolledBack("register attendee", e, "5", "1", "Hana", "hana@mail.com");
        rolledBack("mark attendance", e, "7", "2", "2", "y");
        rolledBack("start event", e, "9", "1");
        rolledBack("complete event", e, "10", "2", "y");
        rolledBack("check in by ticket", e, "11", em.findEvent(2).getRegistrations().get(0).getTicketCode());
        check("event state, ticket and task link are right after the rollbacks", "SCHEDULED".equals(em.findEvent(1).getStateName())
                && "ACTIVE".equals(em.findEvent(2).getStateName()) && em.findByTicket(laila.getTicketCode()) != null
                && vm.findTask(1).getEvent() == em.findEvent(1)
                && vm.getAllAssignments().get(0).getVolunteer() == vm.findVolunteer(1));
        AbstractMenuController b = new BeneficiaryController(bm, new BeneficiaryView());
        rolledBack("add beneficiary", b, "1", "New", "+201009998800", "", "Food");
        rolledBack("edit beneficiary", b, "3", "1", "Wrong", "", "", "");
        rolledBack("delete beneficiary", b, "4", "2", "y");
        rolledBack("record distribution", b, "5", "1", "Blanket", "3", "");
        rolledBack("delete distribution", b, "7", "1", "y");
        rolledBack("record assessment", b, "8", "1", "Food Support", "5", "", "");
        rolledBack("delete assessment", b, "10", "1", "y");

        // accounts and session
        AbstractMenuController a = new AdminController(new AdminProxy(um, session), session, new AdminView());
        rolledBack("create account", a, "2", "user2", "pass123", "pass123", "2");
        rolledBack("change role", a, "3", "2", "1", "y");
        rolledBack("disable account", a, "3", "2", "", "n");
        rolledBack("reset a password", a, "4", "1", "changed1", "changed1");
        rolledBack("delete account", a, "5", "2", "y");
        check("old passwords still work, unsaved ones do not", um.authenticate("boss", "boss123") == boss
                && um.authenticate("boss", "changed1") == null && um.authenticate("staff1", "staff123") != null);
        check("the session still points to the live account", session.getCurrentUser() == um.findById(boss.getId()) && session.isAdmin());
        um.createAccount("admin2", "admin123", Role.ADMIN);
        um.updateAccount(boss.getId(), Role.STAFF, true);
        check("... so a later role change takes effect in the session at once", !session.isAdmin());
        um.updateAccount(boss.getId(), Role.ADMIN, true);
        um.deleteAccount(um.findByUsername("admin2").getId());

        // when the save works: saved first, then alert, then [OK], then the ticket
        String[] fileWhenAlerted = new String[1];
        Observer reader = (type, message) -> {
            try {
                fileWhenAlerted[0] = text(dbFile);
                System.out.println(">> alert " + type);
            } catch (Exception ex) {
                fileWhenAlerted[0] = "";
            }
        };
        em.registerObserver(reader);
        String ok = printed(() -> { type("5", "1", "Huda", "huda@mail.com", "0"); e.run(); });
        check("the change is already in the file when observers are told", fileWhenAlerted[0].contains("Huda"));
        check("order after a good save: alert, [OK], ticket", ok.contains(">> alert EVENT_REGISTRATION")
                && ok.indexOf(">> alert") < ok.indexOf("[OK]") && ok.indexOf("[OK]") < ok.indexOf("HOPELINK EVENT TICKET"));
        heard.clear();
        printed(() -> { type("4", "1", "n", "10", "1", "y", "2", "0"); e.run(); });
        check("cancelled, refused and viewing actions send no alert", heard.isEmpty());
        em.removeObserver(reader);

        // observers: still registered once, not called by a rollback
        heard.clear();
        db.rollback(db.snapshot());
        check("a rollback calls no observer", heard.isEmpty());
        em.createEvent("Later", DAY, "Cairo", "Workshop");
        facade.updateDonation(1, 200, DAY);
        check("observers still hear later changes, once each", heard.toString().equals("[EVENT_CREATED, DONATION_UPDATED]"));
        check("the receipt still follows the donation after rollbacks", facade.getReceipt(1).getDescription().contains("Tax-deductible amount: $200.00"));

        // command history and undo in the Donations menu, with failed saves in between
        DonationController donations = new DonationController(dm, facade, invoker, new DonationView());
        Donation before = dm.findDonation(1);
        invoker.setCommand(new DeleteDonationCommand(facade, 1));
        invoker.execute();
        breakSaving();
        check("a failed donor change and a failed undo keep the command history", refused(() -> facade.addDonor("X", "x@mail.com", "1234567", "Y"))
                && refused(() -> invoker.undo()) && "delete donation #1".equals(invoker.describeLast()));
        repairSaving();
        check("undo then restores the same donation, donor and receipt", invoker.undo() && dm.findDonation(1) == before
                && before.getDonor() == dm.findDonor(amina.getId()) && facade.getReceipt(1).getDescription().contains("Dear Amina"));
        rolledBack("(a volunteer change between two donation actions)", v, "3", "1", "Wrong", "", "", "", "", "");
        String out = printed(() -> { type("5", "1", "1", "75", "", "Visa", "T9", "10", "y", "7", "1", "300", "", "10", "y", "0"); donations.run(); });
        check("record, edit and undo work after a rollback in another menu", out.contains("Undone: record donation #2")
                && out.contains("Undone: edit donation #1") && dm.getAllDonations().size() == 1 && dm.findDonation(1).getAmount() == 200
                && dm.findDonation(1).getDonor() == dm.findDonor(1));

        // an unsaved first admin (first save failed) is not lost by a later rollback
        fresh();
        um.setFirstAdminSetupAllowed(true);
        um.createFirstAdmin("only", "only123");
        AbstractMenuController v2 = new VolunteerController(vm, em, new VolunteerView());
        rolledBack("(first action after a failed first save)", v2, "1", "New", "n@mail.com", "+201112223399", "Art", "Mondays", "");
        check("the first admin stays, and is saved by the next good save", um.authenticate("only", "only123") != null && db.save()
                && text(dbFile).contains("only"));

        // reload from disk
        String saved = data();
        fresh();
        check("after a restart the data is the same", db.load() == JsonDatabase.LoadResult.LOADED && data().equals(saved));
    }

    /** Runs one menu action while saving is impossible; memory and file must stay exactly as they were. */
    private static void rolledBack(String action, AbstractMenuController menu, String... lines) throws Exception {
        String memory = data();
        String file = Files.exists(dbFile) ? text(dbFile) : "";
        List<String> script = new ArrayList<>(Arrays.asList(lines));
        script.add("0");
        List<String> alerts = new ArrayList<>();
        Observer listener = (type, message) -> alerts.add(type);
        em.registerObserver(listener);
        int logged = SystemLogger.getInstance().getCount();
        breakSaving();
        String out = printed(() -> { type(script.toArray(new String[0])); menu.run(); });
        repairSaving();
        em.removeObserver(listener);
        boolean quiet = !out.contains("[OK]") && !out.contains("HOPELINK EVENT TICKET") && alerts.isEmpty();
        for (String line : SystemLogger.getInstance().getRecent(SystemLogger.getInstance().getCount() - logged)) {
            quiet &= line.contains("Opened") || line.contains("Save FAILED") || line.contains("Unsaved change undone")
                    || line.contains("[PROXY");
        }
        check("failed save undone, without [OK], ticket, alert or log entry: " + action,
                quiet && out.contains("so the last action was undone") && data().equals(memory)
                && (Files.exists(dbFile) ? text(dbFile) : "").equals(file));
    }

    /** All data as text. */
    private static String data() { return db.snapshot(); }

    // ------------------------------------------------------------------ 6. no unnecessary saves
    private static void unnecessarySaveTests() throws Exception {
        fresh();
        DonationFacade facade = new DonationFacade(dm, db);
        CommandInvoker invoker = new CommandInvoker();
        Session session = new Session();
        um.setFirstAdminSetupAllowed(true);
        session.setCurrentUser(um.createFirstAdmin("boss", "boss123"));
        um.createAccount("staff1", "staff123", Role.STAFF);
        Donor amina = dm.addDonor("Amina", "amina@mail.com", "+201001112233", "Cairo");
        facade.recordDonation("ONLINE", amina.getId(), 100, DAY, "PayPal", "T1");
        Volunteer sara = vm.addVolunteer("Sara", "sara@mail.com", "+201112223344", "First aid", "Weekends");
        Event gala = em.createEvent("Gala", DAY, "Cairo", "Fundraiser");
        em.registerAttendee(gala, "Laila", "laila@mail.com");
        vm.assign(sara, vm.createTask("Sort", "Sort clothes", gala), 2, DAY);
        Beneficiary mona = bm.addBeneficiary("Mona", "m@mail.com", "+201009998877", "Food");
        bm.recordDistribution(mona, "Food parcel", 2, DAY);
        bm.recordAssessment(mona, "Food Support", 4, "ok", DAY);
        db.save();

        AbstractMenuController d = new DonationController(dm, facade, invoker, new DonationView());
        AbstractMenuController v = new VolunteerController(vm, em, new VolunteerView());
        AbstractMenuController e = new EventController(em, vm, new EventView());
        AbstractMenuController b = new BeneficiaryController(bm, new BeneficiaryView());
        AbstractMenuController a = new AdminController(new AdminProxy(um, session), session, new AdminView());

        saves("donors: cancel, wrong ID, refused, nothing edited", false, d, "4", "1", "n", "3", "99", "4", "1", "y", "3", "1", "", "", "", "");
        saves("donations: cancel, wrong ID, nothing edited, nothing to undo", false, d, "8", "1", "n", "7", "99", "7", "1", "", "", "10");
        saves("volunteers: cancel, wrong ID, nothing edited", false, v, "4", "1", "n", "3", "99", "3", "1", "", "", "", "", "", "",
                "10", "1", "n", "9", "1", "", "7", "1", "1", "13", "1", "y", "12", "1", "", "", "n");
        saves("events: cancel, wrong ID, refused, nothing edited", false, e, "4", "1", "n", "3", "99", "3", "1", "", "", "", "n",
                "7", "1", "10", "1", "y", "11", "HL-0-0-XXXX", "5", "1", "Laila", "laila@mail.com");
        saves("beneficiaries: cancel, wrong ID, refused, nothing edited", false, b, "4", "1", "3", "99", "3", "1", "", "", "", "",
                "7", "1", "n", "10", "1", "n");
        saves("accounts: cancel, refused, nothing edited", false, a, "5", "2", "n", "5", "1", "3", "2", "", "y", "2", "xy", "abcdef", "abcdef", "1");
        saves("only viewing", false, v, "2", "6", "8", "11", "1", "14", "aid");

        // each real change is still saved at once
        saves("add volunteer", true, v, "1", "New", "n@mail.com", "+201112223399", "Art", "Mondays", "");
        saves("edit only the preferences", true, v, "3", "1", "", "", "", "", "", "Events");
        saves("create task", true, v, "5", "Pack", "Pack boxes", "0");
        saves("assign", true, v, "7", "2", "2", "3", "");
        saves("update hours", true, v, "9", "1", "5");
        saves("edit task", true, v, "12", "2", "Pack all", "", "n");
        saves("remove assignment", true, v, "10", "2", "y");
        saves("delete task", true, v, "13", "2", "y");
        saves("delete volunteer", true, v, "4", "2", "y");
        saves("create event", true, e, "1", "Fair", "", "Alex", "1");
        saves("update event", true, e, "3", "2", "Food Fair", "", "", "n");
        saves("register attendee", true, e, "5", "1", "Hana", "hana@mail.com");
        saves("start event", true, e, "9", "1");
        saves("mark attendance", true, e, "7", "1", "1", "y");
        saves("check in by ticket", true, e, "11", gala.getRegistrations().get(1).getTicketCode());
        saves("complete event", true, e, "10", "1", "y");
        saves("delete event", true, e, "4", "2", "y");
        saves("add beneficiary", true, b, "1", "Adel", "+201009998866", "", "Books");
        saves("edit beneficiary (remove the email)", true, b, "3", "1", "", "", "-", "");
        saves("record distribution", true, b, "5", "1", "Blanket", "1", "");
        saves("delete distribution", true, b, "7", "2", "y");
        saves("record assessment", true, b, "8", "1", "Food Support", "5", "", "");
        saves("delete assessment", true, b, "10", "2", "y");
        saves("delete beneficiary", true, b, "4", "2", "y");
        saves("add donor", true, d, "1", "Omar", "omar@mail.com", "+201001112244", "Giza");
        saves("edit donor", true, d, "3", "2", "", "", "", "Alex");
        saves("delete donor", true, d, "4", "2", "y");
        saves("record donation", true, d, "5", "1", "1", "75", "", "Visa", "T2");
        saves("edit donation", true, d, "7", "1", "120", "");
        saves("delete donation", true, d, "8", "2", "y");
        saves("create account", true, a, "2", "user2", "pass123", "pass123", "2");
        saves("disable account", true, a, "3", "3", "", "n");
        saves("reset password", true, a, "4", "3", "newpass1", "newpass1");
        saves("delete account", true, a, "5", "3", "y");

        String out = printed(() -> { type("7", "1", "130", "", "7", "1", "", "", "10", "y", "0"); d.run(); });
        check("an edit that changes nothing keeps the last undo", out.contains("Nothing was changed") && out.contains("Undone: edit donation #1")
                && dm.findDonation(1).getAmount() == 120);

        // the whole program: log in, look around, log out, exit
        Path dir = Files.createTempDirectory("hopelink-reg-saves");
        Path data = dir.resolve("d.json");
        Path bak = dir.resolve("d.json.bak");
        runMain(data, "boss\nboss123\nboss123\n1\n1\nZeinab\nz@mail.com\n+201001112233\nCairo\n0\n0\n");
        String file = text(data);
        String backup = text(bak);
        check("first run saves the admin and the new donor, and the backup is the version before", file.contains("Zeinab")
                && file.contains("boss") && backup.contains("boss") && !backup.contains("Zeinab"));
        runMain(data, "boss\nboss123\n1\n2\n4\n4\nn\n0\n9\nboss\nboss123\n0\n");
        check("login, viewing, a cancelled delete, logout and exit write nothing", text(data).equals(file) && text(bak).equals(backup));
        runMain(data, "boss\nboss123\n3\n1\nVera\nv@mail.com\n+201001112233\nArt\nMondays\n\n");  // no clean exit
        check("a change is on disk at once, even without a clean exit", text(data).contains("Vera") && text(bak).equals(file));
    }

    /** Runs menu actions and checks whether the data file and its backup were written. */
    private static void saves(String action, boolean expected, AbstractMenuController menu, String... lines) throws Exception {
        String file = text(dbFile);
        String backup = text(db.backupFile());
        List<String> script = new ArrayList<>(Arrays.asList(lines));
        script.add("0");
        // Any write, even of equal text, changes these times. They must differ from each other: on Windows
        // Files.copy() gives the new backup the time of the copied data file, on Linux the current time.
        FileTime oldFileTime = FileTime.fromMillis(1000000000000L);
        FileTime oldBackupTime = FileTime.fromMillis(1100000000000L);
        Files.setLastModifiedTime(dbFile, oldFileTime);
        Files.setLastModifiedTime(db.backupFile(), oldBackupTime);
        printed(() -> { type(script.toArray(new String[0])); menu.run(); });
        boolean written = !Files.getLastModifiedTime(dbFile).equals(oldFileTime);
        boolean backupWritten = !Files.getLastModifiedTime(db.backupFile()).equals(oldBackupTime);
        boolean fileIsCurrent = text(dbFile).replaceFirst("\\s*\"savedAt\": \"[^\"]*\",", "").equals(db.snapshot());
        boolean backupOk = text(db.backupFile()).equals(written ? file : backup);
        check((expected ? "saved: " : "not saved: ") + action, written == expected && backupWritten == expected && fileIsCurrent && backupOk);
    }

    // ------------------------------------------------------------------ 7. State pattern
    private static void stateTests() throws Exception {
        fresh();
        Event soon = em.createEvent("Soon", DAY, "Cairo", "Workshop");
        Event now = em.createEvent("Now", DAY, "Cairo", "Workshop");
        Event over = em.createEvent("Over", DAY, "Cairo", "Workshop");
        for (Event e : em.getAllEvents()) em.registerAttendee(e, "Laila", "laila@mail.com");
        em.startEvent(now.getId());
        em.startEvent(over.getId());
        em.completeEvent(over.getId());

        check("SCHEDULED: registration and reminders allowed, attendance refused", !refused(soon::checkRegistrationOpen)
                && !refused(soon::checkRemindersAllowed) && refused(soon::checkAttendanceOpen));
        check("ACTIVE: attendance and reminders allowed, registration refused", refused(now::checkRegistrationOpen)
                && !refused(now::checkRemindersAllowed) && !refused(now::checkAttendanceOpen));
        check("COMPLETED: all three refused", refused(over::checkRegistrationOpen) && refused(over::checkRemindersAllowed)
                && refused(over::checkAttendanceOpen));

        boolean same = true;
        for (Event e : em.getAllEvents()) {
            int id = e.getRegistrations().get(0).getId();
            boolean registers = !refused(() -> e.addRegistration(new Registration(90, e, "X", "x", DAY, "T")));
            boolean marks = !refused(() -> e.markAttendance(id, true));
            same &= registers != refused(e::checkRegistrationOpen) && marks != refused(e::checkAttendanceOpen);
        }
        check("the actions follow exactly the same rules as the checks", same);
        check("events share the state objects but not their own data", "SCHEDULED".equals(soon.getStateName())
                && "ACTIVE".equals(now.getStateName()) && "COMPLETED".equals(over.getStateName())
                && soon.getAttendedCount() == 0 && now.getAttendedCount() == 1 && over.getAttendedCount() == 0);

        EventController menu = new EventController(em, vm, new EventView());
        String out = printed(() -> { type("5", "2", "5", "3", "7", "1", "7", "3", "12", "3", "0"); menu.run(); });
        check("Events menu refuses before asking for more input, with the state's own message",
                out.contains("event #2 is closed because") && out.contains("Event #1 has not started yet")
                && out.contains("reminders are not needed") && !out.contains("Attendee name") && !out.contains("Registration ID"));
        out = printed(() -> { type("5", "1", "Hana", "+201001112233", "9", "1", "7", "1", "1", "y", "12", "1", "10", "1", "y", "0"); menu.run(); });
        check("Events menu: register, start, attend, remind and complete still work", out.contains("HOPELINK EVENT TICKET")
                && out.contains("Laila marked present") && out.contains("2 reminder(s) sent") && out.contains("is now COMPLETED"));

        fresh();
        db.load();
        check("states are restored from the file", "COMPLETED".equals(em.findEvent(1).getStateName())
                && "ACTIVE".equals(em.findEvent(2).getStateName()) && refused(em.findEvent(1)::checkRegistrationOpen));
    }

    // ------------------------------------------------------------------ helpers
    /** New empty managers attached to the database, like a fresh program start. */
    private static void fresh() {
        dm = new DonationManager();
        vm = new VolunteerManager();
        em = new EventManager();
        bm = new BeneficiaryManager();
        um = new UserManager();
        db.attach(dm, vm, em, bm, um);
    }

    /** The next lines "typed" by the user. */
    private static void type(String... lines) {
        ConsoleIO.setInput(new ScannerInputAdapter(new Scanner(String.join("\n", lines) + "\n")));
    }

    /** Swaps the data folder for a plain file, so saving must fail on any operating system. */
    private static void breakSaving() throws Exception {
        Files.move(folder, folder.resolveSibling("data-moved"));
        Files.write(folder, new byte[0]);
    }

    private static void repairSaving() throws Exception {
        Files.delete(folder);
        Files.move(folder.resolveSibling("data-moved"), folder);
    }

    /** True if the action was refused with a message for the user. */
    private static boolean refused(Runnable action) {
        try {
            action.run();
            return false;
        } catch (IllegalArgumentException | IllegalStateException e) {
            return true;
        }
    }

    /** Runs the action and returns what it printed. */
    private static String printed(Runnable action) throws Exception {
        PrintStream screen = System.out;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        System.setOut(new PrintStream(out, true, "UTF-8"));
        try {
            action.run();
        } finally {
            System.setOut(screen);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    /** Runs the real program in its own process with this data file and input; returns what it printed. */
    private static String runMain(Path data, String input) throws Exception {
        Path in = Files.createTempFile("hopelink-in", ".txt");
        write(in, input);
        Process p = new ProcessBuilder(System.getProperty("java.home") + File.separator + "bin" + File.separator + "java",
                "-Dhopelink.db=" + data, "-cp", System.getProperty("java.class.path"), "Main")
                .redirectInput(in.toFile()).redirectErrorStream(true).start();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        InputStream s = p.getInputStream();
        byte[] buffer = new byte[8192];
        for (int n = s.read(buffer); n >= 0; n = s.read(buffer)) out.write(buffer, 0, n);
        p.waitFor();
        Files.delete(in);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String text(Path p) throws Exception {
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }

    private static void write(Path p, String s) throws Exception {
        Files.write(p, s.getBytes(StandardCharsets.UTF_8));
    }

    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failed++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
    }
}
