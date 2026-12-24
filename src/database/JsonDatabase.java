package database;

import model.BasicReceipt;
import model.Beneficiary;
import model.CheckDonation;
import model.Donation;
import model.Donor;
import model.Event;
import model.ImpactAssessment;
import model.InKindDonation;
import model.OnlineDonation;
import model.OrganizationHeaderDecorator;
import model.Receipt;
import model.ReceiptDecorator;
import model.Registration;
import model.Role;
import model.UserAccount;
import model.ActiveState;
import model.ScheduledState;
import model.ResourceDistribution;
import model.TaxDeductionDecorator;
import model.ThankYouMessageDecorator;
import model.Volunteer;
import model.VolunteerAssignment;
import model.VolunteerTask;
import model.managers.BeneficiaryManager;
import model.managers.DonationManager;
import model.managers.EventManager;
import model.managers.VolunteerManager;
import model.managers.UserManager;
import patterns.factory.DonationFactory;
import patterns.singleton.SystemLogger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SINGLETON pattern - the one JSON file database for HopeLink.
 *
 * - private constructor + static getInstance(): exactly one database object, so every
 *   controller saves to the same file through the same object.
 * - attach(...) gives it the four managers once at start-up.
 * - load() fills the managers from hopelink_data.json; save() writes them back.
 *
 * The file defaults to "hopelink_data.json" in the folder the program is started from.
 * Override with:  java -Dhopelink.db=path/to/file.json -cp out Main
 */
public final class JsonDatabase {

    /**
     * LOADED = the data file was read. NO_FILE = first run: there is no data file and no backup.
     * RECOVERED = the data file was damaged or missing, and the last good backup (.bak) was loaded instead.
     * CORRUPT = the data file was damaged or missing, and there is no usable backup.
     */
    public enum LoadResult { LOADED, NO_FILE, RECOVERED, CORRUPT }

    private static JsonDatabase instance;
    /** 1 = Phase 1 file. 2 = Phase 2 file (adds event state, ticket codes, assessments and user accounts). */
    private static final int FORMAT_VERSION = 2;
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path file;
    private final SystemLogger logger = SystemLogger.getInstance();

    private DonationManager donationManager;
    private VolunteerManager volunteerManager;
    private EventManager eventManager;
    private BeneficiaryManager beneficiaryManager;
    private UserManager userManager;

    private String lastSaved = "never";
    private String lastError = "";
    private int saveCount = 0;
    private final List<String> loadWarnings = new ArrayList<>();
    private int loadedFormatVersion = 0; // 0 = nothing loaded
    private boolean recovered = false; // true when the last load() had to use the .bak file
    private boolean upgraded = false; // true when an older file was loaded and new fields were filled in

    private JsonDatabase() {
        this.file = Paths.get(System.getProperty("hopelink.db", "hopelink_data.json")).toAbsolutePath();
    }

    public static synchronized JsonDatabase getInstance() {
        if (instance == null) {
            instance = new JsonDatabase();
        }
        return instance;
    }

    /** Called once from Main before load()/save(). */
    public synchronized void attach(DonationManager dm, VolunteerManager vm, EventManager em, BeneficiaryManager bm,
                                    UserManager users) {
        this.donationManager = dm;
        this.volunteerManager = vm;
        this.eventManager = em;
        this.beneficiaryManager = bm;
        this.userManager = users;
}

    public Path getFile() { return file; }

    /** True if the last load filled in fields an older (Phase 1) file did not have; the caller should save. */
    public synchronized boolean wasUpgraded() { return upgraded; }

    /**
     * True only if the last load() read a valid Phase 1 file (formatVersion 1, so it never had accounts).
     * A Phase 2 file always has at least one admin, so a Phase 2 file without accounts is not trusted.
     * A Phase 1 file read from the .bak is not trusted either: HopeLink writes a .bak only after an admin
     * exists, so the damaged main file had accounts and nobody may create a new admin.
     */
    public synchronized boolean loadedLegacyFile() { return loadedFormatVersion == 1 && !recovered; }

