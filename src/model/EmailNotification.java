package model;

public class EmailNotification extends Notification {
    private String subject;

    public EmailNotification(String recipient, String message) {
        super(recipient, message);
        this.subject = "HopeLink Notification";
    }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    @Override
    public String getChannel() { return "EMAIL"; }

    @Override
    public String send() {
        return "[EMAIL (simulated)] To: " + getRecipient() + " | Subject: " + subject + "\n"
                + "        " + getMessage().replace("\n", "\n        ");
    }
}
