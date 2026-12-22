package patterns.command;

/**
 * COMMAND pattern - Invoker. Runs commands without knowing what they do, and remembers
 * the last SUCCESSFUL one so it can be undone (one level).
 */
public class CommandInvoker {
    private Command current;
    private Command lastCommand;

    public void setCommand(Command command) { this.current = command; }

    /** Runs the current command. If it throws, lastCommand is left as it was. */
    public void execute() {
        if (current == null) throw new IllegalStateException("No command to execute");
        Command command = current;
        current = null;
        command.execute();
        lastCommand = command; // reached only when execute() did not throw
    }

    /**
     * Reverses the last successful command.
     * @return false if there is nothing to undo
     */
    public boolean undo() {
        if (lastCommand == null) return false;
        lastCommand.undo();
        lastCommand = null; // reached only when undo() did not throw
        return true;
    }

    /** Text such as "record donation #4", or null when there is nothing to undo. */
    public String describeLast() { return lastCommand == null ? null : lastCommand.toString(); }

    public void clearHistory() {
        current = null;
        lastCommand = null;
    }
}