    public synchronized String getLastError() { return lastError; }

    public synchronized List<String> getLoadWarnings() { return new ArrayList<>(loadWarnings); }

    private void requireAttached() {
        if (donationManager == null || volunteerManager == null || eventManager == null || beneficiaryManager == null
                || userManager == null) {
            throw new IllegalStateException("JsonDatabase.attach(...) must be called first");
        }
    }

    // =================================================================== SAVE
    /** Writes all data to the JSON file. Returns false (and records getLastError()) on failure. */
    public synchronized boolean save() {
        requireAttached();
        try {
            String json = Json.stringify(buildRoot());
            Path dir = file.getParent();
            if (dir != null) Files.createDirectories(dir);
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, json.getBytes(StandardCharsets.UTF_8));
            if (Files.exists(file)) {   // keep the previous good version as the backup
                Files.copy(file, backupFile(), StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            replaceLegacyBackup();
            lastSaved = LocalDateTime.now().format(STAMP);
            lastError = "";
            saveCount++;
            return true;
        } catch (IOException | RuntimeException e) {
            lastError = e.getClass().getSimpleName() + ": " + e.getMessage();
            logger.log("DATABASE", "Save FAILED - " + lastError);
            return false;
        }
    }

    /**
     * The first save after a Phase 1 upgrade leaves the old file, which has no accounts, as the .bak.
     * This replaces it with the upgraded file, so a later recovery still finds the admin account.
     * The main file is already saved here, so a problem is only logged.
     */
    private void replaceLegacyBackup() {
        if (loadedFormatVersion != 1 || !userManager.hasAccounts()) return;
        try {
            Files.copy(file, backupFile(), StandardCopyOption.REPLACE_EXISTING);
            loadedFormatVersion = FORMAT_VERSION;
        } catch (IOException e) {
            logger.log("DATABASE", "Phase 1 backup not replaced yet - " + e.getMessage());
        }
    }

    /**
     * All data as JSON text, in memory only and without the save time. Taken before an action, so rollback()
     * can undo it. Two equal snapshots mean that nothing changed.
     */
    public synchronized String snapshot() {
        requireAttached();
        Map<String, Object> root = buildRoot();
        root.remove("savedAt");
        return Json.stringify(root);
    }

    /**
     * Puts all data back as it was in the snapshot, because the change could not be saved. The managers and
     * their observers stay the same (no observer is called), and so do the account objects, because the
     * Session points to one of them.
     */
    public synchronized void rollback(String snapshot) {
        List<UserAccount> accounts = new ArrayList<>(userManager.listAccounts());
        int version = loadedFormatVersion;   // restoreAll() sets this for a loaded file; nothing was loaded here
        clearManagers();
        restoreAll(asMap(Json.parse(snapshot)));
        userManager.reuseAccounts(accounts);
        loadedFormatVersion = version;
        logger.log("DATABASE", "Unsaved change undone");
    }

    private Map<String, Object> buildRoot() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("app", "HopeLink");
        root.put("formatVersion", FORMAT_VERSION);
        root.put("savedAt", LocalDateTime.now().format(STAMP));

        Map<String, Object> nextIds = new LinkedHashMap<>();
        nextIds.putAll(donationManager.getNextIds());
        nextIds.putAll(eventManager.getNextIds());
        nextIds.putAll(volunteerManager.getNextIds());
        nextIds.putAll(beneficiaryManager.getNextIds());
        nextIds.putAll(userManager.getNextIds());
        root.put("nextIds", nextIds);

        // ----- donors -----
        List<Object> donors = new ArrayList<>();
        for (Donor d : donationManager.getAllDonors()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", d.getId());
            m.put("name", d.getName());
            m.put("email", d.getEmail());
            m.put("phone", d.getPhone());
            m.put("address", d.getAddress());
            donors.add(m);
        }
        root.put("donors", donors);

        // ----- donations -----
        List<Object> donations = new ArrayList<>();
        for (Donation d : donationManager.getAllDonations()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", d.getId());
            m.put("donorId", d.getDonor().getId());
            m.put("amount", d.getAmount());
            m.put("date", d.getDate().toString());
            if (d instanceof OnlineDonation) {
                OnlineDonation o = (OnlineDonation) d;
                m.put("type", DonationFactory.ONLINE);
                m.put("paymentPlatform", o.getPaymentPlatform());
                m.put("transactionRef", o.getTransactionRef());
            } else if (d instanceof CheckDonation) {
                CheckDonation c = (CheckDonation) d;
                m.put("type", DonationFactory.CHECK);
                m.put("checkNumber", c.getCheckNumber());
                m.put("bankName", c.getBankName());
            } else if (d instanceof InKindDonation) {
                InKindDonation k = (InKindDonation) d;
                m.put("type", DonationFactory.IN_KIND);
                m.put("itemDescription", k.getItemDescription());
                m.put("condition", k.getCondition());
            }
            donations.add(m);
        }
        root.put("donations", donations);

        // ----- receipts: stored as the decorators that were switched on -----
        List<Object> receipts = new ArrayList<>();
        for (Map.Entry<Integer, Receipt> e : donationManager.getAllReceipts().entrySet()) {
            boolean tax = false;
            boolean thanks = false;
            boolean header = false;
            Receipt r = e.getValue();
            while (r instanceof ReceiptDecorator) {
                if (r instanceof TaxDeductionDecorator) tax = true;
                if (r instanceof ThankYouMessageDecorator) thanks = true;
                if (r instanceof OrganizationHeaderDecorator) header = true;
                r = ((ReceiptDecorator) r).getWrapped();
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("donationId", e.getKey());
            m.put("taxDeduction", tax);
            m.put("thankYouMessage", thanks);
            m.put("organizationHeader", header);
            receipts.add(m);
        }
        root.put("receipts", receipts);

        // ----- events with nested registrations -----
        List<Object> events = new ArrayList<>();
        for (Event ev : eventManager.getAllEvents()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", ev.getId());
            m.put("name", ev.getName());
            m.put("date", ev.getDate().toString());
            m.put("location", ev.getLocation());
            m.put("type", ev.getType());
            m.put("state", ev.getStateName());
            List<Object> regs = new ArrayList<>();
            for (Registration r : ev.getRegistrations()) {
                Map<String, Object> rm = new LinkedHashMap<>();
                rm.put("id", r.getId());
                rm.put("attendeeName", r.getAttendeeName());
                rm.put("contact", r.getContact());
                rm.put("registeredOn", r.getRegisteredOn().toString());
                rm.put("ticketCode", r.getTicketCode());
                rm.put("attended", r.isAttended());
                regs.add(rm);
            }
            m.put("registrations", regs);
            events.add(m);
        }
        root.put("events", events);

        // ----- volunteers, tasks, assignments -----
        List<Object> volunteers = new ArrayList<>();
        for (Volunteer v : volunteerManager.getAllVolunteers()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", v.getId());
            m.put("name", v.getName());
            m.put("email", v.getEmail());
            m.put("phone", v.getPhone());
            m.put("skills", v.getSkills());
            m.put("availability", v.getAvailability());
            m.put("preferences", v.getPreferences());
            volunteers.add(m);
        }
        root.put("volunteers", volunteers);

        List<Object> tasks = new ArrayList<>();
        for (VolunteerTask t : volunteerManager.getAllTasks()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("title", t.getTitle());
            m.put("description", t.getDescription());
            m.put("eventId", t.getEvent() == null ? null : t.getEvent().getId());
            tasks.add(m);
        }
        root.put("tasks", tasks);

        List<Object> assignments = new ArrayList<>();
        for (VolunteerAssignment a : volunteerManager.getAllAssignments()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("volunteerId", a.getVolunteer().getId());
            m.put("taskId", a.getTask().getId());
            m.put("hours", a.getHours());
            m.put("date", a.getDate().toString());
            assignments.add(m);
        }
        root.put("assignments", assignments);

        // ----- beneficiaries, distributions -----
        List<Object> beneficiaries = new ArrayList<>();
        for (Beneficiary b : beneficiaryManager.getAllBeneficiaries()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", b.getId());
            m.put("name", b.getName());
            m.put("email", b.getEmail());
            m.put("phone", b.getPhone());
            m.put("needs", b.getNeeds());
            beneficiaries.add(m);
        }
        root.put("beneficiaries", beneficiaries);

        List<Object> distributions = new ArrayList<>();
        for (ResourceDistribution d : beneficiaryManager.getAllDistributions()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", d.getId());
            m.put("beneficiaryId", d.getBeneficiary().getId());
            m.put("resource", d.getResource());
            m.put("quantity", d.getQuantity());
            m.put("date", d.getDate().toString());
            distributions.add(m);
        }
        root.put("distributions", distributions);

        List<Object> assessments = new ArrayList<>();
        for (ImpactAssessment a : beneficiaryManager.getAllAssessments()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("beneficiaryId", a.getBeneficiary().getId());
            m.put("programName", a.getProgramName());
            m.put("score", a.getScore());
            m.put("comment", a.getComment());
            m.put("date", a.getDate().toString());
            assessments.add(m);
        }
        root.put("assessments", assessments);

        // ----- user accounts (password hashes only, never passwords) -----
        List<Object> users = new ArrayList<>();
        for (UserAccount u : userManager.listAccounts()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getUsername());
            m.put("passwordHash", u.getPasswordHash());
            m.put("role", u.getRole().name());
            m.put("active", u.isActive());
            users.add(m);
        }
        root.put("users", users);

        return root;
    }

