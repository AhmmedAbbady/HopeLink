package patterns.strategy;

import model.Person;
import patterns.factory.NotificationFactory;

public class EmailStrategy implements CommunicationStrategy {
    private static final String EMAIL_REGEX = "^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$";

    @Override
    public String send(String recipient, String message) {
        return NotificationFactory.createNotification("EMAIL", recipient, message).send();
    }

    @Override
    public String getChannelName() { return "Email"; }

    @Override
    public String getRecipientHint() { return "email address, e.g. name@example.com"; }

    @Override
    public boolean isValidRecipient(String recipient) {
        return recipient != null && recipient.matches(EMAIL_REGEX);
    }

    @Override
    public String resolveRecipient(Person person) {
        return isValidRecipient(person.getEmail()) ? person.getEmail() : null;
    }
}
