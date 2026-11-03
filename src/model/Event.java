package model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Event {
    private final int id;
    private String name;
    private LocalDate date;
    private String location;
    private String type;
    private final List<Registration> registrations = new ArrayList<>();

    public Event(int id, String name, LocalDate date, String location, String type) {
        this.id = id;
        this.name = name;
        this.date = date;
        this.location = location;
        this.type = type;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public List<Registration> getRegistrations() { return Collections.unmodifiableList(registrations); }

    public void addRegistration(Registration r) { registrations.add(r); }

    public Registration findRegistration(int registrationId) {
        for (Registration r : registrations) {
            if (r.getId() == registrationId) return r;
        }
        return null;
    }

    public int getAttendedCount() {
        int count = 0;
        for (Registration r : registrations) {
            if (r.isAttended()) count++;
        }
        return count;
    }

    @Override
    public String toString() {
        return String.format("#%-3d %-26s %-10s  %-20s %-18s regs:%-3d attended:%d",
                id, name, date, location, type, registrations.size(), getAttendedCount());
    }
}