    // =================================================================== LOAD
    /**
     * Replaces the managers' contents with the JSON file's data.
     * Does not fire observers. A missing file is a first run only if there is no backup either. A broken file is renamed to *.corrupt-<time> (never deleted); then the last good
     * backup (.bak) is tried (RECOVERED). If that also fails, CORRUPT is returned and nothing is loaded.
     */
    public synchronized LoadResult load() {
        requireAttached();
        loadWarnings.clear();
        upgraded = false;
        recovered = false;
        loadedFormatVersion = 0;
        if (!Files.exists(file)) {
            if (!Files.exists(backupFile())) return LoadResult.NO_FILE;
            logger.log("DATABASE", "Data file is missing, but a backup exists");
            return loadBackup("The data file " + file.getFileName() + " was not found.");
        }
        try {
            readFile(file);
            logger.log("DATABASE", "Loaded " + file.getFileName() + " (" + countSummary() + ")"
                    + (loadWarnings.isEmpty() ? "" : ", " + loadWarnings.size() + " warning(s)"));
            for (String w : loadWarnings) logger.log("DATABASE", "Load warning: " + w);
            return LoadResult.LOADED;
        } catch (IOException | RuntimeException e) {
            clearManagers();
            loadWarnings.clear();
            lastError = e.getClass().getSimpleName() + ": " + e.getMessage();
            logger.log("DATABASE", "Load FAILED - " + lastError);
            String backupName = file.getFileName() + ".corrupt-"
                    + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
            String kept;
            try {
                Files.move(file, file.resolveSibling(backupName), StandardCopyOption.REPLACE_EXISTING);
                kept = "The damaged file was kept as " + backupName + " (" + lastError + ").";
            } catch (IOException moveFailed) {
                kept = "The damaged file could not be renamed: " + moveFailed.getMessage();
            }
            return loadBackup(kept);
        }
    }

