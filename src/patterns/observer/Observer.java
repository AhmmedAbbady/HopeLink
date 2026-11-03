package patterns.observer;

/** OBSERVER pattern - receives notifications from a Subject. */
public interface Observer {
    void update(String eventType, String message);
}
