package model;

/** STATE pattern - ConcreteState. Before the event: people can register; start() opens the event. */
public class ScheduledState implements EventState {
    public static final String NAME = "SCHEDULED";

    @Override
    public void register(Event event, Registration registration) {
        checkRegistrationOpen(event);
        event.addRegistrationInternal(registration);
    }

    @Override
    public void markAttendance(Event event, int registrationId, boolean attended) {
        checkAttendanceOpen(event);
    }

    @Override
    public void checkRegistrationOpen(Event event) { }

    @Override
    public void checkAttendanceOpen(Event event) {
        throw new IllegalStateException("Event #" + event.getId() + " has not started yet. "
                + "Start the event first, then mark attendance.");
    }

    @Override
    public void checkRemindersAllowed(Event event) { }

    @Override
    public void start(Event event) {
        event.changeState(Event.ACTIVE);
    }

    @Override
    public void complete(Event event) {
        throw new IllegalStateException("Event #" + event.getId() + " must be started before it can be completed.");
    }

    @Override
    public String name() { return NAME; }
}
