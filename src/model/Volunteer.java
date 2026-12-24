package model;

/**
 * A volunteer. skills = qualifications; availability = when they can help;
 * preferences = optional kinds of work they would like (e.g. "Events, Outreach"). Empty when not given.
 */
public class Volunteer extends Person {
    private String skills;
    private String availability;
    private String preferences;

    public Volunteer(int id, String name, String email, String phone, String skills, String availability) {
        this(id, name, email, phone, skills, availability, "");
    }

    public Volunteer(int id, String name, String email, String phone, String skills, String availability,
                     String preferences) {
        super(id, name, email, phone);
        this.skills = skills;
        this.availability = availability;
        this.preferences = preferences == null ? "" : preferences.trim();
    }

    public String getSkills() { return skills; }
    public void setSkills(String skills) { this.skills = skills; }
    public String getAvailability() { return availability; }
    public void setAvailability(String availability) { this.availability = availability; }
    public String getPreferences() { return preferences; }
    public void setPreferences(String preferences) { this.preferences = preferences == null ? "" : preferences.trim(); }

    @Override
    public String getRole() { return "Volunteer"; }

    @Override
    public String toString() {
        return String.format("#%-3d %-20s %-24s %-14s %-24s %-20s %s",
                getId(), getName(), getEmail(), getPhone(), skills, availability,
                preferences.isEmpty() ? "-" : preferences);
    }
}
