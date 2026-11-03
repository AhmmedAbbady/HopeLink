package patterns.observer;

/** OBSERVER pattern - implemented by EventManager and DonationManager. */
public interface Subject {
    void registerObserver(Observer observer);

    void removeObserver(Observer observer);

    void notifyObservers(String eventType, String message);
}
