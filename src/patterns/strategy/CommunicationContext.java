package patterns.strategy;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** STRATEGY pattern - Context: holds the currently selected strategy and delegates sending to it. */
public class CommunicationContext {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private CommunicationStrategy strategy;
    private final List<String> history = new ArrayList<>();

    public void setStrategy(CommunicationStrategy strategy) {
        this.strategy = strategy;
    }

    public CommunicationStrategy getStrategy() { return strategy; }

    public boolean hasStrategy() { return strategy != null; }

    public String send(String recipient, String message) {
        if (strategy == null) {
            throw new IllegalStateException("No communication strategy selected");
        }
        String output = strategy.send(recipient, message);
        history.add(String.format("[%s] %-12s -> %-28s \"%s\"", LocalDateTime.now().format(FORMAT),
                strategy.getChannelName(), recipient, message.length() > 40 ? message.substring(0, 37) + "..." : message));
        return output;
    }

    public List<String> getHistory() { return Collections.unmodifiableList(history); }
}