    /** After a failed load or a missing file: tries the last good copy (.bak). The .bak itself is never changed here. */
    private LoadResult loadBackup(String kept) {
        Path bak = backupFile();
        if (Files.exists(bak)) {
            try {
                readFile(bak);
                recovered = true;
                upgraded = true;   // the caller should save, so the main file exists again
                loadWarnings.add(0, kept + " The last good backup (" + bak.getFileName() + ") was loaded instead.");
                logger.log("DATABASE", "Recovered from backup " + bak.getFileName() + " (" + countSummary() + ")");
                return LoadResult.RECOVERED;
            } catch (IOException | RuntimeException e) {
                clearManagers();
                loadWarnings.clear();
                kept += " The backup " + bak.getFileName() + " could not be read either ("
                        + e.getClass().getSimpleName() + ").";
                logger.log("DATABASE", "Backup load FAILED - " + e.getMessage());
            }
        }
        loadedFormatVersion = 0;
        loadWarnings.add(kept);
        return LoadResult.CORRUPT;
    }

    /** Parses one JSON file into the managers. Throws if the file is unreadable or invalid. */
    private void readFile(Path path) throws IOException {
        String text = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
        Object parsed = Json.parse(text);
        if (!(parsed instanceof Map)) throw new IllegalArgumentException("Top level is not a JSON object");
        clearManagers();
        restoreAll(asMap(parsed));
        lastError = "";
    }

