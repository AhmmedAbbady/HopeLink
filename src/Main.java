import controller.AdminController;
import controller.AuthController;
import controller.BeneficiaryController;
import controller.CommunicationController;
import controller.DonationController;
import controller.EventController;
import controller.LogController;
import controller.ReceiptController;
import controller.VolunteerController;
import database.JsonDatabase;
import model.Event;
import model.Volunteer;
import model.Beneficiary;
import model.Donor;
import model.managers.BeneficiaryManager;
import model.managers.DonationManager;
import model.managers.EventManager;
import model.managers.VolunteerManager;
import model.managers.UserManager;
import model.Session;
import patterns.command.CommandInvoker;
import patterns.facade.DonationFacade;
import patterns.factory.DonationFactory;
import patterns.observer.EmailNotifierObserver;
import patterns.proxy.AdminProxy;
import patterns.proxy.UserAdminService;
import patterns.observer.LoggerObserver;
import patterns.observer.Observer;
import patterns.singleton.SystemLogger;
import patterns.strategy.CommunicationContext;
import patterns.adapter.ScannerInputAdapter;
import view.AdminView;
import view.BeneficiaryView;
import view.LoginView;
import view.ConsoleIO;
import view.CommunicationView;
import view.DonationView;
import view.EventView;
import view.LogView;
import view.MainMenuView;
import view.ReceiptView;
import view.VolunteerView;

import java.nio.file.Files;
import java.time.LocalDate;
import java.util.Scanner;

/**
 * HopeLink - Non-Profit Organization Management System (Phase 2, console).
 * Entry point: wires Model, View and Controller objects together and runs the main menu loop.
 */
public class Main {

    public static void main(String[] args) {
        SystemLogger logger = SystemLogger.getInstance();

        // ----- ADAPTER: ConsoleIO reads lines through LineInput; the adapter wraps java.util.Scanner -----
        ConsoleIO.setInput(new ScannerInputAdapter(new Scanner(System.in)));

        // ----- Model -----
        DonationManager donationManager = new DonationManager();
        VolunteerManager volunteerManager = new VolunteerManager();
        EventManager eventManager = new EventManager();
        BeneficiaryManager beneficiaryManager = new BeneficiaryManager();
        CommunicationContext communicationContext = new CommunicationContext();

        // ----- JSON database (Singleton): load saved data, or seed sample data on first run -----
        UserManager userManager = new UserManager();
        Session session = new Session();
        JsonDatabase database = JsonDatabase.getInstance();
        database.attach(donationManager, volunteerManager, eventManager, beneficiaryManager, userManager);
        MainMenuView mainMenu = new MainMenuView();
        String dataStatus;
        JsonDatabase.LoadResult result = database.load();
        boolean firstAdminAllowed;
        if (result == JsonDatabase.LoadResult.LOADED || result == JsonDatabase.LoadResult.RECOVERED) {
            dataStatus = result == JsonDatabase.LoadResult.LOADED
                    ? "Data loaded from " + database.getFile()
                    : "[!] The data file is damaged or missing, so the last good backup was loaded.";
            if (result == JsonDatabase.LoadResult.LOADED && database.wasUpgraded()) {
                dataStatus += "\n[i] Phase 1 data found: events got a state and registrations got ticket codes.";
            }
            for (String warning : database.getLoadWarnings()) {
                dataStatus += "\n[!] " + warning;
            }
            // A Phase 2 file always has an admin, so only a Phase 1 file may get a first admin.
            firstAdminAllowed = database.loadedLegacyFile();
        } else if (Files.exists(database.backupFile())) {
            // CORRUPT with a damaged backup: this is not a first run, so nobody may create an admin.
            dataStatus = "[!] " + database.getLoadWarnings().get(0)
                    + "\n[!] This is not a new installation, so a new administrator cannot be created."
                    + "\n[i] Put back a good copy of " + database.getFile().getFileName() + " and start again.";
            firstAdminAllowed = false;
        } else {
            // NO_FILE, or CORRUPT with no backup at all: start as a new installation with sample data
            // (SRS FR-DB-06). None of the old records or accounts is loaded, so the new admin
            // gets no access to them; the damaged file stays untouched as a .corrupt backup.
            seedSampleData(donationManager, volunteerManager, eventManager, beneficiaryManager);
            logger.log("SYSTEM", "Sample data loaded");
            if (result == JsonDatabase.LoadResult.CORRUPT) {
                dataStatus = "[!] The data file could not be read and there is no backup.\n[!] "
                        + database.getLoadWarnings().get(0)
                        + "\n[i] HopeLink started as a NEW installation with sample data. Your old records and"
                        + " accounts were NOT loaded.\n[i] To get them back, close HopeLink and rename the"
                        + " .corrupt file back to " + database.getFile().getFileName() + ".";
                logger.log("SYSTEM", "Started as a new installation after a failed data load");
            } else {
                dataStatus = "First run - sample data loaded.";
            }
            dataStatus += "\n[i] Create the admin account to continue; the data is saved after that.";
            firstAdminAllowed = true;
        }
        userManager.setFirstAdminSetupAllowed(firstAdminAllowed);

        // ----- Observer wiring (after seeding so sample data stays quiet) -----
        Observer loggerObserver = new LoggerObserver();
        Observer emailObserver = new EmailNotifierObserver("coordinator@hopelink.org");
        eventManager.registerObserver(loggerObserver);
        eventManager.registerObserver(emailObserver);
        donationManager.registerObserver(loggerObserver);
        donationManager.registerObserver(emailObserver);
        logger.log("SYSTEM", "Observers registered on EventManager and DonationManager");

        // ----- Controllers (each gets its View + Model) -----
        DonationFacade donationFacade = new DonationFacade(donationManager, database); // Facade
        CommandInvoker commandInvoker = new CommandInvoker();                          // Command: Invoker
        DonationController donationController =
                new DonationController(donationManager, donationFacade, commandInvoker, new DonationView());
        ReceiptController receiptController =
                new ReceiptController(donationManager, donationFacade, new ReceiptView());
        VolunteerController volunteerController =
                new VolunteerController(volunteerManager, eventManager, new VolunteerView());
        EventController eventController = new EventController(eventManager, volunteerManager, new EventView());
        BeneficiaryController beneficiaryController =
                new BeneficiaryController(beneficiaryManager, new BeneficiaryView());
        CommunicationController communicationController = new CommunicationController(communicationContext,
                donationManager, volunteerManager, beneficiaryManager, new CommunicationView());
        LogController logController = new LogController(new LogView());
        UserAdminService adminService = new AdminProxy(userManager, session);           // Proxy
        AdminController adminController = new AdminController(adminService, session, new AdminView());
        AuthController authController = new AuthController(userManager, session, new LoginView());

        mainMenu.showWelcome(dataStatus);
        logger.log("SYSTEM", "HopeLink started");

        // Every later change is saved by its own menu; only these start-up changes still need a save.
        boolean saveNeeded = !userManager.hasAccounts() || database.wasUpgraded();
        boolean loggedInOnce = false;
        boolean exit = false;
        while (!exit) {
            if (!authController.login()) break;      // no account possible, or 3 wrong logins
            loggedInOnce = true;
            if (saveNeeded) {                        // a new admin, a Phase 1 upgrade or a recovered backup
                saveNeeded = !database.save();
                if (saveNeeded) mainMenu.showSaveError(database.getLastError());
            }
            boolean logout = false;
            while (!logout && !exit) {
                switch (mainMenu.showMenu(logger.getCount(), session.getCurrentUser())) {
                    case 1: donationController.run(); break;
                    case 2: receiptController.run(); break;
                    case 3: volunteerController.run(); break;
                    case 4: eventController.run(); break;
                    case 5: beneficiaryController.run(); break;
                    case 6: communicationController.run(); break;
                    case 7: logController.run(); break;
                    case 8: adminController.run(); break;
                    case 9: logout = true; break;
                    default: exit = true; break;
                }
                if (!session.isLoggedIn()) logout = true; // e.g. the account was disabled meanwhile
            }
            commandInvoker.clearHistory();
            authController.logout();
        }
        if (saveNeeded && loggedInOnce && !database.save()) {   // one more try; never without a login
            mainMenu.showSaveError(database.getLastError());
        }
        logger.log("SYSTEM", "HopeLink shut down");
        mainMenu.showGoodbye();
    }

