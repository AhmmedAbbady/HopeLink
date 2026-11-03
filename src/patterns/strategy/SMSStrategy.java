package patterns.strategy;

import model.Person;
import patterns.factory.NotificationFactory;

public class SMSStrategy implements CommunicationStrategy {
    private static final String PHONE_REGEX = "^\\+?[0-9][0-9 -]{6,14}$";

    @Override
    public String send(String recipient, String message) {
        return NotificationFactory.createNotification("SMS", recipient, message).send();
    }

    @Override
    public String getChannelName() { return "SMS"; }

    @Override
    public String getRecipientHint() { return "phone number, e.g. +201001234567"; }

    @Override
    public boolean isValidRecipient(String recipient) {
        return recipient != null && recipient.matches(PHONE_REGEX);
    }

    @Override
    public String resolveRecipient(Person person) {
        return isValidRecipient(person.getPhone()) ? person.getPhone() : null;
    }
}