    public Path backupFile() { return file.resolveSibling(file.getFileName() + ".bak"); }

    private void clearManagers() {
        donationManager.clearAll();
        volunteerManager.clearAll();
        eventManager.clearAll();
        beneficiaryManager.clearAll();
        userManager.clearAll();
    }

    private void restoreAll(Map<String, Object> root) {
        // ----- donors -----
        Map<Integer, Donor> donorsById = new LinkedHashMap<>();
        for (Map<String, Object> m : list(root, "donors")) {
            Donor d = new Donor(i(m, "id"), s(m, "name"), s(m, "email"), s(m, "phone"), s(m, "address"));
            donationManager.restoreDonor(d);
            donorsById.put(d.getId(), d);
        }

        // ----- donations (rebuilt through the Factory) -----
        for (Map<String, Object> m : list(root, "donations")) {
            int id = i(m, "id");
            Donor donor = donorsById.get(i(m, "donorId"));
            if (donor == null) {
                loadWarnings.add("Donation #" + id + " skipped - donor #" + i(m, "donorId") + " not found");
                continue;
            }
            String type = s(m, "type");
            String d1;
            String d2;
            if (DonationFactory.ONLINE.equals(type)) {
                d1 = s(m, "paymentPlatform");
                d2 = s(m, "transactionRef");
            } else if (DonationFactory.CHECK.equals(type)) {
                d1 = s(m, "checkNumber");
                d2 = s(m, "bankName");
            } else {
                d1 = s(m, "itemDescription");
                d2 = s(m, "condition");
            }
            donationManager.restoreDonation(DonationFactory.createDonation(type, id, donor,
                    d(m, "amount"), date(m, "date"), d1, d2));
        }

        // ----- receipts (rebuilt as decorator chains, same order as ReceiptController) -----
        for (Map<String, Object> m : list(root, "receipts")) {
            int donationId = i(m, "donationId");
            Donation donation = donationManager.findDonation(donationId);
            if (donation == null) {
                loadWarnings.add("Receipt for donation #" + donationId + " skipped - donation not found");
                continue;
            }
            Receipt r = new BasicReceipt(donation);
            if (b(m, "taxDeduction")) r = new TaxDeductionDecorator(r, donation.getAmount());
            if (b(m, "thankYouMessage")) r = new ThankYouMessageDecorator(r, donation.getDonor().getName());
            if (b(m, "organizationHeader")) r = new OrganizationHeaderDecorator(r);
            donationManager.storeReceipt(donationId, r);
        }

        // ----- events + registrations -----
        for (Map<String, Object> m : list(root, "events")) {
            Event ev = new Event(i(m, "id"), s(m, "name"), date(m, "date"), s(m, "location"), s(m, "type"));
            eventManager.restoreEvent(ev);
            for (Map<String, Object> rm : list(m, "registrations")) {
                int regId = i(rm, "id");
                String ticket = s(rm, "ticketCode");
                if (ticket.isEmpty()) {             // Phase 1 file: give the old registration a ticket
                    ticket = Registration.newTicketCode(ev.getId(), regId);
                    upgraded = true;
                }
                Registration r = new Registration(regId, ev, s(rm, "attendeeName"), s(rm, "contact"),
                        date(rm, "registeredOn"), ticket, b(rm, "attended"));
                eventManager.restoreRegistration(ev, r);
            }
            if (m.containsKey("state")) {
                ev.restoreState(s(m, "state"));
            } else {                                // Phase 1 file: no state saved yet
                ev.restoreState(ev.getAttendedCount() > 0 ? ActiveState.NAME : ScheduledState.NAME);
                upgraded = true;
            }
        }

        // ----- volunteers, tasks, assignments -----
        for (Map<String, Object> m : list(root, "volunteers")) {
            // "preferences" is missing in older files; s() then returns "" (no preferences)
            volunteerManager.restoreVolunteer(new Volunteer(i(m, "id"), s(m, "name"), s(m, "email"),
                    s(m, "phone"), s(m, "skills"), s(m, "availability"), s(m, "preferences")));
        }
        for (Map<String, Object> m : list(root, "tasks")) {
            Event ev = null;
            if (m.get("eventId") != null) {
                ev = eventManager.findEvent(i(m, "eventId"));
                if (ev == null) loadWarnings.add("Task #" + i(m, "id") + " - event not found, kept as general task");
            }
            volunteerManager.restoreTask(new VolunteerTask(i(m, "id"), s(m, "title"), s(m, "description"), ev));
        }
        for (Map<String, Object> m : list(root, "assignments")) {
            int id = i(m, "id");
            Volunteer v = volunteerManager.findVolunteer(i(m, "volunteerId"));
            VolunteerTask t = volunteerManager.findTask(i(m, "taskId"));
            if (v == null || t == null) {
                loadWarnings.add("Assignment #" + id + " skipped - volunteer or task not found");
                continue;
            }
            volunteerManager.restoreAssignment(new VolunteerAssignment(id, v, t, d(m, "hours"), date(m, "date")));
        }

        // ----- beneficiaries, distributions -----
        for (Map<String, Object> m : list(root, "beneficiaries")) {
            beneficiaryManager.restoreBeneficiary(new Beneficiary(i(m, "id"), s(m, "name"), s(m, "email"),
                    s(m, "phone"), s(m, "needs")));
        }
        for (Map<String, Object> m : list(root, "distributions")) {
            int id = i(m, "id");
            Beneficiary b = beneficiaryManager.findBeneficiary(i(m, "beneficiaryId"));
            if (b == null) {
                loadWarnings.add("Distribution #" + id + " skipped - beneficiary not found");
                continue;
            }
            beneficiaryManager.restoreDistribution(new ResourceDistribution(id, b, s(m, "resource"),
                    i(m, "quantity"), date(m, "date")));
        }

        // ----- impact assessments (a Phase 1 file has none) -----
        for (Map<String, Object> m : list(root, "assessments")) {
            int id = i(m, "id");
            Beneficiary b = beneficiaryManager.findBeneficiary(i(m, "beneficiaryId"));
            if (b == null) {
                loadWarnings.add("Assessment #" + id + " skipped - beneficiary not found");
                continue;
            }
            beneficiaryManager.restoreAssessment(new ImpactAssessment(id, b, s(m, "programName"),
                    i(m, "score"), s(m, "comment"), date(m, "date")));
        }

        // ----- user accounts (a Phase 1 file has none) -----
        loadedFormatVersion = root.get("formatVersion") instanceof Number
                ? ((Number) root.get("formatVersion")).intValue() : 1;
        for (Map<String, Object> m : list(root, "users")) {
            Role role;
            try {
                role = Role.valueOf(s(m, "role"));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("User #" + i(m, "id") + " has an unknown role '" + s(m, "role") + "'");
            }
            String hash = s(m, "passwordHash");
            if (hash.isEmpty()) throw new IllegalArgumentException("User #" + i(m, "id") + " has no password hash");
            userManager.restoreAccount(new UserAccount(i(m, "id"), s(m, "username"), hash, role,
                    !m.containsKey("active") || b(m, "active")));
        }

        // ----- ID counters last, so deleted IDs are never reused -----
        Object ids = root.get("nextIds");
        if (ids instanceof Map) {
            Map<String, Integer> counters = new LinkedHashMap<>();
            for (Map.Entry<String, Object> e : asMap(ids).entrySet()) {
                if (e.getValue() instanceof Number) counters.put(e.getKey(), ((Number) e.getValue()).intValue());
            }
            donationManager.restoreNextIds(counters);
            eventManager.restoreNextIds(counters);
            volunteerManager.restoreNextIds(counters);
            beneficiaryManager.restoreNextIds(counters);
            userManager.restoreNextIds(counters);
        }
    }

