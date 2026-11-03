package controller;

import model.Donation;
import model.Donor;
import model.managers.DonationManager;
import patterns.factory.DonationFactory;
import database.JsonDatabase;
import patterns.singleton.SystemLogger;
import view.DonationView;

import java.time.LocalDate;
import java.util.List;

/** CONTROLLER - mediates the Donations menu between DonationView and DonationManager. */
public class DonationController {
    private final DonationManager manager;
    private final DonationView view;
    private final SystemLogger logger = SystemLogger.getInstance();

    public DonationController(DonationManager manager, DonationView view) {
        this.manager = manager;
        this.view = view;
    }

    public void run() {
        logger.log("DONATION", "Opened Donations menu");
        boolean back = false;
        while (!back) {
            switch (view.showMenu()) {
                case 1: addDonor(); break;
                case 2: listDonors(); break;
                case 3: editDonor(); break;
                case 4: deleteDonor(); break;
                case 5: recordDonation(); break;
                case 6: listDonations(); break;
                case 7: editDonation(); break;
                case 8: deleteDonation(); break;
                case 9: donorHistory(); break;
                default: back = true; break;
            }
            if (!back) saveData();
        }
    }

    // ---------------- Donor CRUD ----------------
    private void addDonor() {
        String[] f = view.promptNewDonor();
        Donor donor = manager.addDonor(f[0], f[1], f[2], f[3]);
        logger.log("DONATION", "Donor created: #" + donor.getId() + " " + donor.getName());
        view.showSuccess("Donor #" + donor.getId() + " (" + donor.getName() + ") added.");
    }

    private void listDonors() {
        view.displayDonors(manager.getAllDonors());
        logger.log("DONATION", "Viewed donor list (" + manager.getAllDonors().size() + " donors)");
    }

    private Donor selectDonor(String prompt) {
        if (manager.getAllDonors().isEmpty()) {
            view.showError("No donors on file. Add a donor first.");
            return null;
        }
        view.displayDonors(manager.getAllDonors());
        Donor donor = manager.findDonor(view.promptId(prompt));
        if (donor == null) view.showError("Donor not found.");
        return donor;
    }

    private void editDonor() {
        Donor donor = selectDonor("Donor ID to edit: ");
        if (donor == null) return;
        String[] f = view.promptEditDonor(donor);
        manager.updateDonor(donor, f[0], f[1], f[2], f[3]);
        logger.log("DONATION", "Donor updated: #" + donor.getId() + " " + donor.getName());
        view.showSuccess("Donor #" + donor.getId() + " updated.");
    }

    private void deleteDonor() {
        Donor donor = selectDonor("Donor ID to delete: ");
        if (donor == null) return;
        int count = manager.getDonationsByDonor(donor.getId()).size();
        if (count > 0) {
            view.showError(donor.getName() + " has " + count
                    + " donation record(s). Delete those donations first to keep financial records consistent.");
            return;
        }
        if (view.confirm("Delete donor #" + donor.getId() + " " + donor.getName() + "?")) {
            manager.deleteDonor(donor.getId());
            logger.log("DONATION", "Donor deleted: #" + donor.getId() + " " + donor.getName());
            view.showSuccess("Donor deleted.");
        } else {
            view.showInfo("Delete cancelled.");
        }
    }

    // ---------------- Donation CRUD ----------------
    private void recordDonation() {
        Donor donor = selectDonor("Donor ID making the donation: ");
        if (donor == null) return;

        int typeChoice = view.promptDonationType();
        String type;
        String label1;
        String label2;
        String amountLabel = "Amount ($)";
        switch (typeChoice) {
            case 1:
                type = DonationFactory.ONLINE;
                label1 = "Payment platform (e.g. PayPal, Visa, Fawry)";
                label2 = "Transaction reference";
                break;
            case 2:
                type = DonationFactory.CHECK;
                label1 = "Check number";
                label2 = "Bank name";
                break;
            default:
                type = DonationFactory.IN_KIND;
                label1 = "Item description (e.g. 50 blankets)";
                label2 = "Condition (New / Good / Used)";
                amountLabel = "Estimated value of goods ($)";
                break;
        }
        double amount = view.promptAmount(amountLabel);
        LocalDate date = view.promptDate("Donation date");
        String[] details = view.promptDonationDetails(label1, label2);

        try {
            Donation donation = DonationFactory.createDonation(type, manager.reserveDonationId(),
                    donor, amount, date, details[0], details[1]);
            logger.log("FACTORY", "DonationFactory created " + donation.getClass().getSimpleName()
                    + " #" + donation.getId());
            manager.addDonation(donation); // notifies observers
            logger.log("DONATION", "Donation recorded: #" + donation.getId() + " " + donation.getType()
                    + String.format(" $%,.2f", amount) + " from " + donor.getName());
            view.showSuccess(donation.getClass().getSimpleName() + " #" + donation.getId() + " recorded.");
        } catch (IllegalArgumentException e) {
            view.showError("Could not record donation: " + e.getMessage());
        }
    }

    private void listDonations() {
        view.displayDonations(manager.getAllDonations());
        if (!manager.getAllDonations().isEmpty()) {
            view.showInfo(String.format("Total raised: $%,.2f", manager.getTotalAmount()));
        }
        logger.log("DONATION", "Viewed donations (" + manager.getAllDonations().size() + " records)");
    }

    private Donation selectDonation(String prompt) {
        if (manager.getAllDonations().isEmpty()) {
            view.showError("No donations recorded yet.");
            return null;
        }
        view.displayDonations(manager.getAllDonations());
        Donation donation = manager.findDonation(view.promptId(prompt));
        if (donation == null) view.showError("Donation not found.");
        return donation;
    }

    private void editDonation() {
        Donation donation = selectDonation("Donation ID to edit: ");
        if (donation == null) return;
        view.showEditDonationHeader(donation);
        double amount = view.promptAmountOrKeep(donation.getAmount());
        LocalDate date = view.promptDateOrKeep(donation.getDate());
        manager.updateDonation(donation, amount, date); // notifies observers
        logger.log("DONATION", "Donation updated: #" + donation.getId());
        view.showSuccess("Donation #" + donation.getId() + " updated.");
    }

    private void deleteDonation() {
        Donation donation = selectDonation("Donation ID to delete: ");
        if (donation == null) return;
        if (view.confirm("Delete donation #" + donation.getId() + " (and its receipt, if any)?")) {
            manager.deleteDonation(donation.getId()); // notifies observers
            logger.log("DONATION", "Donation deleted: #" + donation.getId());
            view.showSuccess("Donation deleted.");
        } else {
            view.showInfo("Delete cancelled.");
        }
    }

    private void donorHistory() {
        Donor donor = selectDonor("Donor ID: ");
        if (donor == null) return;
        List<Donation> list = manager.getDonationsByDonor(donor.getId());
        view.displayDonorHistory(donor, list, manager.getTotalForDonor(donor.getId()));
        logger.log("DONATION", "Viewed giving history of donor #" + donor.getId());
    }

    /** Persists every change through the JsonDatabase singleton. */
    private void saveData() {
        JsonDatabase db = JsonDatabase.getInstance();
        if (!db.save()) {
            view.showError("Could not save to database: " + db.getLastError());
        }
    }
}
