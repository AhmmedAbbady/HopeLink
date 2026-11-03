package model;

/** DECORATOR pattern - prepends the organisation letterhead. */
public class OrganizationHeaderDecorator extends ReceiptDecorator {
    public static final double EXTRA_COST = 0.75;

    public OrganizationHeaderDecorator(Receipt wrapped) {
        super(wrapped);
    }

    @Override
    public String getDescription() {
        return "==============================================\n"
                + "        HOPELINK NON-PROFIT ORGANIZATION      \n"
                + "   12 Hope Street, Cairo | info@hopelink.org  \n"
                + "        Registered Charity No. HL-2026-001    \n"
                + "==============================================\n"
                + wrapped.getDescription();
    }

    @Override
    public double getCost() { return wrapped.getCost() + EXTRA_COST; }
}
