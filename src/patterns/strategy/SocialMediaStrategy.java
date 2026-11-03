package patterns.strategy;

import model.Person;
import patterns.factory.NotificationFactory;

public class SocialMediaStrategy implements CommunicationStrategy {
    private static final String HANDLE_REGEX = "^@[A-Za-z0-9_.]{2,30}$";

    @Override
    public String send(String recipient, String message) {
        return NotificationFactory.createNotification("SOCIAL", recipient, message).send();
    }

    @Override
    public String getChannelName() { return "Social Media"; }

    @Override
    public String getRecipientHint() { return "social handle, e.g. @hopelink_fan"; }

    @Override
    public boolean isValidRecipient(String recipient) {
        return recipient != null && recipient.matches(HANDLE_REGEX);
    }

    @Override
    public String resolveRecipient(Person person) {
        String handle = "@" + person.getName().replaceAll("[^A-Za-z0-9_.]", "").toLowerCase();
        return isValidRecipient(handle) ? handle : null;
    }
}
