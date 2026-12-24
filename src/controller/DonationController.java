package controller;

import model.Donation;
import model.Donor;
import model.managers.DonationManager;
import patterns.factory.DonationFactory;
import patterns.command.Command;
import patterns.command.CommandInvoker;
import patterns.command.DeleteDonationCommand;
import patterns.command.RecordDonationCommand;
import patterns.command.UpdateDonationCommand;
import patterns.facade.DonationFacade;
import view.DonationView;

import java.time.LocalDate;

/**
 * CONTROLLER - mediates the Donations menu. COMMAND pattern Client: donation changes are created
 * here as commands and run by the CommandInvoker, which makes the last one undoable.
 */
public class DonationController extends AbstractMenuController {
    private final DonationManager manager;
    private final DonationFacade facade;
    private final CommandInvoker invoker;
    private final DonationView view;

    public DonationController(DonationManager manager, DonationFacade facade, CommandInvoker invoker,
                              DonationView view) {
        this.manager = manager;
        this.facade = facade;
        this.invoker = invoker;
        this.view = view;
    }

    @Override
    protected boolean onOpen() {
        logger.log("DONATION", "Opened Donations menu");
        return true;
    }

    @Override
    protected int showMenu() { return view.showMenu(); }

    /** Every change goes through DonationFacade, which already saved it, so nothing here asks afterAction() to save. */
    @Override
    protected boolean handleChoice(int choice) {
        switch (choice) {
            case 1: addDonor(); return false;
            case 2: listDonors(); return false;
            case 3: editDonor(); return false;
            case 4: deleteDonor(); return false;
            case 5: recordDonation(); return false;
            case 6: listDonations(); return false;
            case 7: editDonation(); return false;
            case 8: deleteDonation(); return false;
            case 9: donorHistory(); return false;
            case 10: undoLast(); return false;
            default: return false;
        }
    }

    @Override
    protected void onClose() {
        invoker.clearHistory(); // undo works only inside this menu
    }

    // ---------------- Donor CRUD ----------------
    private void addDonor() {
        String[] f = view.promptNewDonor();
        try {
            Donor donor = facade.addDonor(f[0], f[1], f[2], f[3]);
            logger.log("DONATION", "Donor created: #" + donor.getId() + " " + donor.getName());
            view.showSuccess("Donor #" + donor.getId() + " (" + donor.getName() + ") added.");
        } catch (IllegalStateException e) {
            view.showError(e.getMessage());
        }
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
        if (f[0].equals(donor.getName()) && f[1].equals(donor.getEmail()) && f[2].equals(donor.getPhone())
                && f[3].equals(donor.getAddress())) {
            view.showInfo("Nothing was changed.");
            return;
        }
        try {
            facade.updateDonor(donor.getId(), f[0], f[1], f[2], f[3]);
            logger.log("DONATION", "Donor updated: #" + donor.getId() + " " + donor.getName());
            view.showSuccess("Donor #" + donor.getId() + " updated.");
        } catch (IllegalStateException e) {
            view.showError(e.getMessage());
        }
    }

    private void deleteDonor() {
        Donor donor = selectDonor("Donor ID to delete: ");
        if (donor == null) return;
        if (!view.confirm("Delete donor #" + donor.getId() + " " + donor.getName() + "?")) {
            view.showInfo("Delete cancelled.");
            return;
        }
        try {
            facade.deleteDonor(donor.getId());
            logger.log("DONATION", "Donor deleted: #" + donor.getId() + " " + donor.getName());
            view.showSuccess("Donor deleted.");
        } catch (IllegalStateException e) {
            view.showError(e.getMessage());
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

        RecordDonationCommand command = new RecordDonationCommand(facade, type, donor.getId(),
                amount, date, details[0], details[1]);
        if (!runCommand(command)) return;
        Donation donation = command.getResult();
        logger.log("DONATION", "Donation recorded: #" + donation.getId() + " " + donation.getType()
                + String.format(" $%,.2f", amount) + " from " + donor.getName());
        view.showSuccess(donation.getClass().getSimpleName() + " #" + donation.getId() + " recorded.");
    }

    /** Runs a command through the invoker. Returns false (after showing why) if it failed. */
    private boolean runCommand(Command command) {
        try {
            invoker.setCommand(command);
            invoker.execute();
            return true;
        } catch (IllegalArgumentException | IllegalStateException e) {
            logger.log("COMMAND", "Failed: " + command + " - " + e.getMessage());
            view.showError(e.getMessage());
            return false;
        }
    }

    private void undoLast() {
        String action = invoker.describeLast();
        if (action == null) {
            view.showInfo("Nothing to undo. Only the last donation action in this menu can be undone.");
            return;
        }
        if (!view.confirm("Undo \"" + action + "\"?")) {
            view.showInfo("Undo cancelled.");
            return;
        }
        try {
            invoker.undo();
            logger.log("COMMAND", "Undone: " + action);
            view.showSuccess("Undone: " + action + ".");
        } catch (IllegalArgumentException | IllegalStateException e) {
            logger.log("COMMAND", "Undo refused: " + action + " - " + e.getMessage());
            view.showError(e.getMessage());
        }
    }

    private void listDonations() {
        view.displayDonations(manager.iterator());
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
        view.displayDonations(manager.iterator());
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
        if (amount == donation.getAmount() && date.equals(donation.getDate())) {
            view.showInfo("Nothing was changed.");   // no command, so the last undo is kept too
            return;
        }
        if (!runCommand(new UpdateDonationCommand(facade, donation.getId(), amount, date))) return;
        logger.log("DONATION", "Donation updated: #" + donation.getId());
        view.showSuccess("Donation #" + donation.getId() + " updated.");
    }

    private void deleteDonation() {
        Donation donation = selectDonation("Donation ID to delete: ");
        if (donation == null) return;
        if (view.confirm("Delete donation #" + donation.getId() + " (and its receipt, if any)?")) {
            if (!runCommand(new DeleteDonationCommand(facade, donation.getId()))) return;
            logger.log("DONATION", "Donation deleted: #" + donation.getId());
            view.showSuccess("Donation deleted.");
        } else {
            view.showInfo("Delete cancelled.");
        }
    }

    private void donorHistory() {
        Donor donor = selectDonor("Donor ID: ");
        if (donor == null) return;
        view.displayDonorHistory(donor, manager.iteratorForDonor(donor.getId()),
                manager.getDonationsByDonor(donor.getId()).size(), manager.getTotalForDonor(donor.getId()));
        logger.log("DONATION", "Viewed giving history of donor #" + donor.getId());
    }


}
