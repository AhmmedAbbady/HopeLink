package controller;

import database.JsonDatabase;
import patterns.singleton.SystemLogger;
import view.ConsoleIO;

import java.util.ArrayList;
import java.util.List;

/**
 * TEMPLATE METHOD pattern - AbstractClass.
 * run() is the template method: it is final, so every menu runs the same steps in the same order:
 *   showMenu() -> stop if the user chose 0 (Back) -> handleChoice(choice) -> afterAction(changed) -> repeat.
 * Each menu controller (a ConcreteClass) fills in the two abstract steps.
 * afterAction() is a hook with a default: it saves only when the action really changed data, so a cancelled
 * action or an edit that keeps every value does not replace the file and its backup. If saving fails,
 * the action is undone, so the data in memory always matches the file.
 * whenSaved() keeps an action's success message until the save has worked, so an undone action never says [OK].
 * onOpen() / onClose() are optional hooks for work before the loop starts and after it ends.
 */
public abstract class AbstractMenuController {
    protected final SystemLogger logger = SystemLogger.getInstance();
    private String before; // the data as it was before the current action
    private final List<Runnable> afterSave = new ArrayList<>(); // success messages waiting for the save

    /** The template method. final = subclasses cannot change the order of the steps. */
    public final void run() {
        if (!onOpen()) return;
        while (true) {
            int choice = showMenu();
            if (choice == 0) break;
            afterSave.clear();
            before = JsonDatabase.getInstance().snapshot();
            boolean changed = handleChoice(choice);
            afterAction(changed);
        }
        onClose();
    }

    /** Step 1 (abstract): show the menu and return the user's choice. 0 means Back. */
    protected abstract int showMenu();

    /** Step 2 (abstract): do the chosen action. Return true if it may have changed data that still needs saving. */
    protected abstract boolean handleChoice(int choice);

    /** Hook: by default saves the data after an action that changed it, or undoes the action if saving fails. */
    protected void afterAction(boolean changed) {
        JsonDatabase db = JsonDatabase.getInstance();
        boolean needsSave = changed && !db.snapshot().equals(before);   // false: cancelled, refused or nothing edited
        if (needsSave && !db.save()) {
            db.rollback(before);
            ConsoleIO.error("Could not save to database, so the last action was undone: " + db.getLastError());
            return;
        }
        for (Runnable message : afterSave) message.run();
    }

    /** For success messages, log lines and alerts: they run after the save, or never if the save fails. */
    protected final void whenSaved(Runnable message) { afterSave.add(message); }

    /** Hook: runs once before the menu loop. Return false to not open the menu. */
    protected boolean onOpen() { return true; }

    /** Hook: runs once after the user leaves the menu. */
    protected void onClose() { }
}
