package controller;

import model.Event;
import model.Registration;
import model.managers.EventManager;
import model.managers.VolunteerManager;
import patterns.strategy.CommunicationContext;
import patterns.strategy.CommunicationStrategy;
import patterns.strategy.EmailStrategy;
import patterns.strategy.SMSStrategy;
import view.EventView;

import java.time.LocalDate;

/**
 * CONTROLLER - Events menu. EventManager is an OBSERVER Subject, so every create / update /
 * delete / registration / attendance change triggers LoggerObserver and EmailNotifierObserver output,
 * after the change has been saved.
 */
public class EventController extends AbstractMenuController {
    private final EventManager manager;
    private final VolunteerManager volunteerManager;
    private final EventView view;
    private final CommunicationContext reminders = new CommunicationContext(); // its own Strategy context

    public EventController(EventManager manager, VolunteerManager volunteerManager, EventView view) {
        this.manager = manager;
        this.volunteerManager = volunteerManager;
        this.view = view;
    }

    @Override
    protected boolean onOpen() {
        logger.log("EVENT", "Opened Events menu");
        return true;
    }

    @Override
    protected int showMenu() { return view.showMenu(); }

    @Override
    protected boolean handleChoice(int choice) {
        manager.holdNotifications();                           // observers are told only after a successful save
        whenSaved(() -> manager.releaseNotifications(true));
        switch (choice) {
            case 1: createEvent(); return true;
            case 2: view.displayEvents(manager.getAllEvents());
                    logger.log("EVENT", "Viewed event list"); return false;
            case 3: updateEvent(); return true;
            case 4: deleteEvent(); return true;
            case 5: registerAttendee(); return true;
            case 6: viewRegistrations(); return false;
            case 7: markAttendance(); return true;
            case 8: view.displayAttendanceReport(manager.getAllEvents());
                    logger.log("EVENT", "Viewed attendance report"); return false;
            case 9: return startEvent();
            case 10: return completeEvent();
            case 11: return checkInByTicket();
            case 12: sendReminders(); return false;
            default: return false;
        }
    }

    @Override
    protected void afterAction(boolean changed) {
        super.afterAction(changed);
        manager.releaseNotifications(false);                   // still waiting = not saved, so drop them
    }

    private void createEvent() {
        view.showCreateHeader();
        String name = view.promptName();
        LocalDate date = view.promptDate();
        String location = view.promptLocation();
        String type = view.promptType();
        Event e = manager.createEvent(name, date, location, type); // observers fire here
        whenSaved(() -> {
            logger.log("EVENT", "Event created via controller: #" + e.getId());
            view.showSuccess("Event #" + e.getId() + " created.");
        });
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
        whenSaved(() -> {
            logger.log("EVENT", "Event updated via controller: #" + e.getId());
            view.showSuccess("Event #" + e.getId() + " updated.");
        });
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
        whenSaved(() -> {
            logger.log("EVENT", "Event deleted: #" + e.getId() + " (" + unlinked + " task(s) unlinked)");
            view.showSuccess("Event deleted." + (unlinked > 0 ? " " + unlinked + " volunteer task(s) converted to general tasks." : ""));
        });
    }

    private void registerAttendee() {
        Event e = selectEvent("Event ID to register for: ");
        if (e == null) return;
        if (!allowed(e::checkRegistrationOpen)) return;   // ask the state early, so the user does not type for nothing
        String[] f = view.promptAttendee();
        if (manager.isAlreadyRegistered(e, f[1])) {
            view.showError("Someone with contact '" + f[1] + "' is already registered for this event.");
            return;
        }
        try {
            Registration r = manager.registerAttendee(e, f[0], f[1]); // State check, then observers fire
            whenSaved(() -> {
                logger.log("EVENT", "Registration #" + r.getId() + " for event #" + e.getId()
                        + " ticket " + r.getTicketCode());
                view.showSuccess("Registration #" + r.getId() + " created.");
                view.displayTicket(r);
            });
        } catch (IllegalStateException ex) {
            view.showError(ex.getMessage());
        }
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
        if (!allowed(e::checkAttendanceOpen)) return;
        view.displayRegistrations(e);
        Registration r = e.findRegistration(view.promptId("Registration ID: "));
        if (r == null) {
            view.showError("Registration not found for this event.");
            return;
        }
        boolean attended = view.promptAttended();
        try {
            manager.markAttendance(r, attended); // State check, then observers fire
            whenSaved(() -> {
                logger.log("EVENT", "Attendance updated for registration #" + r.getId());
                view.showSuccess(r.getAttendeeName() + " marked " + (attended ? "present" : "absent") + ".");
            });
        } catch (IllegalStateException | IllegalArgumentException ex) {
            view.showError(ex.getMessage());
        }
    }

