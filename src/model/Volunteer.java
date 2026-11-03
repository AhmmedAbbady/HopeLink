package model;

public class Volunteer extends Person {
    private String skills;
    private String availability;

    public Volunteer(int id, String name, String email, String phone, String skills, String availability) {
        super(id, name, email, phone);
        this.skills = skills;
        this.availability = availability;
    }

    public String getSkills() { return skills; }
    public void setSkills(String skills) { this.skills = skills; }
    public String getAvailability() { return availability; }
    public void setAvailability(String availability) { this.availability = availability; }

    @Override
    public String getRole() { return "Volunteer"; }

    @Override
    public String toString() {
        return String.format("#%-3d %-20s %-24s %-14s %-24s %s",
                getId(), getName(), getEmail(), getPhone(), skills, availability);
    }
}
