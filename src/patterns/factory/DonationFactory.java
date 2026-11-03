package patterns.factory;

import model.CheckDonation;
import model.Donation;
import model.Donor;
import model.InKindDonation;
import model.OnlineDonation;

import java.time.LocalDate;

/**
 * FACTORY pattern - the only place that decides which Donation subclass to instantiate.
 */
public final class DonationFactory {
    public static final String ONLINE = "ONLINE";
    public static final String CHECK = "CHECK";
    public static final String IN_KIND = "INKIND";

    private DonationFactory() { }

    /**
     * @param type    ONLINE, CHECK or INKIND
     * @param detail1 platform / check number / item description
     * @param detail2 transaction ref / bank name / condition
     */
    public static Donation createDonation(String type, int id, Donor donor, double amount, LocalDate date,
                                          String detail1, String detail2) {
        if (type == null) throw new IllegalArgumentException("Donation type is required");
        if (donor == null) throw new IllegalArgumentException("Donor is required");
        if (amount <= 0) throw new IllegalArgumentException("Amount must be positive");

        switch (type.trim().toUpperCase().replace("-", "").replace("_", "")) {
            case ONLINE:
                return new OnlineDonation(id, donor, amount, date, detail1, detail2);
            case CHECK:
                return new CheckDonation(id, donor, amount, date, detail1, detail2);
            case IN_KIND:
                return new InKindDonation(id, donor, amount, date, detail1, detail2);
            default:
                throw new IllegalArgumentException("Unknown donation type: " + type);
        }
    }
}