    // ---------------- STATE pattern: lifecycle ----------------
    /** Asks the event's current state. If the state refuses, shows its reason and returns false. */
    private boolean allowed(Runnable stateCheck) {
        try {
            stateCheck.run();
            return true;
        } catch (IllegalStateException ex) {
            view.showError(ex.getMessage());
            return false;
        }
    }

    private boolean startEvent() {
        Event e = selectEvent("Event ID to start: ");
        if (e == null) return false;
        try {
            manager.startEvent(e.getId());
            whenSaved(() -> {
                logger.log("STATE", "Event #" + e.getId() + " SCHEDULED -> ACTIVE");
                view.showSuccess("Event #" + e.getId() + " is now ACTIVE. Registration is closed; check-in is open.");
            });
            return true;
        } catch (IllegalStateException ex) {
            logger.log("STATE", "Start refused for event #" + e.getId() + ": " + ex.getMessage());
            view.showError(ex.getMessage());
            return false;
        }
    }

    private boolean completeEvent() {
        Event e = selectEvent("Event ID to complete: ");
        if (e == null) return false;
        if (!view.confirm("Complete event #" + e.getId() + "? Attendance cannot be changed after this.")) {
            view.showInfo("Cancelled.");
            return false;
        }
        try {
            manager.completeEvent(e.getId());
            whenSaved(() -> {
                logger.log("STATE", "Event #" + e.getId() + " ACTIVE -> COMPLETED");
                view.showSuccess("Event #" + e.getId() + " is now COMPLETED.");
            });
            return true;
        } catch (IllegalStateException ex) {
            logger.log("STATE", "Complete refused for event #" + e.getId() + ": " + ex.getMessage());
            view.showError(ex.getMessage());
            return false;
        }
    }

    // ---------------- Ticketing ----------------
    private boolean checkInByTicket() {
        String code = view.promptTicketCode();
        try {
            Registration r = manager.markAttendanceByTicket(code); // State check inside
            whenSaved(() -> {
                logger.log("EVENT", "Ticket " + r.getTicketCode() + " checked in for event #" + r.getEvent().getId());
                view.showSuccess("Checked in: " + r.getAttendeeName() + " for '" + r.getEvent().getName() + "'.");
            });
            return true;
        } catch (IllegalArgumentException | IllegalStateException ex) {
            view.showError(ex.getMessage());
            return false;
        }
    }

    // ---------------- Reminders (STRATEGY chosen per attendee) ----------------
    private void sendReminders() {
        Event e = selectEvent("Event ID to send reminders for: ");
        if (e == null) return;
        if (!allowed(e::checkRemindersAllowed)) return;
        if (manager.getRegistrations(e.getId()).isEmpty()) {
            view.showError("No one is registered for this event yet.");
            return;
        }
        CommunicationStrategy email = new EmailStrategy();
        CommunicationStrategy sms = new SMSStrategy();
        int sent = 0;
        int skipped = 0;
        for (Registration r : manager.getRegistrations(e.getId())) {
            String contact = r.getContact();
            if (email.isValidRecipient(contact)) reminders.setStrategy(email);
            else if (sms.isValidRecipient(contact)) reminders.setStrategy(sms);
            else {
                skipped++;
                continue;
            }
            String message = "Reminder: " + e.getName() + " on " + e.getDate() + " at " + e.getLocation()
                    + ". Your ticket code: " + r.getTicketCode();
            view.displayReminder(reminders.send(contact, message));
            sent++;
        }
        logger.log("EVENT", "Reminders for event #" + e.getId() + ": " + sent + " sent, " + skipped + " skipped");
        view.showSuccess(sent + " reminder(s) sent (simulated)"
                + (skipped > 0 ? ", " + skipped + " skipped (contact is not a valid email or phone)." : "."));
    }


}
