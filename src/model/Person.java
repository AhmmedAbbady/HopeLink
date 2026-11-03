package model;

/**
 * Abstract base for every person HopeLink tracks (Donor, Volunteer, Beneficiary).
 */
public abstract class Person {
    private final int id;
    private String name;
    private String email;
    private String phone;

    protected Person(int id, String name, String email, String phone) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.phone = phone;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    /** Role label such as "Donor" or "Volunteer". */
    public abstract String getRole();
}
