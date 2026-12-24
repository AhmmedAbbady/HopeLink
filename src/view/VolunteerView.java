package view;

import model.Event;
import model.Volunteer;
import model.VolunteerAssignment;
import model.VolunteerTask;

import java.time.LocalDate;
import java.util.List;

/** VIEW - console screens for volunteers, tasks and assignments. */
public class VolunteerView {
    public static final double MAX_HOURS = 24;

    public int showMenu() {
        ConsoleIO.header("VOLUNTEERS - Volunteer Management");
        System.out.println("  1. Add volunteer");
        System.out.println("  2. View volunteers");
        System.out.println("  3. Edit volunteer");
        System.out.println("  4. Delete volunteer");
        System.out.println("  5. Create volunteer task");
        System.out.println("  6. View tasks");
        System.out.println("  7. Assign volunteer to task (record hours)");
        System.out.println("  8. View assignments & total hours");
        System.out.println("  9. Update assignment hours");
        System.out.println(" 10. Remove assignment");
        System.out.println(" 11. Generate volunteer certificate");
        System.out.println(" 12. Edit task");
        System.out.println(" 13. Delete task");
        System.out.println(" 14. Find volunteers by skill, availability or preference");
        System.out.println("  0. Back to main menu");
        return ConsoleIO.readInt("Choose an option: ", 0, 14);
    }

    /** @return {name, email, phone, skills, availability} */
    public String[] promptNewVolunteer() {
        ConsoleIO.header("Add Volunteer");
        String name = ConsoleIO.readNonEmpty("Name         : ");
        String email = ConsoleIO.readEmail("Email        : ");
        String phone = ConsoleIO.readPhone("Phone        : ");
        String skills = ConsoleIO.readNonEmpty("Skills       : ");
        String availability = ConsoleIO.readNonEmpty("Availability (e.g. Weekends, Mon-Wed evenings): ");
        String preferences = ConsoleIO.readLine("Preferences (optional, e.g. Events, Outreach; Enter = none): ");
        return new String[]{name, email, phone, skills, availability, preferences};
    }

    public String[] promptEditVolunteer(Volunteer v) {
        ConsoleIO.header("Edit Volunteer #" + v.getId() + " (press Enter to keep current value)");
        String name = ConsoleIO.readOrKeep("Name        ", v.getName());
        String email = ConsoleIO.readEmailOrKeep("Email       ", v.getEmail());
        String phone = ConsoleIO.readPhoneOrKeep("Phone       ", v.getPhone());
        String skills = ConsoleIO.readOrKeep("Skills      ", v.getSkills());
        String availability = ConsoleIO.readOrKeep("Availability", v.getAvailability());
        String preferences = readPreferencesOrKeep(v.getPreferences());
        return new String[]{name, email, phone, skills, availability, preferences};
    }

    /** Enter keeps the current preferences, "-" removes them (they are optional). */
    private static String readPreferencesOrKeep(String current) {
        String shown = current.isEmpty() ? "none" : current;
        String s = ConsoleIO.readLine("Preferences [" + shown + "] (- to remove): ");
        if (s.isEmpty()) return current;
        if (s.equals("-")) return "";
        return s;
    }

    /** @return {title, description} */
    public String[] promptNewTask() {
        ConsoleIO.header("Create Volunteer Task");
        String title = ConsoleIO.readNonEmpty("Task title  : ");
        String description = ConsoleIO.readNonEmpty("Description : ");
        return new String[]{title, description};
    }

    public String promptKeyword() {
        return ConsoleIO.readNonEmpty("Skill, availability or preference to look for (e.g. First aid, Weekends, Events): ");
    }

    /** @return {title, description}; Enter keeps the current value */
    public String[] promptEditTask(VolunteerTask t) {
        ConsoleIO.header("Edit Task #" + t.getId() + " (press Enter to keep current value)");
        String title = ConsoleIO.readOrKeep("Title      ", t.getTitle());
        String description = ConsoleIO.readOrKeep("Description", t.getDescription());
        return new String[]{title, description};
    }

    public boolean askChangeEvent(String current) {
        return ConsoleIO.confirm("Change the linked event (currently " + current + ")?");
    }

    /** @return event id or 0 for a general task */
    public int promptOptionalEventId() {
        return ConsoleIO.readInt("Link to event ID (0 = general task): ", 0, Integer.MAX_VALUE);
    }

    public int promptId(String prompt) { return ConsoleIO.readId(prompt); }

    public double promptHours() { return ConsoleIO.readPositiveDouble("Hours worked (max 24): ", MAX_HOURS); }

    public double promptHoursOrKeep(double current) {
        return ConsoleIO.readPositiveDoubleOrKeep("Hours (max 24)", current, MAX_HOURS);
    }

    public LocalDate promptDate() { return ConsoleIO.readDate("Date"); }

    public void displayVolunteers(List<Volunteer> list) {
        ConsoleIO.printList("Volunteers", String.format("%-4s %-20s %-24s %-14s %-24s %-20s %s",
                "ID", "Name", "Email", "Phone", "Skills", "Availability", "Preferences"), list);
    }

    public void displayTasks(List<VolunteerTask> list) {
        ConsoleIO.printList("Volunteer Tasks",
                String.format("%-4s %-24s %-34s %s", "ID", "Title", "Description", "Event"), list);
    }

    public void displayEvents(List<Event> list) {
        ConsoleIO.printList("Events", String.format("%-4s %-26s %-10s  %-20s %-18s %-9s %s",
                "ID", "Name", "Date", "Location", "Type", "State", "Stats"), list);
    }

    public void displayAssignments(List<VolunteerAssignment> list) {
        ConsoleIO.printList("Volunteer Assignments", String.format("%-4s %-20s    %-29s %8s  %s",
                "ID", "Volunteer", "Task", "Hours", "Date"), list);
    }

    public void displayHoursSummary(String volunteerName, double hours) {
        System.out.println(String.format("  Total hours - %-20s : %6.1f h", volunteerName, hours));
    }

    public void displayCertificate(String text) {
        System.out.println();
        for (String line : text.split("\n")) System.out.println("  " + line);
    }

    public boolean confirm(String question) { return ConsoleIO.confirm(question); }

    public void showSuccess(String message) { ConsoleIO.success(message); }

    public void showError(String message) { ConsoleIO.error(message); }

    public void showInfo(String message) { ConsoleIO.info(message); }
}