    // =================================================================== STATUS
    public synchronized List<String> getStatusLines() {
        List<String> lines = new ArrayList<>();
        lines.add("Pattern       : Singleton (JsonDatabase.getInstance())");
        lines.add("File          : " + file);
        long size = -1;
        try {
            if (Files.exists(file)) size = Files.size(file);
        } catch (IOException ignored) {
            // size unknown
        }
        lines.add("File exists   : " + (size >= 0 ? "yes (" + size + " bytes)" : "no"));
        lines.add("Last saved    : " + lastSaved + " (" + saveCount + " save(s) this session)");
        lines.add("Records       : " + countSummary());
        if (!lastError.isEmpty()) lines.add("Last error    : " + lastError);
        for (String w : loadWarnings) lines.add("Load warning  : " + w);
        return lines;
    }

    private String countSummary() {
        int regs = 0;
        for (Event e : eventManager.getAllEvents()) regs += e.getRegistrations().size();
        return donationManager.getAllDonors().size() + " donors, "
                + donationManager.getAllDonations().size() + " donations, "
                + donationManager.getAllReceipts().size() + " receipts, "
                + eventManager.getAllEvents().size() + " events, "
                + regs + " registrations, "
                + volunteerManager.getAllVolunteers().size() + " volunteers, "
                + volunteerManager.getAllTasks().size() + " tasks, "
                + volunteerManager.getAllAssignments().size() + " assignments, "
                + beneficiaryManager.getAllBeneficiaries().size() + " beneficiaries, "
                + beneficiaryManager.getAllDistributions().size() + " distributions, "
                + beneficiaryManager.getAllAssessments().size() + " assessments, "
                + userManager.listAccounts().size() + " user accounts";
    }

