package controller;

import model.BasicReceipt;
import model.Donation;
import model.Notification;
import model.OrganizationHeaderDecorator;
import model.Receipt;
import model.TaxDeductionDecorator;
import model.ThankYouMessageDecorator;
import model.managers.DonationManager;
import patterns.factory.NotificationFactory;
import database.JsonDatabase;
import patterns.singleton.SystemLogger;
import view.ReceiptView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** CONTROLLER - builds decorated receipts (Decorator pattern) and emails them (Factory pattern). */
public class ReceiptController {
    private final DonationManager manager;
    private final ReceiptView view;
    private final SystemLogger logger = SystemLogger.getInstance();

    public ReceiptController(DonationManager manager, ReceiptView view) {
        this.manager = manager;
        this.view = view;
    }

    public void run() {
        logger.log("RECEIPT", "Opened Receipts menu");
        boolean back = false;
        while (!back) {
            switch (view.showMenu()) {
                case 1: generateReceipt(); break;
                case 2: listReceipts(); break;
                case 3: viewReceipt(); break;
                case 4: sendReceiptEmail(); break;
                default: back = true; break;
            }
            if (!back) saveData();
        }
    }

    /** Wraps a BasicReceipt with the selected decorators. */
    private Receipt buildReceipt(Donation donation, boolean tax, boolean thanks, boolean header) {
        Receipt receipt = new BasicReceipt(donation);
        if (tax) receipt = new TaxDeductionDecorator(receipt, donation.getAmount());
        if (thanks) receipt = new ThankYouMessageDecorator(receipt, donation.getDonor().getName());
        if (header) receipt = new OrganizationHeaderDecorator(receipt);
        return receipt;
    }

    private Donation selectDonation() {
        if (manager.getAllDonations().isEmpty()) {
            view.showError("No donations recorded yet.");
            return null;
        }
        view.displayDonations(manager.getAllDonations());
        Donation donation = manager.findDonation(view.promptId("Donation ID: "));
        if (donation == null) view.showError("Donation not found.");
        return donation;
    }

    private void generateReceipt() {
        Donation donation = selectDonation();
        if (donation == null) return;

        boolean tax = false;
        boolean thanks = false;
        boolean header = false;
        while (true) {
            double preview = buildReceipt(donation, tax, thanks, header).getCost();
            int choice = view.showDecoratorMenu(donation.getId(), tax, thanks, header, preview);
            if (choice == 1) tax = !tax;
            else if (choice == 2) thanks = !thanks;
            else if (choice == 3) header = !header;
            else if (choice == 4) break;
            else {
                view.showInfo("Receipt generation cancelled.");
                return;
            }
        }

        Receipt receipt = buildReceipt(donation, tax, thanks, header);
        manager.storeReceipt(donation.getId(), receipt);
        view.displayReceipt(receipt.getDescription(), receipt.getCost());

        List<String> applied = new ArrayList<>();
        if (tax) applied.add("TaxDeduction");
        if (thanks) applied.add("ThankYouMessage");
        if (header) applied.add("OrganizationHeader");
        logger.log("RECEIPT", "Receipt generated for donation #" + donation.getId() + " decorators="
                + (applied.isEmpty() ? "none" : String.join("+", applied))
                + String.format(" cost=$%.2f", receipt.getCost()));
        view.showSuccess("Receipt saved for donation #" + donation.getId() + ".");
    }

    private void listReceipts() {
        List<String> rows = new ArrayList<>();
        for (Map.Entry<Integer, Receipt> e : manager.getAllReceipts().entrySet()) {
            Donation d = manager.findDonation(e.getKey());
            String donor = d == null ? "?" : d.getDonor().getName();
            rows.add(String.format("#%-9d %-22s $%.2f", e.getKey(), donor, e.getValue().getCost()));
        }
        view.displayReceiptList(rows);
        logger.log("RECEIPT", "Viewed generated receipts (" + rows.size() + ")");
    }

    private Receipt selectStoredReceipt() {
        if (manager.getAllReceipts().isEmpty()) {
            view.showError("No receipts generated yet. Use option 1 first.");
            return null;
        }
        listReceipts();
        Receipt receipt = manager.getReceipt(view.promptId("Donation ID of receipt: "));
        if (receipt == null) view.showError("No receipt for that donation.");
        return receipt;
    }

    private void viewReceipt() {
        Receipt receipt = selectStoredReceipt();
        if (receipt == null) return;
        view.displayReceipt(receipt.getDescription(), receipt.getCost());
        logger.log("RECEIPT", "Viewed a stored receipt");
    }

    private void sendReceiptEmail() {
        if (manager.getAllReceipts().isEmpty()) {
            view.showError("No receipts generated yet. Use option 1 first.");
            return;
        }
        listReceipts();
        int donationId = view.promptId("Donation ID of receipt to email: ");
        Receipt receipt = manager.getReceipt(donationId);
        Donation donation = manager.findDonation(donationId);
        if (receipt == null || donation == null) {
            view.showError("No receipt for that donation.");
            return;
        }
        Notification email = NotificationFactory.createNotification("EMAIL",
                donation.getDonor().getEmail(), receipt.getDescription());
        logger.log("FACTORY", "NotificationFactory created " + email.getClass().getSimpleName());
        view.displayNotification(email.send());
        logger.log("RECEIPT", "Receipt for donation #" + donationId + " emailed to " + donation.getDonor().getEmail());
        view.showSuccess("Receipt emailed to " + donation.getDonor().getEmail() + ".");
    }

    /** Persists every change through the JsonDatabase singleton. */
    private void saveData() {
        JsonDatabase db = JsonDatabase.getInstance();
        if (!db.save()) {
            view.showError("Could not save to database: " + db.getLastError());
        }
    }
}
