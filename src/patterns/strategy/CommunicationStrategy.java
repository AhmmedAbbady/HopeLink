package patterns.strategy;

import model.Person;

/** STRATEGY pattern - one interchangeable way of contacting someone. */
public interface CommunicationStrategy {

    /** Sends the message and returns the console text describing the delivery. */
    String send(String recipient, String message);

    String getChannelName();

    /** Hint shown to the user when typing a recipient. */
    String getRecipientHint();

    boolean isValidRecipient(String recipient);

    /** Picks the right contact detail of a person for this channel, or null if none. */
    String resolveRecipient(Person person);
}
