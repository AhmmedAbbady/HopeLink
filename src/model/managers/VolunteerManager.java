package model.managers;

import model.Event;
import model.Volunteer;
import model.VolunteerAssignment;
import model.VolunteerTask;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** MODEL - in-memory store for volunteers, tasks and assignments. */
public class VolunteerManager {
    private final List<Volunteer> volunteers = new ArrayList<>();
    private final List<VolunteerTask> tasks = new ArrayList<>();
    private final List<VolunteerAssignment> assignments = new ArrayList<>();
    private int nextVolunteerId = 1;
    private int nextTaskId = 1;
    private int nextAssignmentId = 1;

    // ---------- Volunteer CRUD ----------
    public Volunteer addVolunteer(String name, String email, String phone, String skills, String availability) {
        return addVolunteer(name, email, phone, skills, availability, "");
    }

    /** preferences is optional: "" means none. */
    public Volunteer addVolunteer(String name, String email, String phone, String skills, String availability,
                                  String preferences) {
        Volunteer v = new Volunteer(nextVolunteerId++, name, email, phone, skills, availability, preferences);
        volunteers.add(v);
        return v;
    }

    public Volunteer findVolunteer(int id) {
        for (Volunteer v : volunteers) {
            if (v.getId() == id) return v;
        }
        return null;
    }

    public List<Volunteer> getAllVolunteers() { return Collections.unmodifiableList(volunteers); }

    public void updateVolunteer(Volunteer v, String name, String email, String phone, String skills, String availability) {
        updateVolunteer(v, name, email, phone, skills, availability, v.getPreferences());
    }

    public void updateVolunteer(Volunteer v, String name, String email, String phone, String skills, String availability,
                                String preferences) {
        v.setName(name);
        v.setEmail(email);
        v.setPhone(phone);
        v.setSkills(skills);
        v.setAvailability(availability);
        v.setPreferences(preferences);
    }

    /** Deletes the volunteer and their assignments. Returns number of assignments removed, or -1 if not found. */
    public int deleteVolunteer(int id) {
        Volunteer v = findVolunteer(id);
        if (v == null) return -1;
        int removed = 0;
        for (VolunteerAssignment a : new ArrayList<>(assignments)) {
            if (a.getVolunteer().getId() == id) {
                assignments.remove(a);
                removed++;
            }
        }
        volunteers.remove(v);
        return removed;
    }

    /**
     * Helps staff assign by qualifications and preferences: volunteers whose skills, availability or
     * preferences contain the keyword (letter case ignored). Staff still choose and assign manually.
     */
    public List<Volunteer> findBySkillOrAvailability(String keyword) {
        List<Volunteer> result = new ArrayList<>();
        String k = keyword == null ? "" : keyword.trim().toLowerCase();
        for (Volunteer v : volunteers) {
            if (v.getSkills().toLowerCase().contains(k) || v.getAvailability().toLowerCase().contains(k)
                    || v.getPreferences().toLowerCase().contains(k)) {
                result.add(v);
            }
        }
        return result;
    }

    // ---------- Tasks ----------
    public VolunteerTask createTask(String title, String description, Event event) {
        VolunteerTask t = new VolunteerTask(nextTaskId++, title, description, event);
        tasks.add(t);
        return t;
    }

    public VolunteerTask findTask(int id) {
        for (VolunteerTask t : tasks) {
            if (t.getId() == id) return t;
        }
        return null;
    }

    public List<VolunteerTask> getAllTasks() { return Collections.unmodifiableList(tasks); }

    public void updateTask(VolunteerTask task, String title, String description, Event event) {
        task.setTitle(title);
        task.setDescription(description);
        task.setEvent(event);
    }

    /** Deletes a task. Refused while volunteers are assigned to it, so recorded hours are never lost. */
    public void deleteTask(int id) {
        VolunteerTask task = findTask(id);
        if (task == null) throw new IllegalArgumentException("Task #" + id + " not found.");
        int used = 0;
        for (VolunteerAssignment a : assignments) {
            if (a.getTask().getId() == id) used++;
        }
        if (used > 0) {
            throw new IllegalStateException("Task #" + id + " has " + used
                    + " assignment(s). Remove them first so recorded hours are not lost.");
        }
        tasks.remove(task);
    }

    /** Called when an event is deleted so tasks don't point at a cancelled event. */
    public int unlinkEvent(int eventId) {
        int count = 0;
        for (VolunteerTask t : tasks) {
            if (t.getEvent() != null && t.getEvent().getId() == eventId) {
                t.setEvent(null);
                count++;
            }
        }
        return count;
    }

