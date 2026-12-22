package model;

public class SocialMediaNotification extends Notification {
    private static final String HASHTAGS = "#HopeLink #GiveHope";

    public SocialMediaNotification(String recipient, String message) {
        super(recipient, message);
    }

    @Override
    public String getChannel() { return "SOCIAL"; }

    @Override
    public String send() {
        return "[SOCIAL (simulated)] Posted on HopeLink page, mentioning " + getRecipient() + ": \""
                + getMessage().replace("\n", " ") + "\" " + HASHTAGS;
    }
}
