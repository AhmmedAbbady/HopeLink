package patterns.facade;

import database.JsonDatabase;
import model.BasicReceipt;
import model.Donation;
import model.Donor;
import model.OrganizationHeaderDecorator;
import model.Receipt;
import model.ReceiptDecorator;
import model.TaxDeductionDecorator;
import model.ThankYouMessageDecorator;
import model.managers.DonationManager;
import patterns.factory.DonationFactory;
import patterns.singleton.SystemLogger;

import java.time.LocalDate;

/**
 * FACADE pattern - one simple entry point for the donation workflow.
 *
 * Behind each method are several subsystem classes: DonationFactory, DonationManager,
 * the receipt decorators and JsonDatabase. Callers do not need to know them.
 *
 * Every change is all-or-nothing: change memory, save the file, then tell the observers.
 * If the save fails, memory is put back, the observers hear nothing and an exception is thrown.
 * It is also the Receiver of the donation commands.
 */
public class DonationFacade {
    private final DonationManager manager;
    private final JsonDatabase database;
    private final SystemLogger logger = SystemLogger.getInstance();

    public DonationFacade(DonationManager manager, JsonDatabase database) {
        this.manager = manager;
        this.database = database;
    }

    // ---------------- donors ----------------
    public Donor addDonor(String name, String email, String phone, String address) {
        Donor[] added = new Donor[1];
        applyAndSave(
                () -> added[0] = manager.addDonor(name, email, phone, address),
                () -> manager.deleteDonor(added[0].getId()));
        return added[0];
    }

    /** Changes a donor and refreshes the receipts, because the thank-you message contains the name. */
    public Donor updateDonor(int id, String name, String email, String phone, String address) {
        Donor donor = findDonor(id);
        String oldName = donor.getName();
        String oldEmail = donor.getEmail();
        String oldPhone = donor.getPhone();
        String oldAddress = donor.getAddress();
        applyAndSave(
                () -> { manager.updateDonor(donor, name, email, phone, address); refreshReceiptsOfDonor(id); },
                () -> { manager.updateDonor(donor, oldName, oldEmail, oldPhone, oldAddress); refreshReceiptsOfDonor(id); });
        return donor;
    }

    /** Deletes a donor. Refused while the donor has donations, so financial records stay consistent. */
    public Donor deleteDonor(int id) {
        Donor donor = findDonor(id);
        int count = manager.getDonationsByDonor(id).size();
        if (count > 0) {
            throw new IllegalStateException(donor.getName() + " has " + count
                    + " donation record(s). Delete those donations first to keep financial records consistent.");
        }
        applyAndSave(
                () -> manager.deleteDonor(id),
                () -> manager.reinstateDonor(donor));
        return donor;
    }

    private Donor findDonor(int id) {
        Donor donor = manager.findDonor(id);
        if (donor == null) throw new IllegalArgumentException("Donor #" + id + " not found.");
        return donor;
    }

    // ---------------- donations ----------------
    public Donation recordDonation(String type, int donorId, double amount, LocalDate date,
                                   String detail1, String detail2) {
        Donor donor = findDonor(donorId);
        Donation.requireValid(amount, date);
        Donation donation = DonationFactory.createDonation(type, manager.reserveDonationId(),
                donor, amount, date, detail1, detail2);
        logger.log("FACTORY", "DonationFactory created " + donation.getClass().getSimpleName()
                + " #" + donation.getId());
        applyAndSave(
                () -> manager.addDonation(donation),
                () -> manager.deleteDonation(donation.getId()));
        return donation;
    }

    /** Changes amount and date, and refreshes the receipt so its tax amount stays correct. */
    public Donation updateDonation(int id, double amount, LocalDate date) {
        Donation donation = findDonation(id);
        Donation.requireValid(amount, date);
        double oldAmount = donation.getAmount();
        LocalDate oldDate = donation.getDate();
        applyAndSave(
                () -> { manager.updateDonation(donation, amount, date); refreshReceipt(donation); },
                () -> { manager.updateDonation(donation, oldAmount, oldDate); refreshReceipt(donation); });
        return donation;
    }

    /** Deletes the donation and its receipt. */
    public Donation deleteDonation(int id) {
        Donation donation = findDonation(id);
        Receipt receipt = manager.getReceipt(id);
        applyAndSave(
                () -> manager.deleteDonation(id),
                () -> putBack(donation, receipt));
        return donation;
    }

