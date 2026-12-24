package model;

/** STATE pattern - ConcreteState. During the event: attendance can be marked; complete() closes the event. */
public class ActiveState implements EventState {
    public static final String NAME = "ACTIVE";

    @Override
    public void register(Event event, Registration registration) {
        checkRegistrationOpen(event);
    }

    @Override
    public void markAttendance(Event event, int registrationId, boolean attended) {
        checkAttendanceOpen(event);
        event.markAttendanceInternal(registrationId, attended);
    }

    @Override
    public void checkRegistrationOpen(Event event) {
        throw new IllegalStateException("Registration for event #" + event.getId()
                + " is closed because the event has already started.");
    }

    @Override
    public void checkAttendanceOpen(Event event) { }

    @Override
    public void checkRemindersAllowed(Event event) { }

    @Override
    public void start(Event event) {
        throw new IllegalStateException("Event #" + event.getId() + " is already active.");
    }

    @Override
    public void complete(Event event) {
        event.changeState(Event.COMPLETED);
    }

    @Override
    public String name() { return NAME; }
}
