package patterns.command;

/** COMMAND pattern - Command interface: one user action that can be run and reversed. */
public interface Command {
    /** Runs the action. Throws an exception if it fails, and then nothing has changed. */
    void execute();

    /** Reverses the action. Throws an exception if that is refused, and then nothing has changed. */
    void undo();
}
