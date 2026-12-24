package model;

import java.time.LocalDate;

/**
 * Abstract donation. Concrete subclasses are created only through DonationFactory.
 */
public abstract class Donation {
    private final int id;
    private final Donor donor;
    private double amount;
    private LocalDate date;

    protected Donation(int id, Donor donor, double amount, LocalDate date) {
        requireValid(amount, date);
        this.id = id;
        this.donor = donor;
        this.amount = amount;
        this.date = date;
    }

    public int getId() { return id; }
    public Donor getDonor() { return donor; }
    public double getAmount() { return amount; }
    public void setAmount(double amount) {
        requireValid(amount, date);
        this.amount = amount;
    }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) {
        requireValid(amount, date);
        this.date = date;
    }

    /** The one rule for every donation: a positive, finite amount and a date. */
    public static void requireValid(double amount, LocalDate date) {
        if (!(amount > 0) || Double.isInfinite(amount)) throw new IllegalArgumentException("Amount must be positive.");
        if (date == null) throw new IllegalArgumentException("Date is required.");
    }

    /** Short type code: ONLINE, CHECK, IN-KIND. */
    public abstract String getType();

    /** Type-specific details (platform, check number, item...). */
    public abstract String getDetails();

    /** Formats the common columns; subclasses pass their own type and details. */
    protected String formatRow(String type, String details) {
        return String.format("#%-3d %-8s %-20s $%,10.2f  %-10s  %s",
                id, type, donor.getName(), amount, date, details);
    }
}
