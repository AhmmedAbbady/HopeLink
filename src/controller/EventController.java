package controller;

import model.Event;
import model.Registration;
import model.managers.EventManager;
import model.managers.VolunteerManager;
import database.JsonDatabase;
import patterns.singleton.SystemLogger;
import view.EventView;

import java.time.LocalDate;

/**
 * CONTROLLER - Events menu. EventManager is an OBSERVER Subject, so every create / update /
 * delete / registration / attendance change triggers LoggerObserver and EmailNotifierObserver output.
 */
public class EventController {
    private final EventManager manager;
    private final VolunteerManager volunteerManager;
    private final EventView view;
    private final SystemLogger logger = SystemLogger.getInstance();

    public EventController(EventManager manager, VolunteerManager volunteerManager, EventView view) {
        this.manager = manager;
        this.volunteerManager = volunteerManager;
        this.view = view;
    }

    public void run() {
        logger.log("EVENT", "Opened Events menu");
        boolean back = false;
        while (!back) {
            switch (view.showMenu()) {
                case 1: createEvent(); break;
                case 2: view.displayEvents(manager.getAllEvents());
                        logger.log("EVENT", "Viewed event list"); break;
                case 3: updateEvent(); break;
                case 4: deleteEvent(); break;
                case 5: registerAttendee(); break;
                case 6: viewRegistrations(); break;
                case 7: markAttendance(); break;
                case 8: view.displayAttendanceReport(manager.getAllEvents());
                        logger.log("EVENT", "Viewed attendance report"); break;
                default: back = true; break;
            }
            if (!back) saveData();
        }
    }

    private void createEvent() {
        view.showCreateHeader();
        String name = view.promptName();
        LocalDate date = view.promptDate();
        String location = view.promptLocation();
        String type = view.promptType();
        Event e = manager.createEvent(name, date, location, type); // observers fire here
        logger.log("EVENT", "Event created via controller: #" + e.getId());
        view.showSuccess("Event #" + e.getId() + " created.");
    }

    private Event selectEvent(String prompt) {
        if (manager.getAllEvents().isEmpty()) {
            view.showError("No events yet. Create one first.");
            return null;
        }
        view.displayEvents(manager.getAllEvents());
        Event e = manager.findEvent(view.promptId(prompt));
        if (e == null) view.showError("Event not found.");
        return e;
    }

    private void updateEvent() {
        Event e = selectEvent("Event ID to update: ");
        if (e == null) return;
        view.showEditHeader(e);
        String name = view.promptNameOrKeep(e.getName());
        LocalDate date = view.promptDateOrKeep(e.getDate());
        String location = view.promptLocationOrKeep(e.getLocation());
        String type = view.askChangeType(e.getType()) ? view.promptType() : e.getType();
        manager.updateEvent(e, name, date, location, type); // observers fire here
        logger.log("EVENT", "Event updated via controller: #" + e.getId());
        view.showSuccess("Event #" + e.getId() + " updated.");
    }

    private void deleteEvent() {
        Event e = selectEvent("Event ID to delete: ");
        if (e == null) return;
        if (!view.confirm("Delete event '" + e.getName() + "' and its " + e.getRegistrations().size() + " registration(s)?")) {
            view.showInfo("Delete cancelled.");
            return;
        }
        manager.deleteEvent(e.getId()); // observers fire here
        int unlinked = volunteerManager.unlinkEvent(e.getId());
        logger.log("EVENT", "Event deleted: #" + e.getId() + " (" + unlinked + " task(s) unlinked)");
        view.showSuccess("Event deleted." + (unlinked > 0 ? " " + unlinked + " volunteer task(s) converted to general tasks." : ""));
    }

    private void registerAttendee() {
        Event e = selectEvent("Event ID to register for: ");
        if (e == null) return;
        String[] f = view.promptAttendee();
        if (manager.isAlreadyRegistered(e, f[1])) {
            view.showError("Someone with contact '" + f[1] + "' is already registered for this event.");
            return;
        }
        Registration r = manager.registerAttendee(e, f[0], f[1]); // observers fire here
        logger.log("EVENT", "Registration #" + r.getId() + " for event #" + e.getId());
        view.showSuccess("Registration #" + r.getId() + " created.");
    }

    private void viewRegistrations() {
        Event e = selectEvent("Event ID: ");
        if (e == null) return;
        view.displayRegistrations(e);
        logger.log("EVENT", "Viewed registrations for event #" + e.getId());
    }

    private void markAttendance() {
        Event e = selectEvent("Event ID: ");
        if (e == null) return;
        if (e.getRegistrations().isEmpty()) {
            view.showError("No one is registered for this event yet.");
            return;
        }
        view.displayRegistrations(e);
        Registration r = e.findRegistration(view.promptId("Registration ID: "));
        if (r == null) {
            view.showError("Registration not found for this event.");
            return;
        }
        boolean attended = view.promptAttended();
        manager.markAttendance(r, attended); // observers fire here
        logger.log("EVENT", "Attendance updated for registration #" + r.getId());
        view.showSuccess(r.getAttendeeName() + " marked " + (attended ? "present" : "absent") + ".");
    }

    /** Persists every change through the JsonDatabase singleton. */
    private void saveData() {
        JsonDatabase db = JsonDatabase.getInstance();
        if (!db.save()) {
            view.showError("Could not save to database: " + db.getLastError());
        }
    }
}
