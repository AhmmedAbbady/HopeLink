package model;

/** DECORATOR pattern - adds a tax-deduction statement. */
public class TaxDeductionDecorator extends ReceiptDecorator {
    public static final double EXTRA_COST = 2.00;
    private final double deductibleAmount;

    public TaxDeductionDecorator(Receipt wrapped, double deductibleAmount) {
        super(wrapped);
        this.deductibleAmount = deductibleAmount;
    }

    @Override
    public String getDescription() {
        return wrapped.getDescription() + "\n"
                + "--- TAX DEDUCTION STATEMENT ---\n"
                + "Tax-deductible amount: $" + String.format("%,.2f", deductibleAmount) + "\n"
                + "No goods or services were provided in exchange for this contribution.";
    }

    @Override
    public double getCost() { return wrapped.getCost() + EXTRA_COST; }
}
