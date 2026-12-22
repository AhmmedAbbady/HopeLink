package controller;

import database.JsonDatabase;
import view.LogView;

/** CONTROLLER - System Log menu: always reads fresh from the SystemLogger singleton. */
public class LogController extends AbstractMenuController {
    private final LogView view;

    public LogController(LogView view) {
        this.view = view;
    }

    @Override
    protected int showMenu() { return view.showMenu(logger.getCount()); }

    /** Option 4 saves by itself so it can show the result; nothing else changes data. */
    @Override
    protected boolean handleChoice(int choice) {
        switch (choice) {
            case 1: view.displayLog("System Log - all entries", logger.getEntries()); break;
            case 2: view.displayLog("System Log - last 10 entries", logger.getRecent(10)); break;
            case 3:
                view.displayLookupTable();
                logger.log("SYSTEM", "Viewed CRUD lookup table");
                break;
            case 4:
                boolean saved = JsonDatabase.getInstance().save();
                logger.log("DATABASE", saved ? "Manual save completed" : "Manual save failed");
                view.displayDatabaseStatus(JsonDatabase.getInstance().getStatusLines(), saved);
                break;
            default: break;
        }
        return false;
    }
}
