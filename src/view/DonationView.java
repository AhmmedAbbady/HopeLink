package view;

import model.Donation;
import model.Donor;

import java.time.LocalDate;
import java.util.Iterator;
import java.util.List;

/** VIEW - console screens for donors and donations. */
public class DonationView {
    public static final double MAX_AMOUNT = 10_000_000;

    public int showMenu() {
        ConsoleIO.header("DONATIONS - Donor & Donation Management");
        System.out.println(" 1. Add new donor");
        System.out.println(" 2. View donor list");
        System.out.println(" 3. Edit donor info");
        System.out.println(" 4. Delete donor");
        System.out.println(" 5. Record donation (type chosen -> DonationFactory)");
        System.out.println(" 6. View donations");
        System.out.println(" 7. Edit donation");
        System.out.println(" 8. Delete donation");
        System.out.println(" 9. Donor giving history");
        System.out.println("10. Undo last donation action (Command)");
        System.out.println(" 0. Back to main menu");
        return ConsoleIO.readInt("Choose an option: ", 0, 10);
    }

    /** @return {name, email, phone, address} */
    public String[] promptNewDonor() {
        ConsoleIO.header("Add New Donor");
        String name = ConsoleIO.readNonEmpty("Name    : ");
        String email = ConsoleIO.readEmail("Email   : ");
        String phone = ConsoleIO.readPhone("Phone   : ");
        String address = ConsoleIO.readNonEmpty("Address : ");
        return new String[]{name, email, phone, address};
    }

    /** @return {name, email, phone, address} with unchanged values kept. */
    public String[] promptEditDonor(Donor d) {
        ConsoleIO.header("Edit Donor #" + d.getId() + " (press Enter to keep current value)");
        String name = ConsoleIO.readOrKeep("Name   ", d.getName());
        String email = ConsoleIO.readEmailOrKeep("Email  ", d.getEmail());
        String phone = ConsoleIO.readPhoneOrKeep("Phone  ", d.getPhone());
        String address = ConsoleIO.readOrKeep("Address", d.getAddress());
        return new String[]{name, email, phone, address};
    }

    public int promptId(String prompt) {
        return ConsoleIO.readId(prompt);
    }

    public void displayDonors(List<Donor> donors) {
        ConsoleIO.printList("Donor List",
                String.format("%-4s %-20s %-26s %-14s %s", "ID", "Name", "Email", "Phone", "Address"), donors);
    }

    /** ITERATOR client: reads the donations only through hasNext() and next(). */
    public void displayDonations(Iterator<Donation> it) {
        ConsoleIO.header("Donations");
        if (!it.hasNext()) {
            System.out.println("  (no records)");
            return;
        }
        System.out.println(String.format("%-4s %-8s %-20s %11s  %-10s  %s",
                "ID", "Type", "Donor", "Amount", "Date", "Details"));
        int count = 0;
        while (it.hasNext()) {
            System.out.println(it.next());
            count++;
        }
        System.out.println("  " + count + " record(s)");
    }

    /** @return 1 = Online, 2 = Check, 3 = In-kind */
    public int promptDonationType() {
        System.out.println("Donation type:");
        System.out.println("  1. Online donation");
        System.out.println("  2. Check donation");
        System.out.println("  3. In-kind donation (goods)");
        return ConsoleIO.readInt("Choose type: ", 1, 3);
    }

    public double promptAmount(String label) {
        return ConsoleIO.readPositiveDouble(label + ": ", MAX_AMOUNT);
    }

    public LocalDate promptDate(String label) {
        return ConsoleIO.readDate(label);
    }

    public String[] promptDonationDetails(String label1, String label2) {
        String d1 = ConsoleIO.readNonEmpty(label1 + ": ");
        String d2 = ConsoleIO.readNonEmpty(label2 + ": ");
        return new String[]{d1, d2};
    }

    public double promptAmountOrKeep(double current) {
        return ConsoleIO.readPositiveDoubleOrKeep("Amount", current, MAX_AMOUNT);
    }

    public LocalDate promptDateOrKeep(LocalDate current) {
        return ConsoleIO.readDateOrKeep("Date", current);
    }

    public void showEditDonationHeader(Donation d) {
        ConsoleIO.header("Edit Donation #" + d.getId() + " - " + d.getType()
                + " (type cannot change; press Enter to keep current value)");
    }

    public void displayDonorHistory(Donor donor, Iterator<Donation> donations, int count, double total) {
        displayDonations(donations);
        System.out.println(String.format("  Donor: %s | Donations: %d | Total given: $%,.2f",
                donor.getName(), count, total));
    }

    public boolean confirm(String question) { return ConsoleIO.confirm(question); }

    public void showSuccess(String message) { ConsoleIO.success(message); }

    public void showError(String message) { ConsoleIO.error(message); }

    public void showInfo(String message) { ConsoleIO.info(message); }
}
