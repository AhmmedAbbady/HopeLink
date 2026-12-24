import database.JsonDatabase;
import model.Beneficiary;
import model.Donation;
import model.Donor;
import model.Event;
import model.Registration;
import model.Role;
import model.Session;
import model.UserAccount;
import model.Volunteer;
import model.managers.BeneficiaryManager;
import model.managers.DonationManager;
import model.managers.EventManager;
import model.managers.UserManager;
import model.managers.VolunteerManager;
import patterns.adapter.LineInput;
import patterns.adapter.ScannerInputAdapter;
import patterns.factory.DonationFactory;
import patterns.proxy.AdminProxy;
import patterns.proxy.UserAdminService;

import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.Iterator;
import java.util.Scanner;

/**
 * Plain-Java tests (no libraries) for the Phase 2 patterns and rules:
 * Iterator, State, tickets, Adapter, Proxy and accounts, certificates, program impact,
 * and saving / loading (including a Phase 1 file, a damaged file and a Phase 2 file without accounts).
 *
 * Run from the project folder after compiling src into out:
 *   javac -encoding UTF-8 -d out -sourcepath src src\Main.java src\GuiMain.java
 *   javac -encoding UTF-8 -d out -cp out test\Phase2Test.java
 *   java -cp out Phase2Test test\phase1_sample_data.json
 * The argument is a Phase 1 data file (formatVersion 1, no accounts) to test loading old data;
 * it is copied to a temporary folder, never changed.
 */
public class Phase2Test {
    private static int passed = 0;
    private static int failed = 0;
    private static Path dbFile;

    private static DonationManager dm;
    private static VolunteerManager vm;
    private static EventManager em;
    private static BeneficiaryManager bm;
    private static UserManager um;

