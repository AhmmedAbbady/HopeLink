package controller;

import database.JsonDatabase;
import patterns.singleton.SystemLogger;
import view.ConsoleIO;

/**
 * TEMPLATE METHOD pattern - AbstractClass.
 * run() is the template method: it is final, so every menu runs the same steps in the same order:
 *   showMenu() -> stop if the user chose 0 (Back) -> handleChoice(choice) -> afterAction(changed) -> repeat.
 * Each menu controller (a ConcreteClass) fills in the two abstract steps.
 * afterAction() is a hook with a default: it saves only when the action changed data.
 * onOpen() / onClose() are optional hooks for work before the loop starts and after it ends.
 */
public abstract class AbstractMenuController {
    protected final SystemLogger logger = SystemLogger.getInstance();

    /** The template method. final = subclasses cannot change the order of the steps. */
    public final void run() {
        if (!onOpen()) return;
        while (true) {
            int choice = showMenu();
            if (choice == 0) break;
            boolean changed = handleChoice(choice);
            afterAction(changed);
        }
        onClose();
    }

    /** Step 1 (abstract): show the menu and return the user's choice. 0 means Back. */
    protected abstract int showMenu();

    /** Step 2 (abstract): do the chosen action. Return true if it changed data that still needs saving. */
    protected abstract boolean handleChoice(int choice);

    /** Hook: by default saves the data after an action that changed it. */
    protected void afterAction(boolean changed) {
        if (!changed) return;
        JsonDatabase db = JsonDatabase.getInstance();
        if (!db.save()) {
            ConsoleIO.error("Could not save to database: " + db.getLastError());
        }
    }

    /** Hook: runs once before the menu loop. Return false to not open the menu. */
    protected boolean onOpen() { return true; }

    /** Hook: runs once after the user leaves the menu. */
    protected void onClose() { }
}
