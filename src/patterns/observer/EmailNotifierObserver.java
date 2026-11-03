package patterns.observer;

import model.Notification;
import patterns.factory.NotificationFactory;
import patterns.singleton.SystemLogger;

/** OBSERVER pattern - concrete observer that emails the staff coordinator about every change. */
public class EmailNotifierObserver implements Observer {
    private final String staffEmail;

    public EmailNotifierObserver(String staffEmail) {
        this.staffEmail = staffEmail;
    }

    public String getStaffEmail() { return staffEmail; }

    @Override
    public void update(String eventType, String message) {
        Notification email = NotificationFactory.createNotification("EMAIL", staffEmail, "[" + eventType + "] " + message);
        System.out.println("  >> [EmailNotifierObserver] " + email.send());
        SystemLogger.getInstance().log("OBSERVER", "Email alert for " + eventType + " sent to " + staffEmail);
    }
}
