package model.managers;

import model.Role;
import model.UserAccount;
import patterns.proxy.UserAdminService;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MODEL - stores user accounts. PROXY pattern - RealSubject: it does the real work, and
 * AdminProxy checks the session before calling it.
 * Rules: usernames are unique (ignoring case); passwords are stored only as salted hashes;
 * the last active admin can never be deleted, disabled or changed to STAFF.
 */
public class UserManager implements UserAdminService {
    public static final int MIN_PASSWORD_LENGTH = 6;
    private static final String USERNAME_REGEX = "^[A-Za-z0-9_.]{3,20}$";
    private static final int ITERATIONS = 20000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final List<UserAccount> accounts = new ArrayList<>();
    private int nextUserId = 1;
    private boolean firstAdminSetupAllowed = false;

    // ---------------- login (used by AuthController, no proxy: nobody is logged in yet) ----------------
    /** @return the account if the username and password match an ACTIVE account, otherwise null */
    public UserAccount authenticate(String username, String password) {
        UserAccount account = findByUsername(username);
        if (account == null || !account.isActive() || password == null) return null;
        return verify(password, account.getPasswordHash()) ? account : null;
    }

    public boolean hasAccounts() { return !accounts.isEmpty(); }

    /** Main sets this after loading: true only for a new installation or a verified Phase 1 file. */
    public void setFirstAdminSetupAllowed(boolean allowed) { this.firstAdminSetupAllowed = allowed; }

    public boolean isFirstAdminSetupAllowed() { return firstAdminSetupAllowed && !hasAccounts(); }

    public UserAccount createFirstAdmin(String username, String password) {
        if (!isFirstAdminSetupAllowed()) {
            throw new IllegalStateException("First-admin setup is not allowed for this data file.");
        }
        UserAccount admin = createAccount(username, password, Role.ADMIN);
        firstAdminSetupAllowed = false;
        return admin;
    }

    // ---------------- UserAdminService (reached through AdminProxy) ----------------
    @Override
    public UserAccount createAccount(String username, String password, Role role) {
        String name = username == null ? "" : username.trim();
        if (!name.matches(USERNAME_REGEX)) {
            throw new IllegalArgumentException("Username must be 3-20 letters, digits, '_' or '.'.");
        }
        if (findByUsername(name) != null) {
            throw new IllegalArgumentException("Username '" + name + "' is already taken.");
        }
        if (role == null) throw new IllegalArgumentException("Role is required.");
        checkPassword(password);
        UserAccount account = new UserAccount(nextUserId++, name, hash(password), role, true);
        accounts.add(account);
        return account;
    }

    @Override
    public List<UserAccount> listAccounts() { return Collections.unmodifiableList(accounts); }

    @Override
    public void updateAccount(int id, Role role, boolean active) {
        UserAccount account = require(id);
        if (role == null) throw new IllegalArgumentException("Role is required.");
        boolean losesAdmin = account.isAdmin() && account.isActive() && (role != Role.ADMIN || !active);
        if (losesAdmin && countActiveAdmins() == 1) {
            throw new IllegalStateException(account.getUsername()
                    + " is the last active admin and must stay an active ADMIN.");
        }
        account.setRole(role);
        account.setActive(active);
    }

    @Override
    public void resetPassword(int id, String newPassword) {
        UserAccount account = require(id);
        checkPassword(newPassword);
        account.setPasswordHash(hash(newPassword));
    }

    @Override
    public void deleteAccount(int id) {
        UserAccount account = require(id);
        if (account.isAdmin() && account.isActive() && countActiveAdmins() == 1) {
            throw new IllegalStateException(account.getUsername() + " is the last active admin and cannot be deleted.");
        }
        accounts.remove(account);
    }

    // ---------------- helpers ----------------
    public UserAccount findById(int id) {
        for (UserAccount a : accounts) {
            if (a.getId() == id) return a;
        }
        return null;
    }

    public UserAccount findByUsername(String username) {
        if (username == null) return null;
        for (UserAccount a : accounts) {
            if (a.getUsername().equalsIgnoreCase(username.trim())) return a;
        }
        return null;
    }

    public int countActiveAdmins() {
        int n = 0;
        for (UserAccount a : accounts) {
            if (a.isAdmin() && a.isActive()) n++;
        }
        return n;
    }

    private UserAccount require(int id) {
        UserAccount account = findById(id);
        if (account == null) throw new IllegalArgumentException("Account #" + id + " not found.");
        return account;
    }

    private static void checkPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
    }

    /** Salted PBKDF2-SHA256 hash, saved as pbkdf2$iterations$salt$hash (Base64). */
    static String hash(String password) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        Base64.Encoder b64 = Base64.getEncoder();
        return "pbkdf2$" + ITERATIONS + "$" + b64.encodeToString(salt) + "$"
                + b64.encodeToString(pbkdf2(password, salt, ITERATIONS));
    }

    static boolean verify(String password, String stored) {
        try {
            String[] parts = stored.split("\\$");
            if (parts.length != 4 || !"pbkdf2".equals(parts[0])) return false;
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            return MessageDigest.isEqual(expected, pbkdf2(password, salt, iterations));
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static byte[] pbkdf2(String password, byte[] salt, int iterations) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing is not available: " + e.getMessage(), e);
        }
    }

    // ---------------- persistence support (JsonDatabase only) ----------------
    public void clearAll() {
        accounts.clear();
        nextUserId = 1;
    }

    public void restoreAccount(UserAccount account) {
        if (findByUsername(account.getUsername()) != null) {
            throw new IllegalArgumentException("Duplicate username '" + account.getUsername() + "' in data file");
        }
        accounts.add(account);
        nextUserId = Math.max(nextUserId, account.getId() + 1);
    }

    /** After a rollback: copies the restored values into the old account objects and keeps using those. */
    public void reuseAccounts(List<UserAccount> old) {
        for (UserAccount account : old) {
            UserAccount restored = findById(account.getId());
            if (restored == null) continue;     // it was created by the change that is being undone
            account.setPasswordHash(restored.getPasswordHash());
            account.setRole(restored.getRole());
            account.setActive(restored.isActive());
            accounts.set(accounts.indexOf(restored), account);
        }
    }

    public Map<String, Integer> getNextIds() {
        Map<String, Integer> ids = new LinkedHashMap<>();
        ids.put("user", nextUserId);
        return ids;
    }

    public void restoreNextIds(Map<String, Integer> ids) {
        if (ids.containsKey("user")) nextUserId = Math.max(nextUserId, ids.get("user"));
    }
}
