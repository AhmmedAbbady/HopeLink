package view;

/** VIEW - top-level HopeLink menu. */
public class MainMenuView {

    public void showWelcome(String dataStatus) {
        System.out.println();
        System.out.println("================================================================================");
        System.out.println("            HOPELINK - Non-Profit Organization Management System");
        System.out.println("                         Phase 1 - Console Edition");
        System.out.println("================================================================================");
        System.out.println("  " + dataStatus.replace("\n", "\n  "));
    }

    public int showMenu(int logEntryCount) {
        ConsoleIO.header("MAIN MENU");
        System.out.println(" 1. Donations       (Donor CRUD, record donation via Factory)");
        System.out.println(" 2. Receipts        (Decorator: build decorated receipts, email them)");
        System.out.println(" 3. Volunteers      (Volunteer CRUD, tasks, assignments with hours)");
        System.out.println(" 4. Events          (Event CRUD, registration, attendance - Observer demo)");
        System.out.println(" 5. Beneficiaries   (Beneficiary CRUD, resource distribution)");
        System.out.println(" 6. Communication   (Strategy: Email / SMS / Social Media)");
        System.out.println(" 7. System Log      (Singleton logger - " + logEntryCount + " entries) + CRUD Lookup Table");
        System.out.println(" 0. Exit");
        return ConsoleIO.readInt("Choose an option: ", 0, 7);
    }

    public void showGoodbye() {
        System.out.println();
        System.out.println("Thank you for using HopeLink. Goodbye!");
    }
}
