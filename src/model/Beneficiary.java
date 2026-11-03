package model;

public class Beneficiary extends Person {
    private String needs;

    /** Email is optional for beneficiaries (empty string when not provided). */
    public Beneficiary(int id, String name, String email, String phone, String needs) {
        super(id, name, email, phone);
        this.needs = needs;
    }

    public String getNeeds() { return needs; }
    public void setNeeds(String needs) { this.needs = needs; }

    @Override
    public String getRole() { return "Beneficiary"; }

    @Override
    public String toString() {
        String email = getEmail() == null || getEmail().isEmpty() ? "-" : getEmail();
        return String.format("#%-3d %-20s %-14s %-24s %s", getId(), getName(), getPhone(), email, needs);
    }
}
