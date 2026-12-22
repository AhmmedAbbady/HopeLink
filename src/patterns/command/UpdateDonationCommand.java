package patterns.command;

import model.Donation;
import patterns.facade.DonationFacade;

import java.time.LocalDate;

/** COMMAND pattern - ConcreteCommand: edits amount and date. Undo puts the old values back. */
public class UpdateDonationCommand implements Command {
    private final DonationFacade receiver;
    private final int donationId;
    private final double newAmount;
    private final LocalDate newDate;
    private double oldAmount;
    private LocalDate oldDate;
    private Donation result;

    public UpdateDonationCommand(DonationFacade receiver, int donationId, double newAmount, LocalDate newDate) {
        this.receiver = receiver;
        this.donationId = donationId;
        this.newAmount = newAmount;
        this.newDate = newDate;
    }

    @Override
    public void execute() {
        Donation donation = receiver.findDonation(donationId);
        oldAmount = donation.getAmount();
        oldDate = donation.getDate();
        result = receiver.updateDonation(donationId, newAmount, newDate);
    }

    /** Uses updateDonation() again, so the receipt is refreshed with the old amount too. */
    @Override
    public void undo() { receiver.updateDonation(donationId, oldAmount, oldDate); }

    /** The updated donation, or null before execute(). */
    public Donation getResult() { return result; }

    @Override
    public String toString() { return "edit donation #" + donationId; }
}
