package model;

import java.time.LocalDate;

/** Goods donated instead of money; amount holds the estimated value. */
public class InKindDonation extends Donation {
    private final String itemDescription;
    private final String condition;

    public InKindDonation(int id, Donor donor, double estimatedValue, LocalDate date,
                          String itemDescription, String condition) {
        super(id, donor, estimatedValue, date);
        this.itemDescription = itemDescription;
        this.condition = condition;
    }

    public String getItemDescription() { return itemDescription; }
    public String getCondition() { return condition; }

    @Override
    public String getType() { return "IN-KIND"; }

    @Override
    public String getDetails() { return itemDescription + " [" + condition + "] (est. value)"; }

    @Override
    public String toString() { return formatRow("IN-KIND", getDetails()); }
}
