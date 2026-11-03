package model.managers;

import model.Donation;
import model.Donor;
import model.Receipt;
import patterns.observer.Observer;
import patterns.observer.Subject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** MODEL - in-memory store for donors, donations and generated receipts. OBSERVER Subject. */
public class DonationManager implements Subject {
    private final List<Donor> donors = new ArrayList<>();
    private final List<Donation> donations = new ArrayList<>();
    private final Map<Integer, Receipt> receipts = new LinkedHashMap<>();
    private final List<Observer> observers = new ArrayList<>();
    private int nextDonorId = 1;
    private int nextDonationId = 1;

    // ---------- Donor CRUD ----------
    public Donor addDonor(String name, String email, String phone, String address) {
        Donor donor = new Donor(nextDonorId++, name, email, phone, address);
        donors.add(donor);
        return donor;
    }

    public Donor findDonor(int id) {
        for (Donor d : donors) {
            if (d.getId() == id) return d;
        }
        return null;
    }

    public List<Donor> getAllDonors() { return Collections.unmodifiableList(donors); }

    public void updateDonor(Donor donor, String name, String email, String phone, String address) {
        donor.setName(name);
        donor.setEmail(email);
        donor.setPhone(phone);
        donor.setAddress(address);
    }

    public boolean deleteDonor(int id) {
        Donor donor = findDonor(id);
        return donor != null && donors.remove(donor);
    }

    // ---------- Donation CRUD ----------
    public int reserveDonationId() { return nextDonationId++; }

    public void addDonation(Donation donation) {
        donations.add(donation);
        notifyObservers("DONATION_RECORDED", String.format("%s donation #%d of $%,.2f from %s",
                donation.getType(), donation.getId(), donation.getAmount(), donation.getDonor().getName()));
    }

    public Donation findDonation(int id) {
        for (Donation d : donations) {
            if (d.getId() == id) return d;
        }
        return null;
    }

    public List<Donation> getAllDonations() { return Collections.unmodifiableList(donations); }

    public List<Donation> getDonationsByDonor(int donorId) {
        List<Donation> result = new ArrayList<>();
        for (Donation d : donations) {
            if (d.getDonor().getId() == donorId) result.add(d);
        }
        return result;
    }

    public void updateDonation(Donation donation, double amount, LocalDate date) {
        donation.setAmount(amount);
        donation.setDate(date);
        notifyObservers("DONATION_UPDATED", String.format("Donation #%d now $%,.2f on %s",
                donation.getId(), amount, date));
    }

    public boolean deleteDonation(int id) {
        Donation donation = findDonation(id);
        if (donation == null) return false;
        donations.remove(donation);
        receipts.remove(id);
        notifyObservers("DONATION_DELETED", String.format("Donation #%d ($%,.2f from %s) removed",
                id, donation.getAmount(), donation.getDonor().getName()));
        return true;
    }

    public double getTotalAmount() {
        double total = 0;
        for (Donation d : donations) total += d.getAmount();
        return total;
    }

    public double getTotalForDonor(int donorId) {
        double total = 0;
        for (Donation d : getDonationsByDonor(donorId)) total += d.getAmount();
        return total;
    }

    // ---------- Receipts ----------
    public void storeReceipt(int donationId, Receipt receipt) { receipts.put(donationId, receipt); }

    public Receipt getReceipt(int donationId) { return receipts.get(donationId); }

    public Map<Integer, Receipt> getAllReceipts() { return Collections.unmodifiableMap(receipts); }

    // ---------- Persistence support (used by JsonDatabase; does NOT notify observers) ----------
    public void clearAll() {
        donors.clear();
        donations.clear();
        receipts.clear();
        nextDonorId = 1;
        nextDonationId = 1;
    }

    public void restoreDonor(Donor donor) {
        donors.add(donor);
        nextDonorId = Math.max(nextDonorId, donor.getId() + 1);
    }

    public void restoreDonation(Donation donation) {
        donations.add(donation);
        nextDonationId = Math.max(nextDonationId, donation.getId() + 1);
    }

    public Map<String, Integer> getNextIds() {
        Map<String, Integer> ids = new LinkedHashMap<>();
        ids.put("donor", nextDonorId);
        ids.put("donation", nextDonationId);
        return ids;
    }

    /** Never moves a counter backwards, so deleted IDs are not reused. */
    public void restoreNextIds(Map<String, Integer> ids) {
        if (ids.containsKey("donor")) nextDonorId = Math.max(nextDonorId, ids.get("donor"));
        if (ids.containsKey("donation")) nextDonationId = Math.max(nextDonationId, ids.get("donation"));
    }

    // ---------- Subject ----------
    @Override
    public void registerObserver(Observer observer) {
        if (observer != null && !observers.contains(observer)) observers.add(observer);
    }

    @Override
    public void removeObserver(Observer observer) { observers.remove(observer); }

    @Override
    public void notifyObservers(String eventType, String message) {
        for (Observer o : new ArrayList<>(observers)) {
            o.update(eventType, message);
        }
    }
}
