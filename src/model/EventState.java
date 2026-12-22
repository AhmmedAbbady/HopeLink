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

    /** Saved in the JSON file and shown on screen: SCHEDULED, ACTIVE or COMPLETED. */
    String name();
}
