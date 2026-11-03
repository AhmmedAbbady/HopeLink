package view;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Scanner;

/**
 * VIEW helper - the single java.util.Scanner shared by all console views, plus
 * input-format validation (numbers, dates, emails, phones) and common output formatting.
 * Contains no business rules; controllers make every decision.
 */
public final class ConsoleIO {
    private static final Scanner SCANNER = new Scanner(System.in);
    private static final String EMAIL_REGEX = "^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$";
    private static final String PHONE_REGEX = "^\\+?[0-9][0-9 -]{6,14}$";
    public static final String LINE = "--------------------------------------------------------------------------------";

    private ConsoleIO() { }

    // ---------------- input ----------------
    public static String readLine(String prompt) {
        System.out.print(prompt);
        if (!SCANNER.hasNextLine()) {
            System.out.println();
            System.out.println("[Input stream closed] Exiting HopeLink.");
            System.exit(0);
        }
        return SCANNER.nextLine().trim();
    }

    public static int readInt(String prompt, int min, int max) {
        while (true) {
            String s = readLine(prompt);
            try {
                int value = Integer.parseInt(s);
                if (value >= min && value <= max) return value;
            } catch (NumberFormatException ignored) {
                // fall through to error message
            }
            error("Please enter a whole number between " + min + " and " + max + ".");
        }
    }

    public static int readId(String prompt) {
        return readInt(prompt, 1, Integer.MAX_VALUE);
    }

    public static String readNonEmpty(String prompt) {
        while (true) {
            String s = readLine(prompt);
            if (!s.isEmpty()) return s;
            error("This field cannot be empty.");
        }
    }

    public static double readPositiveDouble(String prompt, double max) {
        while (true) {
            Double v = parsePositive(readLine(prompt), max);
            if (v != null) return v;
            error("Please enter a positive number up to " + fmt(max) + ".");
        }
    }

    public static String readEmail(String prompt) {
        while (true) {
            String s = readLine(prompt);
            if (s.matches(EMAIL_REGEX)) return s;
            error("Invalid email format (example: name@example.com).");
        }
    }

    /** Email that may be left blank (returns ""). */
    public static String readOptionalEmail(String prompt) {
        while (true) {
            String s = readLine(prompt);
            if (s.isEmpty() || s.matches(EMAIL_REGEX)) return s;
            error("Invalid email format (or leave blank).");
        }
    }

    public static String readPhone(String prompt) {
        while (true) {
            String s = readLine(prompt);
            if (s.matches(PHONE_REGEX)) return s;
            error("Invalid phone (7-15 digits, may start with +, e.g. +201001234567).");
        }
    }

    /** Date in yyyy-MM-dd; blank means today. */
    public static LocalDate readDate(String prompt) {
        while (true) {
            String s = readLine(prompt + " (yyyy-MM-dd, Enter = today): ");
            if (s.isEmpty()) return LocalDate.now();
            try {
                return LocalDate.parse(s);
            } catch (DateTimeParseException e) {
                error("Invalid date. Use yyyy-MM-dd, e.g. 2026-12-15.");
            }
        }
    }

    // --------- "Enter keeps current value" variants for edit screens ---------
    public static String readOrKeep(String label, String current) {
        String s = readLine(label + " [" + current + "]: ");
        return s.isEmpty() ? current : s;
    }

    public static String readEmailOrKeep(String label, String current) {
        while (true) {
            String s = readLine(label + " [" + current + "]: ");
            if (s.isEmpty()) return current;
            if (s.matches(EMAIL_REGEX)) return s;
            error("Invalid email format.");
        }
    }

    public static String readPhoneOrKeep(String label, String current) {
        while (true) {
            String s = readLine(label + " [" + current + "]: ");
            if (s.isEmpty()) return current;
            if (s.matches(PHONE_REGEX)) return s;
            error("Invalid phone number.");
        }
    }

    public static double readPositiveDoubleOrKeep(String label, double current, double max) {
        while (true) {
            String s = readLine(label + " [" + String.format("%.2f", current) + "]: ");
            if (s.isEmpty()) return current;
            Double v = parsePositive(s, max);
            if (v != null) return v;
            error("Please enter a positive number up to " + fmt(max) + ".");
        }
    }

    public static LocalDate readDateOrKeep(String label, LocalDate current) {
        while (true) {
            String s = readLine(label + " (yyyy-MM-dd) [" + current + "]: ");
            if (s.isEmpty()) return current;
            try {
                return LocalDate.parse(s);
            } catch (DateTimeParseException e) {
                error("Invalid date. Use yyyy-MM-dd.");
            }
        }
    }

    public static boolean confirm(String question) {
        while (true) {
            String s = readLine(question + " (y/n): ").toLowerCase();
            if (s.equals("y") || s.equals("yes")) return true;
            if (s.equals("n") || s.equals("no")) return false;
            error("Please answer y or n.");
        }
    }

    private static String fmt(double v) {
        return v == Math.floor(v) ? String.format("%,.0f", v) : String.format("%,.2f", v);
    }

    private static Double parsePositive(String s, double max) {
        try {
            double v = Double.parseDouble(s);
            if (v > 0 && v <= max && !Double.isNaN(v)) return v;
        } catch (NumberFormatException ignored) {
            // invalid
        }
        return null;
    }

    // ---------------- output ----------------
    public static void header(String title) {
        System.out.println();
        System.out.println(LINE);
        System.out.println("  " + title);
        System.out.println(LINE);
    }

    public static void printList(String title, String columns, List<?> items) {
        header(title);
        if (items.isEmpty()) {
            System.out.println("  (no records)");
            return;
        }
        System.out.println(columns);
        for (Object item : items) {
            System.out.println(item);
        }
        System.out.println("  " + items.size() + " record(s)");
    }

    public static void success(String message) { System.out.println("  [OK] " + message); }

    public static void error(String message) { System.out.println("  [!] " + message); }

    public static void info(String message) { System.out.println("  [i] " + message); }
}
