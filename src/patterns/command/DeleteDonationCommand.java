package patterns.command;

import model.Donation;
import model.Receipt;
import patterns.facade.DonationFacade;

/** COMMAND pattern - ConcreteCommand: deletes a donation. Undo puts it back with its ID and receipt. */
public class DeleteDonationCommand implements Command {
    private final DonationFacade receiver;
    private final int donationId;
    private Donation deleted;
    private Receipt oldReceipt; // null if the donation had no receipt

    public DeleteDonationCommand(DonationFacade receiver, int donationId) {
        this.receiver = receiver;
        this.donationId = donationId;
    }

    @Override
    public void execute() {
        oldReceipt = receiver.getReceipt(donationId); // read it first: deleting removes it
        deleted = receiver.deleteDonation(donationId);
    }

    @Override
    public void undo() { receiver.restoreDonation(deleted, oldReceipt); }

    /** The deleted donation, or null before execute(). */
    public Donation getResult() { return deleted; }

    @Override
    public String toString() { return "delete donation #" + donationId; }
}
