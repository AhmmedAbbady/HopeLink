package model;

/**
 * A login account. The password itself is never stored: passwordHash holds a salted
 * PBKDF2 hash made by UserManager.
 */
public class UserAccount {
    private final int id;
    private final String username;
    private String passwordHash;
    private Role role;
    private boolean active;

    public UserAccount(int id, String username, String passwordHash, Role role, boolean active) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.active = active;
    }

    public int getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public boolean isAdmin() { return role == Role.ADMIN; }

    @Override
    public String toString() {
        return String.format("#%-3d %-20s %-6s %s", id, username, role, active ? "active" : "DISABLED");
    }
}
