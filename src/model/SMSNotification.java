package model;

public class SMSNotification extends Notification {
    public static final int MAX_LENGTH = 160;

    public SMSNotification(String recipient, String message) {
        super(recipient, message);
    }

    @Override
    public String getChannel() { return "SMS"; }

    @Override
    public String send() {
        String text = getMessage().replace("\n", " ");
        if (text.length() > MAX_LENGTH) {
            text = text.substring(0, MAX_LENGTH - 3) + "...";
        }
        return "[SMS (simulated)] To: " + getRecipient() + " | " + text + " (" + text.length() + "/" + MAX_LENGTH + " chars)";
    }
}
