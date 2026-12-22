package util;

/**
 * CRUD Lookup Table for the Donations module.
 * Rows = user functions, columns = entities, cells = C / R / U / D.
 */
public final class LookupTable {
    private static final String[] ENTITIES = {"Donor", "Donation", "Receipt", "Notification"};

    private static final String[][] ROWS = {
            // function            Donor  Donation Receipt Notification
            {"Add new donor",       "C",   "",      "",     ""},
            {"View donor list",     "R",   "",      "",     ""},
            {"Edit donor info",     "U",   "",      "U",    ""},
            {"Delete donor",        "D",   "R",     "",     ""},
            {"Record donation",     "R",   "C",     "",     "C"},
            {"View donations",      "R",   "R",     "",     ""},
            {"Edit donation",       "",    "U",     "U",    "C"},
            {"Delete donation",     "",    "D",     "D",    "C"},
            {"Undo donation action", "R",  "C/U/D", "C/U",  "C"},
            {"Donor giving history", "R",  "R",     "",     ""},
            {"Generate receipt",    "R",   "R",     "C",    ""},
            {"View receipt",        "",    "R",     "R",    ""},
            {"Send receipt email",  "R",   "R",     "R",    "C"},
    };

    private LookupTable() { }

    public static String render() {
        StringBuilder sb = new StringBuilder();
        String border = "+------------------------+--------+----------+---------+--------------+";
        sb.append(border).append('\n');
        sb.append(String.format("| %-22s | %-6s | %-8s | %-7s | %-12s |%n",
                "User Function", ENTITIES[0], ENTITIES[1], ENTITIES[2], ENTITIES[3]));
        sb.append(border).append('\n');
        for (String[] row : ROWS) {
            sb.append(String.format("| %-22s | %-6s | %-8s | %-7s | %-12s |%n",
                    row[0], center(row[1], 6), center(row[2], 8), center(row[3], 7), center(row[4], 12)));
        }
        sb.append(border).append('\n');
        sb.append("Legend: C = Create, R = Read, U = Update, D = Delete\n");
        sb.append("Notification 'C' = an EmailNotification created by NotificationFactory\n");
        sb.append("(via EmailNotifierObserver for donation changes, or directly when emailing a receipt).");
        return sb.toString();
    }

    public static void print() {
        System.out.println(render());
    }

    private static String center(String s, int width) {
        int pad = (width - s.length()) / 2;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pad; i++) sb.append(' ');
        return sb.append(s).toString();
    }
}
