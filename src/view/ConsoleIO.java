package view;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Scanner;

import patterns.adapter.LineInput;
import patterns.adapter.ScannerInputAdapter;

/**
 * VIEW helper - the single java.util.Scanner shared by all console views, plus
 * input-format validation (numbers, dates, emails, phones) and common output formatting.
 * Contains no business rules; controllers make every decision.
 */
public final class ConsoleIO {
    /** ADAPTER client: ConsoleIO reads through the LineInput target, never from Scanner directly. */
    private static LineInput input;
    /** True while a password is being read, so the window version can hide what is typed. */
    private static volatile boolean readingPassword = false;
    /** The window version turns this off: there the password must come from the window, not the terminal. */
    private static volatile boolean terminalMasking = true;
    private static final String EMAIL_REGEX = "^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$";
    private static final String PHONE_REGEX = "^\\+?[0-9][0-9 -]{6,14}$";
    public static final String LINE = "--------------------------------------------------------------------------------";

    private ConsoleIO() { }

    // ---------------- input ----------------
    /** Main gives ConsoleIO its input source (a ScannerInputAdapter) before any menu opens. */
    public static synchronized void setInput(LineInput newInput) {
        if (newInput == null) throw new IllegalArgumentException("Input source is required");
        input = newInput;
    }

    private static synchronized LineInput input() {
        if (input == null) input = new ScannerInputAdapter(new Scanner(System.in)); // fallback, e.g. in tests
        return input;
    }

    public static String readLine(String prompt) {
        System.out.print(prompt);
        String line = input().readLine();
        if (line == null) {
            System.out.println();
            System.out.println("[Input stream closed] Exiting HopeLink.");
            System.exit(0);
        }
        return line.trim();
    }

    /**
     * Reads a password. In a real terminal the typing is hidden (System.console()).
     * When input comes from a file or the HopeLink window, it is read as a normal line.
     */
    public static String readPassword(String prompt) {
        readingPassword = true;
        try {
            java.io.Console console = System.console();
            if (terminalMasking && console != null && input instanceof ScannerInputAdapter) {
                char[] chars = console.readPassword(prompt);   // typing is hidden in a real terminal
                if (chars == null) endOfInput();
                return new String(chars);
            }
            System.out.print(prompt);
            String line = input().readLine();
            if (line == null) endOfInput();
            return line;
        } finally {
            readingPassword = false;
        }
    }

    public static boolean isReadingPassword() { return readingPassword; }

    /** Called by GuiMain: read passwords from the window (masked there), never from the terminal. */
    public static void disableTerminalMasking() { terminalMasking = false; }

    private static void endOfInput() {
        System.out.println();
        System.out.println("[Input stream closed] Exiting HopeLink.");
        System.exit(0);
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
