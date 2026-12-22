package model;

import java.security.SecureRandom;
import java.time.LocalDate;

/** An attendee's registration for an Event, with a unique ticket code and attendance status. */
public class Registration {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O or 1/I

    private final int id;
    private final Event event;
    private final String attendeeName;
    private final String contact;
    private final LocalDate registeredOn;
    private final String ticketCode;
    private boolean attended;

    public Registration(int id, Event event, String attendeeName, String contact, LocalDate registeredOn,
                        String ticketCode) {
        this(id, event, attendeeName, contact, registeredOn, ticketCode, false);
    }

    /** Used when loading a saved registration, which may already be marked as attended. */
    public Registration(int id, Event event, String attendeeName, String contact, LocalDate registeredOn,
                        String ticketCode, boolean attended) {
        this.id = id;
        this.event = event;
        this.attendeeName = attendeeName;
        this.contact = contact;
        this.registeredOn = registeredOn;
        this.ticketCode = ticketCode;
        this.attended = attended;
    }

    /**
     * Makes a ticket code such as HL-2-7-K4QX: event ID, registration ID (so it is unique),
     * then 4 random characters so a code cannot be guessed from the IDs alone.
     */
    public static String newTicketCode(int eventId, int registrationId) {
        StringBuilder sb = new StringBuilder("HL-" + eventId + "-" + registrationId + "-");
        for (int i = 0; i < 4; i++) sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        return sb.toString();
    }

    public int getId() { return id; }
    public Event getEvent() { return event; }
    public String getAttendeeName() { return attendeeName; }
    public String getContact() { return contact; }
    public LocalDate getRegisteredOn() { return registeredOn; }
    public String getTicketCode() { return ticketCode; }
    public boolean isAttended() { return attended; }

    /** Package-private: changed only through Event.markAttendance(), which asks the current state first. */
    void setAttended(boolean attended) { this.attended = attended; }

    @Override
    public String toString() {
        return String.format("#%-3d %-22s %-26s %-16s %s",
                id, attendeeName, contact, ticketCode, attended ? "ATTENDED" : "not yet attended");
    }
}
