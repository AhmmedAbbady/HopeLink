package model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * An event. STATE pattern - Context: it keeps its current EventState and passes the
 * lifecycle actions (register, mark attendance, start, complete) to that state.
 * The ~ (package-private) methods below can be called only by the state classes,
 * because they are in the same package (model).
 */
public class Event {
    // The state objects hold no data of their own, so all events share one object of each.
    static final EventState SCHEDULED = new ScheduledState();
    static final EventState ACTIVE = new ActiveState();
    static final EventState COMPLETED = new CompletedState();

    private final int id;
    private String name;
    private LocalDate date;
    private String location;
    private String type;
    private EventState state = SCHEDULED;
    private final List<Registration> registrations = new ArrayList<>();

    public Event(int id, String name, LocalDate date, String location, String type) {
        this.id = id;
        this.name = name;
        this.date = date;
        this.location = location;
        this.type = type;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getStateName() { return state.name(); }

    public List<Registration> getRegistrations() { return Collections.unmodifiableList(registrations); }

    // ---------- actions passed to the current state ----------
    public void addRegistration(Registration registration) { state.register(this, registration); }

    public void markAttendance(int registrationId, boolean attended) {
        state.markAttendance(this, registrationId, attended);
    }

    public void start() { state.start(this); }

    public void complete() { state.complete(this); }
    public void checkRegistrationOpen() { state.checkRegistrationOpen(this); }
    public void checkAttendanceOpen() { state.checkAttendanceOpen(this); }
    public void checkRemindersAllowed() { state.checkRemindersAllowed(this); }

    // ---------- called only by the state classes ----------
    void changeState(EventState newState) { this.state = newState; }

    void addRegistrationInternal(Registration registration) { registrations.add(registration); }

    void markAttendanceInternal(int registrationId, boolean attended) {
        Registration r = findRegistration(registrationId);
        if (r == null) throw new IllegalArgumentException("Registration #" + registrationId + " is not for this event.");
        r.setAttended(attended);
    }

    // ---------- persistence support (JsonDatabase only) ----------
    /** Adds a saved registration without a state check. Used only while loading the file. */
    public void restoreRegistration(Registration registration) { registrations.add(registration); }

    /** Rebuilds the saved state by its name. Unknown names fall back to SCHEDULED. */
    public void restoreState(String stateName) {
        if (ActiveState.NAME.equals(stateName)) state = ACTIVE;
        else if (CompletedState.NAME.equals(stateName)) state = COMPLETED;
        else state = SCHEDULED;
    }

    public Registration findRegistration(int registrationId) {
        for (Registration r : registrations) {
            if (r.getId() == registrationId) return r;
        }
        return null;
    }

    public int getAttendedCount() {
        int count = 0;
        for (Registration r : registrations) {
            if (r.isAttended()) count++;
        }
        return count;
    }

    @Override
    public String toString() {
        return String.format("#%-3d %-26s %-10s  %-20s %-18s %-9s regs:%-3d attended:%d",
                id, name, date, location, type, state.name(), registrations.size(), getAttendedCount());
    }
}
