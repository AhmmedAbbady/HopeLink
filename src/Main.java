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
import patterns.factory.DonationFactory;
import patterns.observer.EmailNotifierObserver;
import patterns.observer.LoggerObserver;
import patterns.observer.Observer;
import patterns.singleton.SystemLogger;
import patterns.strategy.CommunicationContext;
import view.BeneficiaryView;
import view.CommunicationView;
import view.DonationView;
import view.EventView;
import view.LogView;
import view.MainMenuView;
import view.ReceiptView;
import view.VolunteerView;

import java.time.LocalDate;

/**
 * HopeLink - Non-Profit Organization Management System (Phase 1, console).
 * Entry point: wires Model, View and Controller objects together and runs the main menu loop.
 */
public class Main {

    public static void main(String[] args) {
        SystemLogger logger = SystemLogger.getInstance();

        // ----- Model -----
        DonationManager donationManager = new DonationManager();
        VolunteerManager volunteerManager = new VolunteerManager();
        EventManager eventManager = new EventManager();
        BeneficiaryManager beneficiaryManager = new BeneficiaryManager();
        CommunicationContext communicationContext = new CommunicationContext();

        // ----- JSON database (Singleton): load saved data, or seed sample data on first run -----
        JsonDatabase database = JsonDatabase.getInstance();
        database.attach(donationManager, volunteerManager, eventManager, beneficiaryManager);
        String dataStatus;
        JsonDatabase.LoadResult result = database.load();
        if (result == JsonDatabase.LoadResult.LOADED) {
            dataStatus = "Data loaded from " + database.getFile();
            for (String warning : database.getLoadWarnings()) {
                dataStatus += "\n[!] " + warning;
            }
        } else {
            seedSampleData(donationManager, volunteerManager, eventManager, beneficiaryManager);
            logger.log("SYSTEM", "Sample data loaded");
            boolean saved = database.save();
            dataStatus = (result == JsonDatabase.LoadResult.CORRUPT
                    ? "[!] Saved data could not be read. " + database.getLoadWarnings().get(0) + "\n"
                    : "First run - ")
                    + "sample data loaded"
                    + (saved ? " and saved to " + database.getFile()
                             : ". [!] Could not create the data file: " + database.getLastError());
        }

        // ----- Observer wiring (after seeding so sample data stays quiet) -----
        Observer loggerObserver = new LoggerObserver();
        Observer emailObserver = new EmailNotifierObserver("coordinator@hopelink.org");
        eventManager.registerObserver(loggerObserver);
        eventManager.registerObserver(emailObserver);
        donationManager.registerObserver(loggerObserver);
        donationManager.registerObserver(emailObserver);
        logger.log("SYSTEM", "Observers registered on EventManager and DonationManager");

        // ----- Controllers (each gets its View + Model) -----
        DonationController donationController = new DonationController(donationManager, new DonationView());
        ReceiptController receiptController = new ReceiptController(donationManager, new ReceiptView());
        VolunteerController volunteerController =
                new VolunteerController(volunteerManager, eventManager, new VolunteerView());
        EventController eventController = new EventController(eventManager, volunteerManager, new EventView());
        BeneficiaryController beneficiaryController =
                new BeneficiaryController(beneficiaryManager, new BeneficiaryView());
        CommunicationController communicationController = new CommunicationController(communicationContext,
                donationManager, volunteerManager, beneficiaryManager, new CommunicationView());
        LogController logController = new LogController(new LogView());

        MainMenuView mainMenu = new MainMenuView();
        mainMenu.showWelcome(dataStatus);
        logger.log("SYSTEM", "HopeLink started");

        boolean running = true;
        while (running) {
            switch (mainMenu.showMenu(logger.getCount())) {
                case 1: donationController.run(); break;
                case 2: receiptController.run(); break;
                case 3: volunteerController.run(); break;
                case 4: eventController.run(); break;
                case 5: beneficiaryController.run(); break;
                case 6: communicationController.run(); break;
                case 7: logController.run(); break;
                default: running = false; break;
            }
        }
        database.save();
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
