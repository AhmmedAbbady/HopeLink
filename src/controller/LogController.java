package controller;

import database.JsonDatabase;
import patterns.singleton.SystemLogger;
import view.LogView;

/** CONTROLLER - System Log menu: always reads fresh from the SystemLogger singleton. */
public class LogController {
    private final LogView view;
    private final SystemLogger logger = SystemLogger.getInstance();

    public LogController(LogView view) {
        this.view = view;
    }

    public void run() {
        boolean back = false;
        while (!back) {
            switch (view.showMenu(logger.getCount())) {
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
                default: back = true; break;
            }
        }
    }
}
