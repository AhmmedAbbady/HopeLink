package controller;

import model.Event;
import model.Volunteer;
import model.VolunteerAssignment;
import model.VolunteerTask;
import model.managers.EventManager;
import model.managers.VolunteerManager;
import view.VolunteerView;

import java.time.LocalDate;
import java.util.List;

/** CONTROLLER - Volunteers menu: CRUD, tasks and hour-tracked assignments. */
public class VolunteerController extends AbstractMenuController {
    private final VolunteerManager manager;
    private final EventManager eventManager;
    private final VolunteerView view;

    public VolunteerController(VolunteerManager manager, EventManager eventManager, VolunteerView view) {
        this.manager = manager;
        this.eventManager = eventManager;
        this.view = view;
    }

    @Override
    protected boolean onOpen() {
        logger.log("VOLUNTEER", "Opened Volunteers menu");
        return true;
    }

    @Override
    protected int showMenu() { return view.showMenu(); }

    @Override
    protected boolean handleChoice(int choice) {
        switch (choice) {
            case 1: addVolunteer(); return true;
            case 2: view.displayVolunteers(manager.getAllVolunteers());
                    logger.log("VOLUNTEER", "Viewed volunteer list"); return false;
            case 3: editVolunteer(); return true;
            case 4: deleteVolunteer(); return true;
            case 5: createTask(); return true;
            case 6: view.displayTasks(manager.getAllTasks());
                    logger.log("VOLUNTEER", "Viewed task list"); return false;
            case 7: assignVolunteer(); return true;
            case 8: viewAssignments(); return false;
            case 9: updateHours(); return true;
            case 10: removeAssignment(); return true;
            case 11: issueCertificate(); return false;
            case 12: return editTask();
            case 13: return deleteTask();
            case 14: findVolunteers(); return false;
            default: return false;
        }
    }

    private void addVolunteer() {
        String[] f = view.promptNewVolunteer();
        Volunteer v = manager.addVolunteer(f[0], f[1], f[2], f[3], f[4], f[5]);
        whenSaved(() -> {
            logger.log("VOLUNTEER", "Volunteer created: #" + v.getId() + " " + v.getName());
            view.showSuccess("Volunteer #" + v.getId() + " (" + v.getName() + ") added.");
        });
    }

    private Volunteer selectVolunteer(String prompt) {
        if (manager.getAllVolunteers().isEmpty()) {
            view.showError("No volunteers registered yet.");
            return null;
        }
        view.displayVolunteers(manager.getAllVolunteers());
        Volunteer v = manager.findVolunteer(view.promptId(prompt));
        if (v == null) view.showError("Volunteer not found.");
        return v;
    }

    private void editVolunteer() {
        Volunteer v = selectVolunteer("Volunteer ID to edit: ");
        if (v == null) return;
        String[] f = view.promptEditVolunteer(v);
        manager.updateVolunteer(v, f[0], f[1], f[2], f[3], f[4], f[5]);
        whenSaved(() -> {
            logger.log("VOLUNTEER", "Volunteer updated: #" + v.getId() + " " + v.getName());
            view.showSuccess("Volunteer #" + v.getId() + " updated.");
        });
    }

    private void deleteVolunteer() {
        Volunteer v = selectVolunteer("Volunteer ID to delete: ");
        if (v == null) return;
        if (!view.confirm("Delete volunteer " + v.getName() + " and all their assignments?")) {
            view.showInfo("Delete cancelled.");
            return;
        }
        int removed = manager.deleteVolunteer(v.getId());
        whenSaved(() -> {
            logger.log("VOLUNTEER", "Volunteer deleted: #" + v.getId() + " (" + removed + " assignment(s) removed)");
            view.showSuccess("Volunteer deleted; " + removed + " assignment(s) removed.");
        });
    }

    private void createTask() {
        String[] f = view.promptNewTask();
        Event event = null;
        if (!eventManager.getAllEvents().isEmpty()) {
            view.displayEvents(eventManager.getAllEvents());
            int eventId = view.promptOptionalEventId();
            if (eventId != 0) {
                event = eventManager.findEvent(eventId);
                if (event == null) {
                    view.showError("Event not found - task will be created as a general task.");
                }
            }
        }
        VolunteerTask t = manager.createTask(f[0], f[1], event);
        whenSaved(() -> {
            logger.log("VOLUNTEER", "Task created: #" + t.getId() + " " + t.getTitle()
                    + (t.getEvent() == null ? "" : " for event #" + t.getEvent().getId()));
            view.showSuccess("Task #" + t.getId() + " created.");
        });
    }