    private static void seedSampleData(DonationManager dm, VolunteerManager vm,
                                       EventManager em, BeneficiaryManager bm) {
        Donor amina = dm.addDonor("Amina Hassan", "amina.hassan@mail.com", "+201001112233", "5 Nile St, Cairo");
        Donor omar = dm.addDonor("Omar Khaled", "omar.khaled@mail.com", "+201224445566", "18 Tahrir Sq, Giza");
        dm.addDonation(DonationFactory.createDonation(DonationFactory.ONLINE, dm.reserveDonationId(), amina,
                250.00, LocalDate.of(2026, 10, 5), "PayPal", "TX-88341"));
        dm.addDonation(DonationFactory.createDonation(DonationFactory.CHECK, dm.reserveDonationId(), omar,
                1000.00, LocalDate.of(2026, 10, 12), "004512", "National Bank of Egypt"));
        dm.addDonation(DonationFactory.createDonation(DonationFactory.IN_KIND, dm.reserveDonationId(), amina,
                400.00, LocalDate.of(2026, 10, 20), "40 winter blankets", "New"));

        Volunteer sara = vm.addVolunteer("Sara Mostafa", "sara.m@mail.com", "+201112223344",
                "First aid, Logistics", "Weekends");
        vm.addVolunteer("Youssef Adel", "youssef.adel@mail.com", "+201556667788", "Teaching, Arabic/English", "Mon-Wed evenings");

        Event drive = em.createEvent("Winter Clothes Drive", LocalDate.of(2026, 12, 5), "Cairo Community Hall", "Charity Drive");
        em.registerAttendee(drive, "Laila Fathy", "laila.f@mail.com");

        vm.assign(sara, vm.createTask("Sort donated clothes", "Sort and pack items by size", drive),
                4.0, LocalDate.of(2026, 11, 1));

        Beneficiary mona = bm.addBeneficiary("Mona Ibrahim", "", "+201009998877", "Food, Winter clothing");
        bm.addBeneficiary("Karim Saeed", "karim.s@mail.com", "+201201234567", "School supplies");
        bm.recordDistribution(mona, "Food parcel", 2, LocalDate.of(2026, 10, 28));
    }
}
