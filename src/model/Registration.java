package model;

import java.time.LocalDate;

/** An attendee's registration for an Event, including attendance status. */
public class Registration {
    private final int id;
    private final Event event;
    private final String attendeeName;
    private final String contact;
    private final LocalDate registeredOn;
    private boolean attended;

    public Registration(int id, Event event, String attendeeName, String contact, LocalDate registeredOn) {
        this.id = id;
        this.event = event;
        this.attendeeName = attendeeName;
        this.contact = contact;
        this.registeredOn = registeredOn;
        this.attended = false;
    }

    public int getId() { return id; }
    public Event getEvent() { return event; }
    public String getAttendeeName() { return attendeeName; }
    public String getContact() { return contact; }
    public LocalDate getRegisteredOn() { return registeredOn; }
    public boolean isAttended() { return attended; }
    public void setAttended(boolean attended) { this.attended = attended; }

    @Override
    public String toString() {
        return String.format("#%-3d %-22s %-26s registered %-10s  %s",
                id, attendeeName, contact, registeredOn, attended ? "ATTENDED" : "not yet attended");
    }
}
