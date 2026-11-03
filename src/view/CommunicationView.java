package view;

import java.util.List;

/** VIEW - console screens for the Strategy-based communication module. */
public class CommunicationView {

    public int showMenu(String currentStrategy) {
        ConsoleIO.header("COMMUNICATION - Strategy Pattern   (current strategy: " + currentStrategy + ")");
        System.out.println(" 1. Select communication strategy");
        System.out.println(" 2. Send message to a recipient");
        System.out.println(" 3. Broadcast to a group (donors / volunteers / beneficiaries)");
        System.out.println(" 4. View sent message history");
        System.out.println(" 0. Back to main menu");
        return ConsoleIO.readInt("Choose an option: ", 0, 4);
    }

    /** @return 1 = Email, 2 = SMS, 3 = Social Media */
    public int promptStrategy() {
        System.out.println("Select strategy:");
        System.out.println("  1. Email");
        System.out.println("  2. SMS");
        System.out.println("  3. Social Media");
        return ConsoleIO.readInt("Strategy: ", 1, 3);
    }

    /** @return 1 = donors, 2 = volunteers, 3 = beneficiaries */
    public int promptGroup() {
        System.out.println("Send to:");
        System.out.println("  1. All donors");
        System.out.println("  2. All volunteers");
        System.out.println("  3. All beneficiaries");
        return ConsoleIO.readInt("Group: ", 1, 3);
    }

    public String promptRecipient(String hint) { return ConsoleIO.readNonEmpty("Recipient (" + hint + "): "); }

    public String promptMessage() { return ConsoleIO.readNonEmpty("Message: "); }

    public void displaySendResult(String output) { System.out.println("  " + output.replace("\n", "\n  ")); }

    public void displayHistory(List<String> history) {
        ConsoleIO.printList("Sent Message History", String.format("%-10s %-12s    %-28s %s", "Time", "Channel", "Recipient", "Message"), history);
    }

    public void showSuccess(String message) { ConsoleIO.success(message); }

    public void showError(String message) { ConsoleIO.error(message); }

    public void showInfo(String message) { ConsoleIO.info(message); }
}