    // ---------- Assignments ----------
    public VolunteerAssignment assign(Volunteer v, VolunteerTask t, double hours, LocalDate date) {
        VolunteerAssignment a = new VolunteerAssignment(nextAssignmentId++, v, t, hours, date);
        assignments.add(a);
        return a;
    }

    public boolean isAssigned(Volunteer v, VolunteerTask t) {
        for (VolunteerAssignment a : assignments) {
            if (a.getVolunteer().getId() == v.getId() && a.getTask().getId() == t.getId()) return true;
        }
        return false;
    }

    public VolunteerAssignment findAssignment(int id) {
        for (VolunteerAssignment a : assignments) {
            if (a.getId() == id) return a;
        }
        return null;
    }

    public List<VolunteerAssignment> getAllAssignments() { return Collections.unmodifiableList(assignments); }

    public void updateAssignmentHours(VolunteerAssignment a, double hours) { a.setHours(hours); }

    public boolean removeAssignment(int id) {
        VolunteerAssignment a = findAssignment(id);
        return a != null && assignments.remove(a);
    }

    // ---------- Persistence support (used by JsonDatabase) ----------
    public void clearAll() {
        volunteers.clear();
        tasks.clear();
        assignments.clear();
        nextVolunteerId = 1;
        nextTaskId = 1;
        nextAssignmentId = 1;
    }

    public void restoreVolunteer(Volunteer v) {
        volunteers.add(v);
        nextVolunteerId = Math.max(nextVolunteerId, v.getId() + 1);
    }

    public void restoreTask(VolunteerTask t) {
        tasks.add(t);
        nextTaskId = Math.max(nextTaskId, t.getId() + 1);
    }

    public void restoreAssignment(VolunteerAssignment a) {
        assignments.add(a);
        nextAssignmentId = Math.max(nextAssignmentId, a.getId() + 1);
    }

    public Map<String, Integer> getNextIds() {
        Map<String, Integer> ids = new LinkedHashMap<>();
        ids.put("volunteer", nextVolunteerId);
        ids.put("task", nextTaskId);
        ids.put("assignment", nextAssignmentId);
        return ids;
    }

    public void restoreNextIds(Map<String, Integer> ids) {
        if (ids.containsKey("volunteer")) nextVolunteerId = Math.max(nextVolunteerId, ids.get("volunteer"));
        if (ids.containsKey("task")) nextTaskId = Math.max(nextTaskId, ids.get("task"));
        if (ids.containsKey("assignment")) nextAssignmentId = Math.max(nextAssignmentId, ids.get("assignment"));
    }

    /**
     * Volunteer certificate: built from the volunteer's name, total hours and today's date.
     * It is made when needed and is not stored.
     */
    public String generateCertificate(int volunteerId) {
        Volunteer v = findVolunteer(volunteerId);
        if (v == null) throw new IllegalArgumentException("Volunteer #" + volunteerId + " not found.");
        double hours = getTotalHours(volunteerId);
        if (hours <= 0) {
            throw new IllegalStateException(v.getName() + " has no recorded hours yet, so no certificate can be issued.");
        }
        int tasks = 0;
        for (VolunteerAssignment a : assignments) {
            if (a.getVolunteer().getId() == volunteerId) tasks++;
        }
        String line = "==============================================================";
        return line + "\n"
                + "              CERTIFICATE OF VOLUNTEER SERVICE\n"
                + "                 HopeLink Non-Profit Organization\n"
                + line + "\n"
                + "  This certifies that\n\n"
                + "      " + v.getName() + "\n\n"
                + String.format("  volunteered %.1f hour(s) on %d task(s) with HopeLink.%n", hours, tasks)
                + "  Skills: " + v.getSkills() + "\n\n"
                + "  Thank you for your time and dedication.\n\n"
                + "  Certificate No. VC-" + String.format("%04d", v.getId()) + "-" + LocalDate.now().toString().replace("-", "") + "\n"
                + "  Issued on " + LocalDate.now() + "  |  HopeLink Volunteer Coordinator\n"
                + line;
    }

    public double getTotalHours(int volunteerId) {
        double total = 0;
        for (VolunteerAssignment a : assignments) {
            if (a.getVolunteer().getId() == volunteerId) total += a.getHours();
        }
        return total;
    }
}