    /** Puts a deleted donation back: same object, same ID, and its receipt if it had one. */
    public Donation restoreDonation(Donation donation, Receipt receipt) {
        if (manager.findDonation(donation.getId()) != null) {
            throw new IllegalStateException("Donation #" + donation.getId() + " already exists.");
        }
        if (manager.findDonor(donation.getDonor().getId()) == null) {
            throw new IllegalStateException("Donation #" + donation.getId() + " cannot be restored because donor "
                    + donation.getDonor().getName() + " was deleted.");
        }
        applyAndSave(
                () -> putBack(donation, receipt),
                () -> manager.deleteDonation(donation.getId()));
        return donation;
    }

    public Donation findDonation(int id) {
        Donation donation = manager.findDonation(id);
        if (donation == null) throw new IllegalArgumentException("Donation #" + id + " not found.");
        return donation;
    }

    // ---------------- receipts ----------------
    /** Builds the decorated receipt, stores it and saves. */
    public Receipt generateReceipt(int donationId, boolean tax, boolean thanks, boolean header) {
        Donation donation = findDonation(donationId);
        Receipt old = manager.getReceipt(donationId);
        Receipt receipt = buildReceipt(donation, tax, thanks, header);
        applyAndSave(
                () -> manager.storeReceipt(donationId, receipt),
                () -> {
                    if (old == null) manager.removeReceipt(donationId);
                    else manager.storeReceipt(donationId, old);
                });
        return receipt;
    }

    /** Builds a receipt for display only. Nothing is stored. */
    public Receipt previewReceipt(int donationId, boolean tax, boolean thanks, boolean header) {
        return buildReceipt(findDonation(donationId), tax, thanks, header);
    }

    /** The stored receipt, or null if none was generated. */
    public Receipt getReceipt(int donationId) { return manager.getReceipt(donationId); }

    /** Rebuilds a donor's receipts with the current name. updateDonor() already does this. */
    public void refreshReceiptsOfDonor(int donorId) {
        for (Donation donation : manager.getDonationsByDonor(donorId)) refreshReceipt(donation);
    }

    // ---------------- helpers ----------------
    /** Runs a change and saves it. If anything fails, runs the rollback and throws. */
    private void applyAndSave(Runnable change, Runnable rollback) {
        manager.holdNotifications();
        boolean saved = false;
        try {
            change.run();
            saved = database.save();
            if (!saved) {
                rollback.run();
                throw new IllegalStateException("Nothing was changed because the data file could not be saved: "
                        + database.getLastError());
            }
        } finally {
            manager.releaseNotifications(saved); // observers are told only after a successful save
        }
    }

    private void putBack(Donation donation, Receipt receipt) {
        manager.reinstateDonation(donation);
        if (receipt != null) {
            manager.storeReceipt(donation.getId(), receipt);
            refreshReceipt(donation);
        }
    }

    /** DECORATOR pattern: wraps a BasicReceipt with the selected add-ons. */
    private Receipt buildReceipt(Donation donation, boolean tax, boolean thanks, boolean header) {
        Receipt receipt = new BasicReceipt(donation);
        if (tax) receipt = new TaxDeductionDecorator(receipt, donation.getAmount());
        if (thanks) receipt = new ThankYouMessageDecorator(receipt, donation.getDonor().getName());
        if (header) receipt = new OrganizationHeaderDecorator(receipt);
        return receipt;
    }

    /** Rebuilds a stored receipt with the same add-ons and the donation's current values. */
    private void refreshReceipt(Donation donation) {
        Receipt receipt = manager.getReceipt(donation.getId());
        if (receipt == null) return;
        boolean tax = false;
        boolean thanks = false;
        boolean header = false;
        while (receipt instanceof ReceiptDecorator) {
            if (receipt instanceof TaxDeductionDecorator) tax = true;
            if (receipt instanceof ThankYouMessageDecorator) thanks = true;
            if (receipt instanceof OrganizationHeaderDecorator) header = true;
            receipt = ((ReceiptDecorator) receipt).getWrapped();
        }
        manager.storeReceipt(donation.getId(), buildReceipt(donation, tax, thanks, header));
    }
}
