package view;

import model.UserAccount;

/** VIEW - top-level HopeLink menu. */
public class MainMenuView {

    public void showWelcome(String dataStatus) {
        System.out.println();
        System.out.println("================================================================================");
        System.out.println("            HOPELINK - Non-Profit Organization Management System");
        System.out.println("                         Phase 2 - Console Edition");
        System.out.println("================================================================================");
        System.out.println("  " + dataStatus.replace("\n", "\n  "));
        System.out.println("  [i] Email, SMS and social-media messages are SIMULATED: they are printed here, nothing is sent.");
    }

    public int showMenu(int logEntryCount, UserAccount user) {
        ConsoleIO.header("MAIN MENU" + (user == null ? "" : "   -   logged in as " + user.getUsername()
                + " (" + user.getRole() + ")"));
        System.out.println(" 1. Donations       (Donor CRUD, donations via Command + Facade, undo)");
        System.out.println(" 2. Receipts        (Decorator: build decorated receipts, email them)");
        System.out.println(" 3. Volunteers      (Volunteer CRUD, tasks, hours, certificates)");
        System.out.println(" 4. Events          (Event CRUD, State, tickets, reminders - Observer demo)");
        System.out.println(" 5. Beneficiaries   (Beneficiary CRUD, distributions, program impact)");
        System.out.println(" 6. Communication   (Strategy: Email / SMS / Social Media)");
        System.out.println(" 7. System Log      (Singleton logger - " + logEntryCount + " entries) + CRUD Lookup Table");
        System.out.println(" 8. Admin control panel (user accounts - admins only, Proxy)");
        System.out.println(" 9. Logout");
        System.out.println(" 0. Exit");
        return ConsoleIO.readInt("Choose an option: ", 0, 9);
    }

    public void showSaveError(String error) { ConsoleIO.error("Could not save to database: " + error); }

    public void showGoodbye() {
        System.out.println();
        System.out.println("Thank you for using HopeLink. Goodbye!");
    }
}