    public static void main(String[] args) throws Exception {
        Path folder = Files.createTempDirectory("hopelink-p2test");
        dbFile = folder.resolve("data.json");
        System.setProperty("hopelink.db", dbFile.toString());
        JsonDatabase db = JsonDatabase.getInstance();
        fresh(db);

        iteratorTests();
        stateAndTicketTests();
        adapterTests();
        proxyAndAccountTests();
        featureTests();
        persistenceTests(db);
        if (args.length > 0) legacyTests(db, Paths.get(args[0]));
        else System.out.println("SKIP  Phase 1 file tests (no file given)");
        damagedFileTests(db, folder);

        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    /** New empty managers attached to the database, like a fresh program start. */
    private static void fresh(JsonDatabase db) {
        dm = new DonationManager();
        vm = new VolunteerManager();
        em = new EventManager();
        bm = new BeneficiaryManager();
        um = new UserManager();
        db.attach(dm, vm, em, bm, um);
    }

    // ------------------------------------------------------------------ Iterator
    private static void iteratorTests() {
        Donor a = dm.addDonor("Amina", "amina@mail.com", "+201001112233", "Cairo");
        Donor o = dm.addDonor("Omar", "omar@mail.com", "+201001112244", "Giza");
        dm.addDonation(DonationFactory.createDonation("ONLINE", dm.reserveDonationId(), a, 100, LocalDate.now(), "PayPal", "T1"));
        dm.addDonation(DonationFactory.createDonation("CHECK", dm.reserveDonationId(), o, 200, LocalDate.now(), "001", "NBE"));
        dm.addDonation(DonationFactory.createDonation("IN_KIND", dm.reserveDonationId(), a, 300, LocalDate.now(), "Blankets", "New"));

        Iterator<Donation> it = dm.iterator();
        int count = 0;
        double total = 0;
        while (it.hasNext()) {
            total += it.next().getAmount();
            count++;
        }
        check("iterator visits every donation once", count == 3 && total == 600);

        Iterator<Donation> forAmina = dm.iteratorForDonor(a.getId());
        int aminaCount = 0;
        while (forAmina.hasNext()) {
            if (forAmina.next().getDonor() == a) aminaCount++;
        }
        check("iteratorForDonor gives only that donor's donations", aminaCount == 2);

        Iterator<Donation> snapshot = dm.iterator();
        dm.deleteDonation(2);
        int seen = 0;
        while (snapshot.hasNext()) {
            snapshot.next();
            seen++;
        }
        check("iterator uses a snapshot, so deleting while reading is safe", seen == 3 && dm.getAllDonations().size() == 2);

        boolean threw = false;
        try {
            snapshot.next();
        } catch (java.util.NoSuchElementException e) {
            threw = true;
        }
        check("next() after the end throws NoSuchElementException", threw);

        int forLoop = 0;
        for (Donation d : dm) forLoop++;
        check("DonationManager works in a for-each loop (Iterable)", forLoop == 2);
    }

    // ------------------------------------------------------------------ State + tickets
    private static void stateAndTicketTests() {
        Event e = em.createEvent("Gala", LocalDate.now().plusDays(5), "Cairo", "Fundraiser");
        check("a new event is SCHEDULED", "SCHEDULED".equals(e.getStateName()));

        Registration r1 = em.registerAttendee(e, "Laila", "laila@mail.com");
        Registration r2 = em.registerAttendee(e, "Karim", "+201234567890");
        check("registering gives a ticket code", r1.getTicketCode().startsWith("HL-" + e.getId() + "-" + r1.getId() + "-"));
        check("ticket codes are unique", !r1.getTicketCode().equals(r2.getTicketCode()));

        check("SCHEDULED: marking attendance is refused", refused(() -> em.markAttendance(r1, true)) && !r1.isAttended());
        check("SCHEDULED: complete is refused", refused(() -> em.completeEvent(e.getId())));

        em.startEvent(e.getId());
        check("start moves SCHEDULED -> ACTIVE", "ACTIVE".equals(e.getStateName()));
        check("ACTIVE: start again is refused", refused(() -> em.startEvent(e.getId())));
        int before = e.getRegistrations().size();
        check("ACTIVE: new registration is refused", refused(() -> em.registerAttendee(e, "Late", "late@mail.com"))
                && e.getRegistrations().size() == before);

        Registration byTicket = em.markAttendanceByTicket(r1.getTicketCode().toLowerCase());
        check("ACTIVE: check-in by ticket marks the attendee present (code not case-sensitive)",
                byTicket == r1 && r1.isAttended());
        check("same ticket cannot check in twice", refused(() -> em.markAttendanceByTicket(r1.getTicketCode())));
        boolean unknown = false;
        try {
            em.markAttendanceByTicket("HL-99-99-XXXX");
        } catch (IllegalArgumentException ex) {
            unknown = true;
        }
        check("unknown ticket code is refused", unknown);
        em.markAttendance(r2, false);
        check("ACTIVE: marking attendance works", !r2.isAttended() && e.getAttendedCount() == 1);

        em.completeEvent(e.getId());
        check("complete moves ACTIVE -> COMPLETED", "COMPLETED".equals(e.getStateName()));
        check("COMPLETED: attendance is final", refused(() -> em.markAttendance(r2, true)) && !r2.isAttended());
        check("COMPLETED: registration is refused", refused(() -> em.registerAttendee(e, "X", "x@mail.com")));
        check("COMPLETED: start and complete are refused",
                refused(() -> em.startEvent(e.getId())) && refused(() -> em.completeEvent(e.getId())));
        check("getRegistrations(eventId) lists the event's registrations", em.getRegistrations(e.getId()).size() == 2);
    }

    // ------------------------------------------------------------------ Adapter
    private static void adapterTests() {
        LineInput input = new ScannerInputAdapter(new Scanner("first\nsecond line\n"));
        check("adapter returns lines through readLine()", "first".equals(input.readLine())
                && "second line".equals(input.readLine()));
        check("adapter returns null at the end of input", input.readLine() == null);
        boolean threw = false;
        try {
            new ScannerInputAdapter(null);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        check("adapter refuses a missing Scanner", threw);
    }

    // ------------------------------------------------------------------ Proxy + accounts
    private static void proxyAndAccountTests() {
        um.setFirstAdminSetupAllowed(true);
        UserAccount admin = um.createFirstAdmin("admin1", "secret1");
        check("first admin is created as ADMIN", admin.getRole() == Role.ADMIN);
        check("first-admin setup works only once", refused(() -> um.createFirstAdmin("admin2", "secret2")));
        check("password is not stored in plain text", !admin.getPasswordHash().contains("secret1")
                && admin.getPasswordHash().startsWith("pbkdf2$"));
        check("right password logs in", um.authenticate("ADMIN1", "secret1") == admin);
        check("wrong password does not log in", um.authenticate("admin1", "wrong") == null);

        Session session = new Session();
        UserAdminService proxy = new AdminProxy(um, session);
        check("proxy denies when nobody is logged in", denied(() -> proxy.listAccounts()));

        session.setCurrentUser(admin);
        UserAccount staff = proxy.createAccount("staff1", "staff12", Role.STAFF);
        check("proxy lets an admin create an account", um.findById(staff.getId()) != null);
        check("duplicate username refused (ignoring case)", invalid(() -> proxy.createAccount("STAFF1", "abcdef", Role.STAFF)));
        check("short password refused", invalid(() -> proxy.createAccount("staff2", "123", Role.STAFF)));
        check("bad username refused", invalid(() -> proxy.createAccount("a b", "abcdef", Role.STAFF)));

        session.setCurrentUser(staff);
        check("proxy denies a STAFF user every admin operation",
                denied(() -> proxy.listAccounts()) && denied(() -> proxy.createAccount("x123", "abcdef", Role.ADMIN))
                        && denied(() -> proxy.updateAccount(staff.getId(), Role.ADMIN, true))
                        && denied(() -> proxy.resetPassword(admin.getId(), "hacked1"))
                        && denied(() -> proxy.deleteAccount(admin.getId())));
        check("a denied STAFF user did not change anything", staff.getRole() == Role.STAFF
                && um.authenticate("admin1", "secret1") == admin && um.listAccounts().size() == 2);

        session.setCurrentUser(admin);
        check("last active admin cannot be changed to STAFF", refused(() -> proxy.updateAccount(admin.getId(), Role.STAFF, true)));
        check("last active admin cannot be disabled", refused(() -> proxy.updateAccount(admin.getId(), Role.ADMIN, false)));
        check("last active admin cannot be deleted", refused(() -> proxy.deleteAccount(admin.getId())));

        proxy.resetPassword(staff.getId(), "newpass1");
        check("reset password works", um.authenticate("staff1", "newpass1") == staff && um.authenticate("staff1", "staff12") == null);
        proxy.updateAccount(staff.getId(), Role.STAFF, false);
        check("a disabled account cannot log in", um.authenticate("staff1", "newpass1") == null);
        proxy.updateAccount(staff.getId(), Role.ADMIN, true);
        check("with two admins, one may be changed to STAFF", tryRun(() -> proxy.updateAccount(admin.getId(), Role.STAFF, true)));
        check("session sees the role change at once", !session.isAdmin());
        check("the demoted user is now denied by the proxy", denied(() -> proxy.listAccounts()));
        session.setCurrentUser(staff); // staff is now an admin
        proxy.updateAccount(admin.getId(), Role.ADMIN, true);
        proxy.deleteAccount(staff.getId());
        check("an extra admin can be deleted", um.findById(staff.getId()) == null && um.countActiveAdmins() == 1);
        session.setCurrentUser(admin);
        check("logout clears the session", tryRun(session::clear) && !session.isLoggedIn());
    }

    // ------------------------------------------------------------------ certificates + impact
    private static void featureTests() {
        Volunteer sara = vm.addVolunteer("Sara", "sara@mail.com", "+201112223344", "First aid", "Weekends");
        check("no certificate without hours", refused(() -> vm.generateCertificate(sara.getId())));
        vm.assign(sara, vm.createTask("Sort", "Sort clothes", null), 4, LocalDate.now());
        vm.assign(sara, vm.createTask("Pack", "Pack boxes", null), 2.5, LocalDate.now());
        String cert = vm.generateCertificate(sara.getId());
        check("certificate shows name, total hours and task count",
                cert.contains("Sara") && cert.contains("6.5 hour(s)") && cert.contains("2 task(s)"));
        boolean unknown = false;
        try {
            vm.generateCertificate(999);
        } catch (IllegalArgumentException e) {
            unknown = true;
        }
        check("certificate for an unknown volunteer is refused", unknown);

        check("search by skill finds the volunteer (case ignored)", vm.findBySkillOrAvailability("first AID").contains(sara));
        check("search by availability finds the volunteer", vm.findBySkillOrAvailability("weekend").contains(sara));
        check("search with no match returns nothing", vm.findBySkillOrAvailability("Plumbing").isEmpty());
        model.VolunteerTask spare = vm.createTask("Spare", "Not used", null);
        vm.updateTask(spare, "Spare task", "Edited", null);
        check("a task can be edited", "Spare task".equals(spare.getTitle()) && "Edited".equals(spare.getDescription()));
        model.VolunteerTask used = vm.getAllTasks().get(0);
        check("a task with assignments cannot be deleted", refused(() -> vm.deleteTask(used.getId()))
                && vm.findTask(used.getId()) != null);
        vm.deleteTask(spare.getId());
        check("a task without assignments can be deleted", vm.findTask(spare.getId()) == null);

        // ---- volunteer preferences ----
        check("preferences are empty when not given", "".equals(sara.getPreferences()));
        Volunteer nour = vm.addVolunteer("Nour", "nour@mail.com", "+201114445566", "Cooking", "Fridays",
                "  Events, Outreach  ");
        check("preferences are saved when adding (trimmed)", "Events, Outreach".equals(nour.getPreferences()));
        check("search by preference finds the volunteer (case ignored)",
                vm.findBySkillOrAvailability("OUTREACH").contains(nour) && !vm.findBySkillOrAvailability("outreach").contains(sara));
        vm.updateVolunteer(nour, "Nour", "nour@mail.com", "+201114445566", "Cooking", "Fridays", "Teaching");
        check("preferences can be edited", "Teaching".equals(nour.getPreferences())
                && vm.findBySkillOrAvailability("outreach").isEmpty());
        vm.updateVolunteer(nour, "Nour", "nour@mail.com", "+201114445566", "Cooking", "Weekends");
        check("editing without preferences keeps them", "Teaching".equals(nour.getPreferences())
                && "Weekends".equals(nour.getAvailability()));
        nour.setPreferences(null);
        check("preferences can be removed", "".equals(nour.getPreferences()) && nour.toString().trim().endsWith("-"));
        nour.setPreferences("Events, Outreach");

        Beneficiary mona = bm.addBeneficiary("Mona", "", "+201009998877", "Food");
        Beneficiary karim = bm.addBeneficiary("Karim", "k@mail.com", "+201201234567", "School");
        bm.recordAssessment(mona, "Food Support", 4, "Better meals", LocalDate.now());
        bm.recordAssessment(karim, "food support", 5, "", LocalDate.now());
        bm.recordAssessment(karim, "Literacy", 2, "Needs more classes", LocalDate.now());
        check("impact = count and average per program (case ignored)",
                bm.getProgramImpact("Food Support").contains("2 assessment(s), average score 4.5 / 5"));
        check("program names are grouped", bm.getProgramNames().size() == 2);
        check("score outside 1-5 is refused", invalid(() -> bm.recordAssessment(mona, "Food Support", 6, "", LocalDate.now()))
                && invalid(() -> bm.recordAssessment(mona, "Food Support", 0, "", LocalDate.now())));
        check("empty program name is refused", invalid(() -> bm.recordAssessment(mona, " ", 3, "", LocalDate.now())));
        check("assessments are counted per beneficiary", bm.getAssessmentsFor(karim.getId()).size() == 2);
        check("program without assessments says so", bm.getProgramImpact("Housing").contains("no assessments"));
    }

    // ------------------------------------------------------------------ save and load
    private static void persistenceTests(JsonDatabase db) {
        check("save works", db.save());
        String ticket = em.getAllEvents().get(0).getRegistrations().get(0).getTicketCode();
        fresh(db);
        check("Phase 2 file loads", db.load() == JsonDatabase.LoadResult.LOADED);
        check("a Phase 2 file is not treated as Phase 1", !db.loadedLegacyFile() && !db.wasUpgraded());
        Event e = em.getAllEvents().get(0);
        check("event state is restored", "COMPLETED".equals(e.getStateName()));
        check("ticket codes are restored", ticket.equals(e.getRegistrations().get(0).getTicketCode()));
        check("attendance is restored", e.getAttendedCount() == 1);
        check("restored COMPLETED event still refuses changes", refused(() -> em.registerAttendee(e, "Y", "y@mail.com")));
        check("user accounts are restored and can log in", um.authenticate("admin1", "secret1") != null
                && um.listAccounts().size() == 1);
        check("restored passwords are still hashed", !text(dbFile).contains("secret1"));
        check("assessments are restored", bm.getAllAssessments().size() == 3
                && bm.getProgramImpact("Food Support").contains("average score 4.5"));
        check("assessment IDs are not reused", bm.recordAssessment(bm.getAllBeneficiaries().get(0), "X", 3, "",
                LocalDate.now()).getId() == 4);
        check("first-admin setup is off after loading a Phase 2 file", !um.isFirstAdminSetupAllowed());
        Volunteer nourBack = null;
        for (Volunteer v : vm.getAllVolunteers()) if ("Nour".equals(v.getName())) nourBack = v;
        check("volunteer preferences are restored after a restart",
                nourBack != null && "Events, Outreach".equals(nourBack.getPreferences()));
        boolean otherEmpty = true;
        for (Volunteer v : vm.getAllVolunteers()) if (!"Nour".equals(v.getName())) otherEmpty &= v.getPreferences().isEmpty();
        check("volunteers without preferences stay empty after a restart", otherEmpty);
        check("preferences are written to the file", text(dbFile).contains("\"preferences\": \"Events, Outreach\""));
    }

    private static void legacyTests(JsonDatabase db, Path phase1File) throws Exception {
        Files.copy(phase1File, dbFile, StandardCopyOption.REPLACE_EXISTING);
        fresh(db);
        check("Phase 1 file loads", db.load() == JsonDatabase.LoadResult.LOADED);
        check("Phase 1 file is recognised as legacy", db.loadedLegacyFile());
        check("Phase 1 file has no accounts", !um.hasAccounts());
        um.setFirstAdminSetupAllowed(db.loadedLegacyFile());
        check("first-admin setup is allowed for a verified Phase 1 file", um.isFirstAdminSetupAllowed());
        boolean allTickets = true;
        for (Event e : em.getAllEvents()) {
            for (Registration r : e.getRegistrations()) allTickets &= r.getTicketCode().startsWith("HL-");
        }
        check("old registrations get ticket codes", allTickets);
        boolean statesOk = true;
        for (Event e : em.getAllEvents()) {
            String expected = e.getAttendedCount() > 0 ? "ACTIVE" : "SCHEDULED";
            statesOk &= expected.equals(e.getStateName());
        }
        check("old events get a state (ACTIVE if someone attended, else SCHEDULED)", statesOk);
        check("Phase 1 file was marked as upgraded", db.wasUpgraded() == !em.getAllEvents().isEmpty());
        check("Phase 1 donors and donations are all there", !dm.getAllDonors().isEmpty() && db.getLoadWarnings().isEmpty());
        boolean prefsEmpty = !vm.getAllVolunteers().isEmpty();
        for (Volunteer v : vm.getAllVolunteers()) prefsEmpty &= "".equals(v.getPreferences());
        check("Phase 1 volunteers (no preferences field) load with empty preferences", prefsEmpty);
    }

    private static void damagedFileTests(JsonDatabase db, Path folder) throws Exception {
        Path bak = db.backupFile();
        // a Phase 2 file whose accounts were removed must not allow a new admin
        fresh(db);
        dm.addDonor("A", "a@mail.com", "+201001112233", "Cairo");
        db.save();
        fresh(db);
        db.load();
        um.setFirstAdminSetupAllowed(db.loadedLegacyFile());
        check("a Phase 2 file without accounts does NOT allow first-admin setup", !um.isFirstAdminSetupAllowed()
                && refused(() -> um.createFirstAdmin("intruder", "intruder1")));

        // a good file with an admin, saved twice so the .bak is a good copy too
        fresh(db);
        dm.addDonor("Real Donor", "real@mail.com", "+201001112233", "Cairo");
        um.setFirstAdminSetupAllowed(true);
        um.createFirstAdmin("boss", "boss123");
        db.save();
        db.save();
        check("each save keeps the previous file as .bak", Files.exists(bak) && text(bak).contains("boss"));
        String bakBefore = text(bak);

        Files.write(dbFile, "{ this is not json".getBytes(StandardCharsets.UTF_8));
        fresh(db);
        check("damaged file with a good .bak gives RECOVERED", db.load() == JsonDatabase.LoadResult.RECOVERED);
        check("recovered data and accounts come from the backup", dm.getAllDonors().size() == 1
                && um.authenticate("boss", "boss123") != null);
        um.setFirstAdminSetupAllowed(db.loadedLegacyFile());
        check("after recovery nobody can create a new admin", !um.isFirstAdminSetupAllowed());
        check("damaged file is kept as a .corrupt backup", countCorrupt(folder) == 1 && !Files.exists(dbFile));
        check("the .bak is not changed by recovery", bakBefore.equals(text(bak)));
        check("recovery asks the caller to save", db.wasUpgraded() && !db.getLoadWarnings().isEmpty());
        db.save();
        check("saving after recovery writes the main file again", Files.exists(dbFile) && text(dbFile).contains("boss"));

        Files.write(dbFile, ("{\"app\":\"HopeLink\",\"formatVersion\":2,\"users\":[{\"id\":1,\"username\":\"x\","
                + "\"passwordHash\":\"pbkdf2$1$a$b\",\"role\":\"BOSS\",\"active\":true}]}").getBytes(StandardCharsets.UTF_8));
        fresh(db);
        check("an unknown role makes the file damaged (backup used)", db.load() == JsonDatabase.LoadResult.RECOVERED
                && um.findByUsername("x") == null);

        Files.write(bak, "also broken".getBytes(StandardCharsets.UTF_8));
        Files.write(dbFile, "{ broken".getBytes(StandardCharsets.UTF_8));
        fresh(db);
        check("damaged file and damaged .bak give CORRUPT", db.load() == JsonDatabase.LoadResult.CORRUPT);
        check("after CORRUPT nothing old is loaded (no accounts, no records)", !um.hasAccounts()
                && dm.getAllDonors().isEmpty() && !db.loadedLegacyFile());
        check("a damaged .bak is left as it is", "also broken".equals(text(bak)));

        Files.delete(bak);
        Files.write(dbFile, "[1,2".getBytes(StandardCharsets.UTF_8));
        fresh(db);
        check("damaged file and no .bak give CORRUPT", db.load() == JsonDatabase.LoadResult.CORRUPT
                && countCorrupt(folder) >= 3);
    }

    private static int countCorrupt(Path folder) throws Exception {
        int n = 0;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "data.json.corrupt-*")) {
            for (Path p : files) n++;
        }
        return n;
    }

    // ------------------------------------------------------------------ helpers
    private static void check(String name, boolean ok) {
        if (ok) passed++;
        else failed++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
    }

    private static boolean refused(Runnable action) {
        try {
            action.run();
            return false;
        } catch (IllegalStateException e) {
            return true;
        }
    }

    private static boolean invalid(Runnable action) {
        try {
            action.run();
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    private static boolean denied(Runnable action) {
        try {
            action.run();
            return false;
        } catch (SecurityException e) {
            return true;
        }
    }

    private static boolean tryRun(Runnable action) {
        try {
            action.run();
            return true;
        } catch (RuntimeException e) {
            System.out.println("      unexpected: " + e);
            return false;
        }
    }

    private static String text(Path p) {
        try {
            return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }
}
