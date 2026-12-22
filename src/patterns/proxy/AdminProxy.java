package patterns.proxy;

import model.Role;
import model.Session;
import model.UserAccount;
import model.managers.UserManager;
import patterns.singleton.SystemLogger;

import java.util.List;

/**
 * PROXY pattern - Proxy (protection proxy).
 * Has the same interface as UserManager (the RealSubject). Before passing any call on,
 * requireAdmin() checks the Session: only a logged-in, active ADMIN gets through.
 * Everyone else gets a SecurityException, and the attempt is written to the System Log.
 */
public class AdminProxy implements UserAdminService {
    private final UserManager real;
    private final Session session;
    private final SystemLogger logger = SystemLogger.getInstance();

    public AdminProxy(UserManager real, Session session) {
        this.real = real;
        this.session = session;
    }

    private void requireAdmin(String operation) {
        if (!session.isAdmin()) {
            String who = session.getCurrentUser() == null ? "nobody" : session.getCurrentUser().getUsername();
            logger.log("PROXY", "DENIED " + operation + " for " + who);
            throw new SecurityException("Access denied: only an administrator can manage user accounts.");
        }
        logger.log("PROXY", "Allowed " + operation + " for " + session.getCurrentUser().getUsername());
    }

    @Override
    public UserAccount createAccount(String username, String password, Role role) {
        requireAdmin("createAccount");
        return real.createAccount(username, password, role);
    }

    @Override
    public List<UserAccount> listAccounts() {
        requireAdmin("listAccounts");
        return real.listAccounts();
    }

    @Override
    public void updateAccount(int id, Role role, boolean active) {
        requireAdmin("updateAccount");
        real.updateAccount(id, role, active);
    }

    @Override
    public void resetPassword(int id, String newPassword) {
        requireAdmin("resetPassword");
        real.resetPassword(id, newPassword);
    }

    @Override
    public void deleteAccount(int id) {
        requireAdmin("deleteAccount");
        real.deleteAccount(id);
    }
}
