package view;

/** VIEW - login screen and the one-time first-admin setup screen. */
public class LoginView {

    /** @return {username, password} */
    public String[] promptCredentials() {
        ConsoleIO.header("LOGIN");
        String username = ConsoleIO.readNonEmpty("Username: ");
        String password = ConsoleIO.readPassword("Password: ");
        return new String[]{username, password};
    }

    public void displayLoginResult(boolean ok, String message) {
        if (ok) ConsoleIO.success(message);
        else ConsoleIO.error(message);
    }

    public void showFirstAdminSetup() {
        ConsoleIO.header("FIRST-TIME SETUP - create the administrator account");
        System.out.println("  No user accounts exist yet. The account you create now will be an ADMIN.");
        System.out.println("  Username: 3-20 letters, digits, '_' or '.'.  Password: at least 6 characters.");
    }

    /** @return {username, password, repeated password} */
    public String[] promptNewAdmin() {
        String username = ConsoleIO.readNonEmpty("Admin username: ");
        String password = ConsoleIO.readPassword("Password      : ");
        String repeat = ConsoleIO.readPassword("Repeat        : ");
        return new String[]{username, password, repeat};
    }

    public void showError(String message) { ConsoleIO.error(message); }

    public void showInfo(String message) { ConsoleIO.info(message); }
}
