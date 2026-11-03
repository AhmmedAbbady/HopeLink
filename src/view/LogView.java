package view;

import util.LookupTable;

import java.util.List;

/** VIEW - System Log screen (reads from the SystemLogger singleton via LogController). */
public class LogView {

    public int showMenu(int entryCount) {
        ConsoleIO.header("SYSTEM LOG - Singleton SystemLogger (" + entryCount + " entries)");
        System.out.println(" 1. View full system log (refresh)");
        System.out.println(" 2. View last 10 entries");
        System.out.println(" 3. View CRUD Lookup Table (Donations module)");
        System.out.println(" 4. Database status & save now (JSON - Singleton JsonDatabase)");
        System.out.println(" 0. Back to main menu");
        return ConsoleIO.readInt("Choose an option: ", 0, 4);
    }

    public void displayDatabaseStatus(List<String> lines, boolean saved) {
        ConsoleIO.header("JSON Database");
        for (String line : lines) {
            System.out.println("  " + line);
        }
        if (saved) ConsoleIO.success("All data saved to the JSON file.");
        else ConsoleIO.error("Save failed - see 'Last error' above.");
    }

    public void displayLog(String title, List<String> entries) {
        ConsoleIO.header(title);
        if (entries.isEmpty()) {
            System.out.println("  (log is empty)");
            return;
        }
        for (String entry : entries) {
            System.out.println(entry);
        }
        System.out.println("  " + entries.size() + " entr" + (entries.size() == 1 ? "y" : "ies") + " shown");
    }

    public void displayLookupTable() {
        ConsoleIO.header("CRUD Lookup Table - Donations Module");
        LookupTable.print();
    }
}
