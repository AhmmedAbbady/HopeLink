package patterns.proxy;

import model.Role;
import model.UserAccount;

import java.util.List;

/**
 * PROXY pattern - Subject.
 * The user-account operations of the admin control panel. AdminController only knows this
 * interface; Main gives it an AdminProxy, which wraps the real UserManager.
 */
public interface UserAdminService {
    UserAccount createAccount(String username, String password, Role role);

    List<UserAccount> listAccounts();

    void updateAccount(int id, Role role, boolean active);

    void resetPassword(int id, String newPassword);

    void deleteAccount(int id);
}
