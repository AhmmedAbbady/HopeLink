package model;

/** DECORATOR pattern - Concrete Component: a plain receipt for one donation. */
public class BasicReceipt implements Receipt {
    public static final double BASE_COST = 1.00;
    private final Donation donation;

    public BasicReceipt(Donation donation) {
        this.donation = donation;
    }

    public Donation getDonation() { return donation; }

    @Override
    public String getDescription() {
        Donor d = donation.getDonor();
        return "RECEIPT No. R-" + String.format("%04d", donation.getId()) + "\n"
                + "Donor    : " + d.getName() + " <" + d.getEmail() + ">\n"
                + "Address  : " + d.getAddress() + "\n"
                + "Donation : " + donation.getType() + " - " + donation.getDetails() + "\n"
                + "Amount   : $" + String.format("%,.2f", donation.getAmount()) + "\n"
                + "Date     : " + donation.getDate();
    }

    @Override
    public double getCost() { return BASE_COST; }
}