    private void assignVolunteer() {
        if (manager.getAllTasks().isEmpty()) {
            view.showError("No tasks exist. Create a task first (option 5).");
            return;
        }
        Volunteer v = selectVolunteer("Volunteer ID to assign (option 14 finds them by skill or preference): ");
        if (v == null) return;
        view.displayTasks(manager.getAllTasks());
        VolunteerTask t = manager.findTask(view.promptId("Task ID: "));
        if (t == null) {
            view.showError("Task not found.");
            return;
        }
        if (manager.isAssigned(v, t)) {
            view.showError(v.getName() + " is already assigned to this task. Use option 9 to update hours.");
            return;
        }
        double hours = view.promptHours();
        LocalDate date = view.promptDate();
        VolunteerAssignment a = manager.assign(v, t, hours, date);
        whenSaved(() -> {
            logger.log("VOLUNTEER", "Assignment #" + a.getId() + ": " + v.getName() + " -> task #" + t.getId()
                    + " (" + hours + " h)");
            view.showSuccess("Assignment #" + a.getId() + " recorded.");
        });
    }

    private void viewAssignments() {
        view.displayAssignments(manager.getAllAssignments());
        for (Volunteer v : manager.getAllVolunteers()) {
            view.displayHoursSummary(v.getName(), manager.getTotalHours(v.getId()));
        }
        logger.log("VOLUNTEER", "Viewed assignments");
    }

    private VolunteerAssignment selectAssignment(String prompt) {
        if (manager.getAllAssignments().isEmpty()) {
            view.showError("No assignments yet.");
            return null;
        }
        view.displayAssignments(manager.getAllAssignments());
        VolunteerAssignment a = manager.findAssignment(view.promptId(prompt));
        if (a == null) view.showError("Assignment not found.");
        return a;
    }

    private void updateHours() {
        VolunteerAssignment a = selectAssignment("Assignment ID: ");
        if (a == null) return;
        double hours = view.promptHoursOrKeep(a.getHours());
        manager.updateAssignmentHours(a, hours);
        whenSaved(() -> {
            logger.log("VOLUNTEER", "Assignment #" + a.getId() + " hours set to " + hours);
            view.showSuccess("Hours updated.");
        });
    }

    private VolunteerTask selectTask(String prompt) {
        if (manager.getAllTasks().isEmpty()) {
            view.showError("No tasks exist yet.");
            return null;
        }
        view.displayTasks(manager.getAllTasks());
        VolunteerTask t = manager.findTask(view.promptId(prompt));
        if (t == null) view.showError("Task not found.");
        return t;
    }

    private boolean editTask() {
        VolunteerTask t = selectTask("Task ID to edit: ");
        if (t == null) return false;
        String[] f = view.promptEditTask(t);
        Event event = t.getEvent();
        String current = event == null ? "general task" : "event #" + event.getId();
        if (view.askChangeEvent(current)) {
            event = null;
            if (!eventManager.getAllEvents().isEmpty()) {
                view.displayEvents(eventManager.getAllEvents());
                int eventId = view.promptOptionalEventId();
                if (eventId != 0) {
                    event = eventManager.findEvent(eventId);
                    if (event == null) view.showError("Event not found - task becomes a general task.");
                }
            }
        }
        manager.updateTask(t, f[0], f[1], event);
        whenSaved(() -> {
            logger.log("VOLUNTEER", "Task updated: #" + t.getId() + " " + t.getTitle());
            view.showSuccess("Task #" + t.getId() + " updated.");
        });
        return true;
    }

    private boolean deleteTask() {
        VolunteerTask t = selectTask("Task ID to delete: ");
        if (t == null) return false;
        if (!view.confirm("Delete task #" + t.getId() + " " + t.getTitle() + "?")) {
            view.showInfo("Delete cancelled.");
            return false;
        }
        try {
            manager.deleteTask(t.getId());
            whenSaved(() -> {
                logger.log("VOLUNTEER", "Task deleted: #" + t.getId());
                view.showSuccess("Task deleted.");
            });
            return true;
        } catch (IllegalStateException | IllegalArgumentException e) {
            view.showError(e.getMessage());
            return false;
        }
    }

    /** Helps staff choose volunteers by qualifications (skills), availability and preferences. Assignment stays manual. */
    private void findVolunteers() {
        String keyword = view.promptKeyword();
        List<Volunteer> found = manager.findBySkillOrAvailability(keyword);
        view.displayVolunteers(found);
        logger.log("VOLUNTEER", "Searched volunteers for '" + keyword + "': " + found.size() + " found");
    }

    private void issueCertificate() {
        Volunteer v = selectVolunteer("Volunteer ID for the certificate: ");
        if (v == null) return;
        try {
            view.displayCertificate(manager.generateCertificate(v.getId()));
            logger.log("VOLUNTEER", "Certificate generated for volunteer #" + v.getId() + " ("
                    + manager.getTotalHours(v.getId()) + " h)");
        } catch (IllegalStateException | IllegalArgumentException e) {
            view.showError(e.getMessage());
        }
    }

    private void removeAssignment() {
        VolunteerAssignment a = selectAssignment("Assignment ID to remove: ");
        if (a == null) return;
        if (view.confirm("Remove assignment #" + a.getId() + "?")) {
            manager.removeAssignment(a.getId());
            whenSaved(() -> {
                logger.log("VOLUNTEER", "Assignment #" + a.getId() + " removed");
                view.showSuccess("Assignment removed.");
            });
        }
    }


}
