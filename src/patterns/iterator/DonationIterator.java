package patterns.iterator;

import model.Donation;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * ITERATOR pattern - ConcreteIterator.
 * Walks through donations one at a time with hasNext() / next(), so the code that reads them
 * (DonationView) never sees the list inside DonationManager.
 * It works on a snapshot (a copy of the list taken when the iterator is created),
 * so adding or deleting donations while someone is reading cannot break the loop.
 */
public class DonationIterator implements Iterator<Donation> {
    private final List<Donation> snapshot;
    private int index = 0;

    public DonationIterator(List<Donation> donations) {
        this.snapshot = new ArrayList<>(donations);
    }

    @Override
    public boolean hasNext() {
        return index < snapshot.size();
    }

    @Override
    public Donation next() {
        if (!hasNext()) throw new NoSuchElementException("No more donations");
        return snapshot.get(index++);
    }

    /** Reading only: donations are removed through DonationManager, not through the iterator. */
    @Override
    public void remove() {
        throw new UnsupportedOperationException("Use DonationManager to delete donations");
    }
}
