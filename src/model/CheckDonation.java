package model;

import java.time.LocalDate;

public class CheckDonation extends Donation {
    private final String checkNumber;
    private final String bankName;

    public CheckDonation(int id, Donor donor, double amount, LocalDate date,
                         String checkNumber, String bankName) {
        super(id, donor, amount, date);
        this.checkNumber = checkNumber;
        this.bankName = bankName;
    }

    public String getCheckNumber() { return checkNumber; }
    public String getBankName() { return bankName; }

    @Override
    public String getType() { return "CHECK"; }

    @Override
    public String getDetails() { return "check #" + checkNumber + " (" + bankName + ")"; }

    @Override
    public String toString() { return formatRow("CHECK", getDetails()); }
}
