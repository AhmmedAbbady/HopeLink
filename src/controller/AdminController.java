package controller;

import database.JsonDatabase;
import model.Role;
import model.Session;
import model.UserAccount;
import patterns.proxy.UserAdminService;
import view.AdminView;

import java.util.List;

/**
 * CONTROLLER - Admin control panel. PROXY pattern client: it knows only UserAdminService,
 * and Main gives it an AdminProxy, so every account operation is checked before it runs.
 * A STAFF user who opens this menu is stopped by the proxy in onOpen().
 */
public class AdminController extends AbstractMenuController {
    private final UserAdminService service;
    private final Session session;
    private final AdminView view;

    public AdminController(UserAdminService service, Session session, AdminView view) {
        this.service = service;
        this.session = session;
        this.view = view;
    }

    /** Asks the proxy for the account list first; if access is denied, the menu does not open. */
    @Override
    protected boolean onOpen() {
        try {
            service.listAccounts();
            logger.log("ADMIN", "Opened admin control panel");
            return true;
        } catch (SecurityException e) {
            view.showError(e.getMessage());
            return false;
        }
    }

    @Override
    protected int showMenu() {
        UserAccount me = session.getCurrentUser();
        return view.showMenu(me == null ? "?" : me.getUsername());
    }

    @Override
    protected boolean handleChoice(int choice) {
        try {
            switch (choice) {
                case 1: view.displayAccounts(service.listAccounts()); return false;
                case 2: return createAccount();
                case 3: return editAccount();
                case 4: return resetPassword();
                case 5: return deleteAccount();
                case 6: view.displayOverview(JsonDatabase.getInstance().getStatusLines()); return false;
                default: return false;
            }
        } catch (SecurityException e) {           // e.g. the admin's own role was changed meanwhile
            view.showError(e.getMessage());
            return false;
        } catch (IllegalArgumentException | IllegalStateException e) {
            view.showError(e.getMessage());
            return false;
        }
    }

    private boolean createAccount() {
        String username = view.promptUsername();
        String password = view.promptNewPassword();
        if (password == null) {
            view.showError("The two passwords are different. Account not created.");
            return false;
        }
        Role role = view.promptRole();
        UserAccount account = service.createAccount(username, password, role);
        whenSaved(() -> {
            logger.log("ADMIN", "Account created: #" + account.getId() + " " + account.getUsername() + " (" + role + ")");
            view.showSuccess("Account #" + account.getId() + " (" + account.getUsername() + ", " + role + ") created.");
        });
        return true;
    }

    private UserAccount selectAccount(String prompt) {
        List<UserAccount> accounts = service.listAccounts();
        view.displayAccounts(accounts);
        int id = view.promptId(prompt);
        for (UserAccount a : accounts) {
            if (a.getId() == id) return a;
        }
        view.showError("Account not found.");
        return null;
    }

    private boolean isMe(UserAccount account) {
        return session.getCurrentUser() != null && session.getCurrentUser().getId() == account.getId();
    }

    private boolean editAccount() {
        UserAccount a = selectAccount("Account ID to change: ");
        if (a == null) return false;
        Role role = view.promptRoleOrKeep(a.getRole());
        boolean active = view.promptActive(a.isActive());
        if (isMe(a) && (!active || role != Role.ADMIN)) {
            view.showError("You cannot disable your own account or remove your own admin role. Ask another admin.");
            return false;
        }
        service.updateAccount(a.getId(), role, active);
        whenSaved(() -> {
            logger.log("ADMIN", "Account #" + a.getId() + " set to " + role + ", " + (active ? "active" : "disabled"));
            view.showSuccess("Account #" + a.getId() + " updated: " + role + ", " + (active ? "active" : "disabled") + ".");
        });
        return true;
    }

    private boolean resetPassword() {
        UserAccount a = selectAccount("Account ID: ");
        if (a == null) return false;
        String password = view.promptNewPassword();
        if (password == null) {
            view.showError("The two passwords are different. Password not changed.");
            return false;
        }
        service.resetPassword(a.getId(), password);
        whenSaved(() -> {
            logger.log("ADMIN", "Password reset for account #" + a.getId() + " " + a.getUsername());
            view.showSuccess("Password changed for " + a.getUsername() + ".");
        });
        return true;
    }

    private boolean deleteAccount() {
        UserAccount a = selectAccount("Account ID to delete: ");
        if (a == null) return false;
        if (isMe(a)) {
            view.showError("You cannot delete the account you are logged in with.");
            return false;
        }
        if (!view.confirm("Delete account #" + a.getId() + " " + a.getUsername() + "?")) {
            view.showInfo("Delete cancelled.");
            return false;
        }
        service.deleteAccount(a.getId());
        whenSaved(() -> {
            logger.log("ADMIN", "Account deleted: #" + a.getId() + " " + a.getUsername());
            view.showSuccess("Account deleted.");
        });
        return true;
    }
}
