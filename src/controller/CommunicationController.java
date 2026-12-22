package controller;

import model.Person;
import model.managers.BeneficiaryManager;
import model.managers.DonationManager;
import model.managers.VolunteerManager;
import patterns.strategy.CommunicationContext;
import patterns.strategy.CommunicationStrategy;
import patterns.strategy.EmailStrategy;
import patterns.strategy.SMSStrategy;
import patterns.strategy.SocialMediaStrategy;
import view.CommunicationView;

import java.util.ArrayList;
import java.util.List;

/** CONTROLLER - Communication menu. Selects a STRATEGY at runtime and sends through CommunicationContext. */
public class CommunicationController extends AbstractMenuController {
    private final CommunicationContext context;
    private final DonationManager donationManager;
    private final VolunteerManager volunteerManager;
    private final BeneficiaryManager beneficiaryManager;
    private final CommunicationView view;

    public CommunicationController(CommunicationContext context, DonationManager donationManager,
                                   VolunteerManager volunteerManager, BeneficiaryManager beneficiaryManager,
                                   CommunicationView view) {
        this.context = context;
        this.donationManager = donationManager;
        this.volunteerManager = volunteerManager;
        this.beneficiaryManager = beneficiaryManager;
        this.view = view;
    }

    @Override
    protected boolean onOpen() {
        logger.log("COMMUNICATION", "Opened Communication menu");
        return true;
    }

    @Override
    protected int showMenu() {
        String current = context.hasStrategy() ? context.getStrategy().getChannelName() : "none";
        return view.showMenu(current);
    }

    /** Messages are simulated and the history is not saved, so nothing here needs a save. */
    @Override
    protected boolean handleChoice(int choice) {
        switch (choice) {
            case 1: selectStrategy(); break;
            case 2: sendToRecipient(); break;
            case 3: broadcast(); break;
            case 4: view.displayHistory(context.getHistory());
                    logger.log("COMMUNICATION", "Viewed message history"); break;
            default: break;
        }
        return false;
    }

    private void selectStrategy() {
        CommunicationStrategy strategy;
        switch (view.promptStrategy()) {
            case 1: strategy = new EmailStrategy(); break;
            case 2: strategy = new SMSStrategy(); break;
            default: strategy = new SocialMediaStrategy(); break;
        }
        context.setStrategy(strategy);
        logger.log("STRATEGY", "Communication strategy set to " + strategy.getChannelName());
        view.showSuccess("Strategy set to " + strategy.getChannelName() + ".");
    }

    private void sendToRecipient() {
        if (!context.hasStrategy()) {
            view.showInfo("No strategy selected yet - choose one now.");
            selectStrategy();
        }
        CommunicationStrategy strategy = context.getStrategy();
        String recipient = view.promptRecipient(strategy.getRecipientHint());
        while (!strategy.isValidRecipient(recipient)) {
            view.showError("Not a valid recipient for " + strategy.getChannelName() + ".");
            recipient = view.promptRecipient(strategy.getRecipientHint());
        }
        String message = view.promptMessage();
        String output = context.send(recipient, message);
        view.displaySendResult(output);
        logger.log("COMMUNICATION", strategy.getChannelName() + " message sent to " + recipient);
        view.showSuccess("Message sent via " + strategy.getChannelName() + ".");
    }

    private void broadcast() {
        if (!context.hasStrategy()) {
            view.showInfo("No strategy selected yet - choose one now.");
            selectStrategy();
        }
        CommunicationStrategy strategy = context.getStrategy();
        int group = view.promptGroup();
        List<Person> people = new ArrayList<>();
        String groupName;
        if (group == 1) {
            people.addAll(donationManager.getAllDonors());
            groupName = "donors";
        } else if (group == 2) {
            people.addAll(volunteerManager.getAllVolunteers());
            groupName = "volunteers";
        } else {
            people.addAll(beneficiaryManager.getAllBeneficiaries());
            groupName = "beneficiaries";
        }
        if (people.isEmpty()) {
            view.showError("There are no " + groupName + " to message.");
            return;
        }
        String message = view.promptMessage();
        int sent = 0;
        int skipped = 0;
        for (Person p : people) {
            String recipient = strategy.resolveRecipient(p);
            if (recipient == null) {
                skipped++;
                continue;
            }
            view.displaySendResult(context.send(recipient, message));
            sent++;
        }
        logger.log("COMMUNICATION", "Broadcast via " + strategy.getChannelName() + " to " + groupName
                + ": " + sent + " sent, " + skipped + " skipped");
        view.showSuccess(sent + " message(s) sent" + (skipped > 0 ? ", " + skipped + " skipped (no valid contact)." : "."));
    }
}
