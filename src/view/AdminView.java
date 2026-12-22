package view;

import model.Role;
import model.UserAccount;

import java.util.List;

/** VIEW - admin control panel screens (user accounts and system overview). */
public class AdminView {

    public int showMenu(String adminName) {
        ConsoleIO.header("ADMIN CONTROL PANEL (Proxy: every action is checked) - " + adminName);
        System.out.println(" 1. View user accounts");
        System.out.println(" 2. Create user account");
        System.out.println(" 3. Change role / enable / disable account");
        System.out.println(" 4. Reset password");
        System.out.println(" 5. Delete user account");
        System.out.println(" 6. System overview (records and data file)");
        System.out.println(" 0. Back to main menu");
        return ConsoleIO.readInt("Choose an option: ", 0, 6);
    }

    public void displayAccounts(List<UserAccount> accounts) {
        ConsoleIO.printList("User Accounts",
                String.format("%-4s %-20s %-6s %s", "ID", "Username", "Role", "Status"), accounts);
    }

    public int promptId(String prompt) { return ConsoleIO.readId(prompt); }

    public String promptUsername() { return ConsoleIO.readNonEmpty("Username (3-20 letters, digits, _ or .): "); }

    /** Asks twice; returns null if the two entries differ. */
    public String promptNewPassword() {
        String p1 = ConsoleIO.readPassword("Password (min 6 characters): ");
        String p2 = ConsoleIO.readPassword("Repeat password            : ");
        return p1.equals(p2) ? p1 : null;
    }

    public Role promptRole() {
        System.out.println("Role:  1. ADMIN   2. STAFF");
        return ConsoleIO.readInt("Choose role: ", 1, 2) == 1 ? Role.ADMIN : Role.STAFF;
    }

    public Role promptRoleOrKeep(Role current) {
        System.out.println("Role:  1. ADMIN   2. STAFF   (Enter = keep " + current + ")");
        while (true) {
            String s = ConsoleIO.readLine("Choose role: ");
            if (s.isEmpty()) return current;
            if (s.equals("1")) return Role.ADMIN;
            if (s.equals("2")) return Role.STAFF;
            ConsoleIO.error("Please enter 1, 2 or press Enter.");
        }
    }

    public boolean promptActive(boolean current) {
        return ConsoleIO.confirm("Account active? (currently " + (current ? "active" : "disabled") + ")");
    }

    public void displayOverview(List<String> lines) {
        ConsoleIO.header("System Overview");
        for (String line : lines) System.out.println("  " + line);
    }

    public boolean confirm(String question) { return ConsoleIO.confirm(question); }

    public void showSuccess(String message) { ConsoleIO.success(message); }

    public void showError(String message) { ConsoleIO.error(message); }

    public void showInfo(String message) { ConsoleIO.info(message); }
}
