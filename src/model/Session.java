package model;

/** Who is logged in right now. Kept in memory only; it is never saved to the file. */
public class Session {
    private UserAccount currentUser;

    public void setCurrentUser(UserAccount user) { this.currentUser = user; }

    public void clear() { this.currentUser = null; }

    public UserAccount getCurrentUser() { return currentUser; }

    public boolean isLoggedIn() { return currentUser != null && currentUser.isActive(); }

    /** Reads the role live, so a role change or a disabled account takes effect at once. */
    public boolean isAdmin() { return isLoggedIn() && currentUser.isAdmin(); }
}
