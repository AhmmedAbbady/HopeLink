package patterns.singleton;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * SINGLETON pattern - one shared in-memory log for the whole application.
 * Every controller and observer writes here; the System Log menu reads from here.
 */
public final class SystemLogger {
    private static SystemLogger instance;
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final List<String> entries = new ArrayList<>();

    private SystemLogger() {
        // private constructor prevents "new SystemLogger()" from outside
    }

    public static synchronized SystemLogger getInstance() {
        if (instance == null) {
            instance = new SystemLogger();
        }
        return instance;
    }

    public void log(String message) {
        log("GENERAL", message);
    }

    public synchronized void log(String source, String message) {
        entries.add(String.format("[%s] [%-13s] %s", LocalDateTime.now().format(FORMAT), source, message));
    }

    public synchronized List<String> getEntries() {
        return Collections.unmodifiableList(new ArrayList<>(entries));
    }

    public synchronized List<String> getRecent(int count) {
        int from = Math.max(0, entries.size() - count);
        return Collections.unmodifiableList(new ArrayList<>(entries.subList(from, entries.size())));
    }

    public synchronized int getCount() {
        return entries.size();
    }
}
