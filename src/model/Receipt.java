package model;

/** DECORATOR pattern - Component interface. */
public interface Receipt {
    /** Full receipt text. */
    String getDescription();

    /** Receipt processing cost (base issuance fee plus each add-on). */
    double getCost();
}
