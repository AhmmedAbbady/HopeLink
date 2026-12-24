package model.managers;

import model.Event;
import model.Registration;
import patterns.observer.Observer;
import patterns.observer.Subject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MODEL - in-memory store for events and registrations. OBSERVER Subject.
 * Registration, attendance, start and complete go through the event's STATE,
 * which throws IllegalStateException when the action is not allowed.
 */
public class EventManager implements Subject {
    private final List<Event> events = new ArrayList<>();
    private final List<Observer> observers = new ArrayList<>();
    private int nextEventId = 1;
    private int nextRegistrationId = 1;
    private List<String[]> heldNotifications; // null = notify at once

    public Event createEvent(String name, LocalDate date, String location, String type) {
        Event event = new Event(nextEventId++, name, date, location, type);
        events.add(event);
        notifyObservers("EVENT_CREATED", "Event #" + event.getId() + " '" + name + "' (" + type
                + ") scheduled for " + date + " at " + location);
        return event;
    }

    public Event findEvent(int id) {
        for (Event e : events) {
            if (e.getId() == id) return e;
        }
        return null;
    }

    public List<Event> getAllEvents() { return Collections.unmodifiableList(events); }

    public void updateEvent(Event event, String name, LocalDate date, String location, String type) {
        event.setName(name);
        event.setDate(date);
        event.setLocation(location);
        event.setType(type);
        notifyObservers("EVENT_UPDATED", "Event #" + event.getId() + " is now '" + name + "' on " + date
                + " at " + location + " (" + type + ")");
    }

    public boolean deleteEvent(int id) {
        Event event = findEvent(id);
        if (event == null) return false;
        events.remove(event);
        notifyObservers("EVENT_DELETED", "Event #" + id + " '" + event.getName() + "' cancelled ("
                + event.getRegistrations().size() + " registration(s) dropped)");
        return true;
    }

    /** Registers an attendee and gives them a ticket code. Allowed only while the event is SCHEDULED. */
    public Registration registerAttendee(Event event, String attendeeName, String contact) {
        int id = nextRegistrationId;
        Registration r = new Registration(id, event, attendeeName, contact, LocalDate.now(),
                Registration.newTicketCode(event.getId(), id));
        event.addRegistration(r);   // the state may refuse; then no ID is used
        nextRegistrationId++;
        notifyObservers("EVENT_REGISTRATION", attendeeName + " registered for event #" + event.getId()
                + " '" + event.getName() + "' (ticket " + r.getTicketCode() + ")");
        return r;
    }

    public boolean isAlreadyRegistered(Event event, String contact) {
        for (Registration r : event.getRegistrations()) {
            if (r.getContact().equalsIgnoreCase(contact)) return true;
        }
        return false;
    }

    public List<Registration> getRegistrations(int eventId) {
        Event event = findEvent(eventId);
        return event == null ? Collections.<Registration>emptyList() : event.getRegistrations();
    }

    /** Marks attendance. Allowed only while the event is ACTIVE. */
    public void markAttendance(Registration registration, boolean attended) {
        registration.getEvent().markAttendance(registration.getId(), attended);
        notifyObservers("ATTENDANCE_MARKED", registration.getAttendeeName() + " marked "
                + (attended ? "PRESENT" : "ABSENT") + " at event #" + registration.getEvent().getId());
    }

    /** Check-in at the door: finds the ticket and marks the holder present (event must be ACTIVE). */
    public Registration markAttendanceByTicket(String ticketCode) {
        Registration r = findByTicket(ticketCode);
        if (r == null) throw new IllegalArgumentException("No registration has ticket code '" + ticketCode + "'.");
        if (r.isAttended()) throw new IllegalStateException(r.getAttendeeName() + " has already checked in.");
        markAttendance(r, true);
        return r;
    }

    public Registration findByTicket(String ticketCode) {
        if (ticketCode == null) return null;
        String code = ticketCode.trim();
        for (Event e : events) {
            for (Registration r : e.getRegistrations()) {
                if (r.getTicketCode().equalsIgnoreCase(code)) return r;
            }
        }
        return null;
    }

    public void startEvent(int id) {
        Event event = requireEvent(id);
        event.start();
        notifyObservers("EVENT_STARTED", "Event #" + id + " '" + event.getName() + "' is now ACTIVE");
    }

    public void completeEvent(int id) {
        Event event = requireEvent(id);
        event.complete();
        notifyObservers("EVENT_COMPLETED", "Event #" + id + " '" + event.getName() + "' completed - "
                + event.getAttendedCount() + " of " + event.getRegistrations().size() + " attended");
    }

    private Event requireEvent(int id) {
        Event event = findEvent(id);
        if (event == null) throw new IllegalArgumentException("Event #" + id + " not found.");
        return event;
    }

    // ---------- Persistence support (used by JsonDatabase; does NOT notify observers) ----------
    public void clearAll() {
        events.clear();
        nextEventId = 1;
        nextRegistrationId = 1;
    }

    public void restoreEvent(Event event) {
        events.add(event);
        nextEventId = Math.max(nextEventId, event.getId() + 1);
    }

    public void restoreRegistration(Event event, Registration registration) {
        event.restoreRegistration(registration);
        nextRegistrationId = Math.max(nextRegistrationId, registration.getId() + 1);
    }

    public Map<String, Integer> getNextIds() {
        Map<String, Integer> ids = new LinkedHashMap<>();
        ids.put("event", nextEventId);
        ids.put("registration", nextRegistrationId);
        return ids;
    }

    public void restoreNextIds(Map<String, Integer> ids) {
        if (ids.containsKey("event")) nextEventId = Math.max(nextEventId, ids.get("event"));
        if (ids.containsKey("registration")) nextRegistrationId = Math.max(nextRegistrationId, ids.get("registration"));
    }

    // ---------- Subject ----------
    @Override
    public void registerObserver(Observer observer) {
        if (observer != null && !observers.contains(observer)) observers.add(observer);
    }

    @Override
    public void removeObserver(Observer observer) { observers.remove(observer); }

    @Override
    public void notifyObservers(String eventType, String message) {
        if (heldNotifications != null) {
            heldNotifications.add(new String[]{eventType, message});
            return;
        }
        for (Observer o : new ArrayList<>(observers)) {
            o.update(eventType, message);
        }
    }

    /** Keeps notifications waiting until releaseNotifications() (used by EventController until the save has worked). */
    public void holdNotifications() { heldNotifications = new ArrayList<>(); }

    /** @param send true sends the waiting notifications, false throws them away */
    public void releaseNotifications(boolean send) {
        List<String[]> waiting = heldNotifications;
        heldNotifications = null;
        if (!send || waiting == null) return;
        for (String[] n : waiting) notifyObservers(n[0], n[1]);
    }
}
