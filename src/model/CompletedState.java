package model;

/** STATE pattern - ConcreteState. After the event: registrations and attendance are final. */
public class CompletedState implements EventState {
    public static final String NAME = "COMPLETED";

    private static IllegalStateException closed(Event event) {
        return new IllegalStateException("Event #" + event.getId()
                + " is completed. Registrations and attendance can no longer change.");
    }

    @Override
    public void register(Event event, Registration registration) { checkRegistrationOpen(event); }

    @Override
    public void markAttendance(Event event, int registrationId, boolean attended) { checkAttendanceOpen(event); }

    @Override
    public void checkRegistrationOpen(Event event) { throw closed(event); }

    @Override
    public void checkAttendanceOpen(Event event) { throw closed(event); }

    @Override
    public void checkRemindersAllowed(Event event) {
        throw new IllegalStateException("Event #" + event.getId() + " is already completed; reminders are not needed.");
    }

    @Override
    public void start(Event event) { throw closed(event); }

    @Override
    public void complete(Event event) {
        throw new IllegalStateException("Event #" + event.getId() + " is already completed.");
    }

    @Override
    public String name() { return NAME; }
}
