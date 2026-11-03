package model;

import java.time.LocalDate;

public class OnlineDonation extends Donation {
    private final String paymentPlatform;
    private final String transactionRef;

    public OnlineDonation(int id, Donor donor, double amount, LocalDate date,
                          String paymentPlatform, String transactionRef) {
        super(id, donor, amount, date);
        this.paymentPlatform = paymentPlatform;
        this.transactionRef = transactionRef;
    }

    public String getPaymentPlatform() { return paymentPlatform; }
    public String getTransactionRef() { return transactionRef; }

    @Override
    public String getType() { return "ONLINE"; }

    @Override
    public String getDetails() { return "via " + paymentPlatform + " (ref " + transactionRef + ")"; }

    @Override
    public String toString() { return formatRow("ONLINE", getDetails()); }
}