    // =================================================================== JSON helpers
    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object o) {
        return (Map<String, Object>) o;
    }

    private static List<Map<String, Object>> list(Map<String, Object> m, String key) {
        List<Map<String, Object>> result = new ArrayList<>();
        Object v = m.get(key);
        if (v == null) return result;
        if (!(v instanceof List)) throw new IllegalArgumentException("'" + key + "' must be an array");
        for (Object item : (List<?>) v) {
            if (!(item instanceof Map)) throw new IllegalArgumentException("'" + key + "' must contain objects");
            result.add(asMap(item));
        }
        return result;
    }

    private static Object req(Map<String, Object> m, String key) {
        if (!m.containsKey(key) || m.get(key) == null) throw new IllegalArgumentException("Missing field '" + key + "'");
        return m.get(key);
    }

    private static String s(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v == null ? "" : v.toString();
    }

    private static double d(Map<String, Object> m, String key) {
        Object v = req(m, key);
        if (!(v instanceof Number)) throw new IllegalArgumentException("Field '" + key + "' must be a number");
        return ((Number) v).doubleValue();
    }

    private static int i(Map<String, Object> m, String key) {
        return (int) d(m, key);
    }

    private static boolean b(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v instanceof Boolean && (Boolean) v;
    }

    private static LocalDate date(Map<String, Object> m, String key) {
        return LocalDate.parse(req(m, key).toString());
    }
}
