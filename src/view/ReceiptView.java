package view;

import model.Donation;

import java.util.List;

/** VIEW - console screens for the decorated receipt builder. */
public class ReceiptView {

    public int showMenu() {
        ConsoleIO.header("RECEIPTS - Decorator Pattern");
        System.out.println(" 1. Generate decorated receipt for a donation");
        System.out.println(" 2. View generated receipts");
        System.out.println(" 3. View a receipt");
        System.out.println(" 4. Send receipt email to donor");
        System.out.println(" 0. Back to main menu");
        return ConsoleIO.readInt("Choose an option: ", 0, 4);
    }

    public void displayDonations(List<Donation> donations) {
        ConsoleIO.printList("Donations",
                String.format("%-4s %-8s %-20s %11s  %-10s  %s", "ID", "Type", "Donor", "Amount", "Date", "Details"),
                donations);
    }

    public int promptId(String prompt) { return ConsoleIO.readId(prompt); }

    /**
     * Shows the decorator toggles.
     * @return 1-3 toggle a decorator, 4 generate, 0 cancel
     */
    public int showDecoratorMenu(int donationId, boolean tax, boolean thanks, boolean header, double previewCost) {
        ConsoleIO.header("Receipt builder for donation #" + donationId
                + "   (estimated processing cost: $" + String.format("%.2f", previewCost) + ")");
        System.out.println(" 1. [" + (tax ? "X" : " ") + "] Tax deduction statement     (+$2.00)");
        System.out.println(" 2. [" + (thanks ? "X" : " ") + "] Thank-you message           (+$0.50)");
        System.out.println(" 3. [" + (header ? "X" : " ") + "] Organization header         (+$0.75)");
        System.out.println(" 4. Generate receipt");
        System.out.println(" 0. Cancel");
        return ConsoleIO.readInt("Toggle 1-3, or 4 to generate: ", 0, 4);
    }

    public void displayReceipt(String description, double cost) {
        System.out.println();
        System.out.println(description);
        System.out.println("----------------------------------------------");
        System.out.println(String.format("Receipt processing cost: $%.2f", cost));
    }

    /** Each line is pre-built text "donationId | donor | cost". */
    public void displayReceiptList(List<String> rows) {
        ConsoleIO.printList("Generated Receipts", String.format("%-10s %-22s %s", "Donation", "Donor", "Cost"), rows);
    }

    public void displayNotification(String output) {
        System.out.println(output);
    }

    public void showSuccess(String message) { ConsoleIO.success(message); }

    public void showError(String message) { ConsoleIO.error(message); }

    public void showInfo(String message) { ConsoleIO.info(message); }
}
