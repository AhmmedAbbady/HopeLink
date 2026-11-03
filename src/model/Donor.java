package model;

public class Donor extends Person {
    private String address;

    public Donor(int id, String name, String email, String phone, String address) {
        super(id, name, email, phone);
        this.address = address;
    }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    @Override
    public String getRole() { return "Donor"; }

    @Override
    public String toString() {
        return String.format("#%-3d %-20s %-26s %-14s %s",
                getId(), getName(), getEmail(), getPhone(), address);
    }
}
