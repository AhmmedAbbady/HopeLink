package model;

/** DECORATOR pattern - appends a personalised thank-you message. */
public class ThankYouMessageDecorator extends ReceiptDecorator {
    public static final double EXTRA_COST = 0.50;
    private final String donorName;

    public ThankYouMessageDecorator(Receipt wrapped, String donorName) {
        super(wrapped);
        this.donorName = donorName;
    }

    @Override
    public String getDescription() {
        return wrapped.getDescription() + "\n"
                + "--- THANK YOU ---\n"
                + "Dear " + donorName + ", thank you for your generosity.\n"
                + "Your support helps HopeLink reach families in need.";
    }

    @Override
    public double getCost() { return wrapped.getCost() + EXTRA_COST; }
}
