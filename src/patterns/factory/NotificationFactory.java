package patterns.factory;

import model.EmailNotification;
import model.Notification;
import model.SMSNotification;
import model.SocialMediaNotification;

/**
 * FACTORY pattern - creates the right Notification subclass for a channel name.
 */
public final class NotificationFactory {

    private NotificationFactory() { }

    public static Notification createNotification(String channel) {
        return createNotification(channel, "", "");
    }

    public static Notification createNotification(String channel, String recipient, String message) {
        if (channel == null) throw new IllegalArgumentException("Channel is required");
        switch (channel.trim().toUpperCase().replace("_", "").replace(" ", "")) {
            case "EMAIL":
                return new EmailNotification(recipient, message);
            case "SMS":
                return new SMSNotification(recipient, message);
            case "SOCIAL":
            case "SOCIALMEDIA":
                return new SocialMediaNotification(recipient, message);
            default:
                throw new IllegalArgumentException("Unknown notification channel: " + channel);
        }
    }
}
