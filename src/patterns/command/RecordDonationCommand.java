package patterns.command;

import model.Donation;
import patterns.facade.DonationFacade;

import java.time.LocalDate;

/** COMMAND pattern - ConcreteCommand: records a donation. Undo deletes it again. */
public class RecordDonationCommand implements Command {
    private final DonationFacade receiver;
    private final String type;
    private final int donorId;
    private final double amount;
    private final LocalDate date;
    private final String detail1;
    private final String detail2;
    private Donation result;

    public RecordDonationCommand(DonationFacade receiver, String type, int donorId, double amount,
                                 LocalDate date, String detail1, String detail2) {
        this.receiver = receiver;
        this.type = type;
        this.donorId = donorId;
        this.amount = amount;
        this.date = date;
        this.detail1 = detail1;
        this.detail2 = detail2;
    }

    @Override
    public void execute() {
        result = receiver.recordDonation(type, donorId, amount, date, detail1, detail2);
    }

    @Override
    public void undo() {
        if (receiver.getReceipt(result.getId()) != null) {
            throw new IllegalStateException("Donation #" + result.getId()
                    + " already has a receipt, so recording it cannot be undone.");
        }
        receiver.deleteDonation(result.getId());
    }

    /** The recorded donation, or null before execute(). */
    public Donation getResult() { return result; }

    @Override
    public String toString() { return "record donation" + (result == null ? "" : " #" + result.getId()); }
}
