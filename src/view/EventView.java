package view;

import model.Event;
import model.Registration;

import java.time.LocalDate;
import java.util.List;

/** VIEW - console screens for events, registrations and attendance. */
public class EventView {
    private static final String[] EVENT_TYPES = {
            "Fundraiser", "Charity Drive", "Workshop", "Awareness Campaign", "Community Service"
    };

    public int showMenu() {
        ConsoleIO.header("EVENTS - Event Management (Observer pattern: watch the >> lines)");
        System.out.println(" 1. Create event");
        System.out.println(" 2. View events");
        System.out.println(" 3. Update event");
        System.out.println(" 4. Delete event");
        System.out.println(" 5. Register attendee");
        System.out.println(" 6. View registrations for an event");
        System.out.println(" 7. Mark attendance");
        System.out.println(" 8. Attendance report");
        System.out.println(" 9. Start event            (State: SCHEDULED -> ACTIVE)");
        System.out.println("10. Complete event         (State: ACTIVE -> COMPLETED)");
        System.out.println("11. Check in by ticket code");
        System.out.println("12. Send reminders to attendees (Email or SMS by contact)");
        System.out.println(" 0. Back to main menu");
        return ConsoleIO.readInt("Choose an option: ", 0, 12);
    }

    public String promptName() { return ConsoleIO.readNonEmpty("Event name : "); }

    public LocalDate promptDate() { return ConsoleIO.readDate("Event date"); }

    public String promptLocation() { return ConsoleIO.readNonEmpty("Location   : "); }

    public String promptType() {
        System.out.println("Event type:");
        for (int i = 0; i < EVENT_TYPES.length; i++) {
            System.out.println("  " + (i + 1) + ". " + EVENT_TYPES[i]);
        }
        return EVENT_TYPES[ConsoleIO.readInt("Choose type: ", 1, EVENT_TYPES.length) - 1];
    }

    public void showCreateHeader() { ConsoleIO.header("Create Event"); }

    public void showEditHeader(Event e) {
        ConsoleIO.header("Update Event #" + e.getId() + " (press Enter to keep current value)");
    }

    public String promptNameOrKeep(String current) { return ConsoleIO.readOrKeep("Name    ", current); }

    public LocalDate promptDateOrKeep(LocalDate current) { return ConsoleIO.readDateOrKeep("Date    ", current); }

    public String promptLocationOrKeep(String current) { return ConsoleIO.readOrKeep("Location", current); }

    public boolean askChangeType(String current) { return ConsoleIO.confirm("Change type (currently " + current + ")?"); }

    /** @return {attendeeName, contact} */
    public String[] promptAttendee() {
        String name = ConsoleIO.readNonEmpty("Attendee name    : ");
        String contact = ConsoleIO.readNonEmpty("Contact (email or phone): ");
        return new String[]{name, contact};
    }

    public String promptTicketCode() { return ConsoleIO.readNonEmpty("Ticket code (e.g. HL-1-1-ABCD): "); }

    public void displayTicket(Registration r) {
        System.out.println("  +--------------------------------------------------+");
        System.out.println(String.format("  | HOPELINK EVENT TICKET  %-25s |", r.getTicketCode()));
        System.out.println(String.format("  | Event   : %-38s |", cut(r.getEvent().getName(), 38)));
        System.out.println(String.format("  | Date    : %-38s |", r.getEvent().getDate() + " at " + cut(r.getEvent().getLocation(), 24)));
        System.out.println(String.format("  | Attendee: %-38s |", cut(r.getAttendeeName(), 38)));
        System.out.println("  +--------------------------------------------------+");
    }

    public void displayReminder(String output) { System.out.println("  " + output.replace("\n", "\n  ")); }

    private static String cut(String s, int max) { return s.length() <= max ? s : s.substring(0, max - 3) + "..."; }

    public boolean promptAttended() { return ConsoleIO.confirm("Mark as attended (y) or absent (n)?"); }

    public int promptId(String prompt) { return ConsoleIO.readId(prompt); }

    public void displayEvents(List<Event> events) {
        ConsoleIO.printList("Events", String.format("%-4s %-26s %-10s  %-20s %-18s %-9s %s",
                "ID", "Name", "Date", "Location", "Type", "State", "Stats"), events);
    }

    public void displayRegistrations(Event e) {
        ConsoleIO.printList("Registrations for #" + e.getId() + " " + e.getName(),
                String.format("%-4s %-22s %-26s %-16s %s", "ID", "Attendee", "Contact", "Ticket", "Status"),
                e.getRegistrations());
    }

    public void displayAttendanceReport(List<Event> events) {
        ConsoleIO.header("Attendance Report");
        if (events.isEmpty()) {
            System.out.println("  (no events)");
            return;
        }
        System.out.println(String.format("%-4s %-26s %-10s %12s %10s %8s", "ID", "Event", "Date", "Registered", "Attended", "Rate"));
        for (Event e : events) {
            int regs = e.getRegistrations().size();
            int attended = e.getAttendedCount();
            String rate = regs == 0 ? "-" : String.format("%.0f%%", attended * 100.0 / regs);
            System.out.println(String.format("#%-3d %-26s %-10s %12d %10d %8s",
                    e.getId(), e.getName(), e.getDate(), regs, attended, rate));
        }
    }

    public boolean confirm(String question) { return ConsoleIO.confirm(question); }

    public void showSuccess(String message) { ConsoleIO.success(message); }

    public void showError(String message) { ConsoleIO.error(message); }

    public void showInfo(String message) { ConsoleIO.info(message); }
}
