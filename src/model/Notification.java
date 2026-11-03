package model;

import java.time.LocalDateTime;

/** Abstract notification; concrete channels are created by NotificationFactory. */
public abstract class Notification {
    private String recipient;
    private String message;
    private final LocalDateTime createdAt;

    protected Notification(String recipient, String message) {
        this.recipient = recipient;
        this.message = message;
        this.createdAt = LocalDateTime.now();
    }

    public String getRecipient() { return recipient; }
    public void setRecipient(String recipient) { this.recipient = recipient; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    /** EMAIL, SMS or SOCIAL. */
    public abstract String getChannel();

    /** Simulates delivery and returns the console text describing what was sent. */
    public abstract String send();
}
