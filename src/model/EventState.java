package model;

/**
 * STATE pattern - State interface.
 * An event is SCHEDULED, then ACTIVE, then COMPLETED. Each state class decides which actions
 * are allowed in that state, so Event has no if/else on its status.
 * A rejected action throws IllegalStateException with a message for the user.
 */
public interface EventState {
    void register(Event event, Registration registration);

    void markAttendance(Event event, int registrationId, boolean attended);

    void start(Event event);

    void complete(Event event);

    // The rules on their own, so a menu can refuse before the user types anything.
    // Each throws the same exception as the action it belongs to, or does nothing if it is allowed.
    void checkRegistrationOpen(Event event);
    void checkAttendanceOpen(Event event);
    void checkRemindersAllowed(Event event);

    /** Saved in the JSON file and shown on screen: SCHEDULED, ACTIVE or COMPLETED. */
    String name();
}
