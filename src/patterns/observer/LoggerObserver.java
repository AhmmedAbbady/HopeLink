package patterns.observer;

import patterns.singleton.SystemLogger;

/** OBSERVER pattern - concrete observer that writes every change to the System Log. */
public class LoggerObserver implements Observer {

    @Override
    public void update(String eventType, String message) {
        SystemLogger.getInstance().log("OBSERVER", eventType + ": " + message);
        System.out.println("  >> [LoggerObserver] logged " + eventType + " -> " + message);
    }
}
