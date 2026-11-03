package model;

import java.time.LocalDate;

/** Records that a Volunteer worked on a VolunteerTask for a number of hours. */
public class VolunteerAssignment {
    private final int id;
    private final Volunteer volunteer;
    private final VolunteerTask task;
    private double hours;
    private final LocalDate date;

    public VolunteerAssignment(int id, Volunteer volunteer, VolunteerTask task, double hours, LocalDate date) {
        this.id = id;
        this.volunteer = volunteer;
        this.task = task;
        this.hours = hours;
        this.date = date;
    }

    public int getId() { return id; }
    public Volunteer getVolunteer() { return volunteer; }
    public VolunteerTask getTask() { return task; }
    public double getHours() { return hours; }
    public void setHours(double hours) { this.hours = hours; }
    public LocalDate getDate() { return date; }

    @Override
    public String toString() {
        return String.format("#%-3d %-20s -> task #%-3d %-24s %6.1f h  %s",
                id, volunteer.getName(), task.getId(), task.getTitle(), hours, date);
    }
}
