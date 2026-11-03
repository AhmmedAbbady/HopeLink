package model;

/** DECORATOR pattern - abstract Decorator that wraps another Receipt. */
public abstract class ReceiptDecorator implements Receipt {
    protected final Receipt wrapped;

    protected ReceiptDecorator(Receipt wrapped) {
        if (wrapped == null) throw new IllegalArgumentException("Wrapped receipt cannot be null");
        this.wrapped = wrapped;
    }

    /** The receipt this decorator wraps (lets the database see which decorators were applied). */
    public Receipt getWrapped() { return wrapped; }

    @Override
    public String getDescription() { return wrapped.getDescription(); }

    @Override
    public double getCost() { return wrapped.getCost(); }
}
