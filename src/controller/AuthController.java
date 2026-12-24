package controller;

import model.Session;
import model.UserAccount;
import model.managers.UserManager;
import patterns.singleton.SystemLogger;
import view.LoginView;

/**
 * CONTROLLER - login, logout and the one-time first-admin setup.
 * It uses UserManager directly (not the proxy) because nobody is logged in yet,
 * and it only calls hasAccounts(), createFirstAdmin() and authenticate().
 * Not a menu loop, so it does not extend AbstractMenuController.
 */
public class AuthController {
    private static final int MAX_ATTEMPTS = 3;

    private final UserManager users;
    private final Session session;
    private final LoginView view;
    private final SystemLogger logger = SystemLogger.getInstance();

    public AuthController(UserManager users, Session session, LoginView view) {
        this.users = users;
        this.session = session;
        this.view = view;
    }

    /** @return true when someone is logged in; false if login is not possible or failed 3 times */
    public boolean login() {
        if (!users.hasAccounts()) {
            if (!users.isFirstAdminSetupAllowed()) {
                logger.log("AUTH", "Login impossible: no accounts and first-admin setup not allowed");
                view.showError("No user accounts could be loaded, and a new administrator cannot be created for this data.");
                return false;
            }
            return setupFirstAdmin();
        }
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            String[] c = view.promptCredentials();
            UserAccount account = users.authenticate(c[0], c[1]);
            if (account != null) {
                session.setCurrentUser(account);
                logger.log("AUTH", "Login: " + account.getUsername() + " (" + account.getRole() + ")");
                view.displayLoginResult(true, "Welcome, " + account.getUsername() + " (" + account.getRole() + ").");
                return true;
            }
            logger.log("AUTH", "Failed login for username '" + c[0] + "'");
            // the same message for a wrong name, a wrong password or a disabled account
            view.displayLoginResult(false, "Wrong username or password, or the account is disabled. "
                    + (MAX_ATTEMPTS - attempt) + " attempt(s) left.");
        }
        logger.log("AUTH", "Too many failed logins - session ended");
        return false;
    }

    public void logout() {
        UserAccount user = session.getCurrentUser();
        session.clear();
        if (user != null) {
            logger.log("AUTH", "Logout: " + user.getUsername());
            view.showInfo("Logged out " + user.getUsername() + ".");
        }
    }

    private boolean setupFirstAdmin() {
        view.showFirstAdminSetup();
        while (true) {
            String[] f = view.promptNewAdmin();
            if (!f[1].equals(f[2])) {
                view.showError("The two passwords are different. Try again.");
                continue;
            }
            try {
                UserAccount admin = users.createFirstAdmin(f[0], f[1]);
                session.setCurrentUser(admin);
                logger.log("AUTH", "First admin account created: " + admin.getUsername());
                view.displayLoginResult(true, "Admin account '" + admin.getUsername() + "' created. You are logged in.");
                return true;
            } catch (IllegalArgumentException e) {
                view.showError(e.getMessage());
            }
        }
    }
}
