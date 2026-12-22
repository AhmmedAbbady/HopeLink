package patterns.adapter;

/**
 * ADAPTER pattern - Target.
 * The one method ConsoleIO needs from any input source: the next line, or null at the end of input.
 */
public interface LineInput {
    /** @return the next line without the line break, or null when there is no more input */
    String readLine();
}
