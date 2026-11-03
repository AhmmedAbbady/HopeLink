package model;

/** A unit of volunteer work, optionally linked to an Event. */
public class VolunteerTask {
    private final int id;
    private String title;
    private String description;
    private Event event; // may be null for general tasks

    public VolunteerTask(int id, String title, String description, Event event) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.event = event;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Event getEvent() { return event; }
    public void setEvent(Event event) { this.event = event; }

    @Override
    public String toString() {
        String ev = event == null ? "(general task)" : "event #" + event.getId() + " " + event.getName();
        return String.format("#%-3d %-24s %-34s %s", id, title, description, ev);
    }
}
