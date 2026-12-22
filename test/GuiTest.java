import view.ConsoleIO;

import javax.swing.AbstractButton;
import javax.swing.JFrame;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Frame;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Drives the real HopeLink window (GuiMain) like a user: types each line of a script into the
 * input box and presses Send, waiting for the program to answer each time.
 * Checks: the input box hides the typing for every password prompt, no password appears in the
 * window text, and the session ends normally.
 *
 *   java -Dhopelink.db=<data file> -cp out GuiTest <script file> <transcript file> <password> [<password> ...]
 * In a script line, {TICKET} is replaced by the code on the last ticket printed in the window.
 */
public class GuiTest {
    private static JTextArea output;
    private static JPasswordField input;
    private static AbstractButton send;

    public static void main(String[] args) throws Exception {
        List<String> script = Files.readAllLines(Paths.get(args[0]), StandardCharsets.UTF_8);
        final java.io.PrintStream out = System.out; // GuiMain redirects System.out into the window
        Thread app = new Thread(() -> {
            try {
                GuiMain.main(new String[0]);
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
        app.setDaemon(true);
        app.start();

        JFrame frame = null;
        for (int i = 0; i < 100 && frame == null; i++) {
            Thread.sleep(100);
            for (Frame f : Frame.getFrames()) if (f instanceof JFrame && f.isVisible()) frame = (JFrame) f;
        }
        if (frame == null) throw new IllegalStateException("window did not open");
        find(frame.getContentPane());
        waitIdle();

        int masked = 0;
        int passwordPrompts = 0;
        Pattern ticket = Pattern.compile("EVENT TICKET +(HL-\\d+-\\d+-[A-Z0-9]{4})");
        for (String raw : script) {
            String line = raw;
            if (line.contains("{TICKET}")) {
                Matcher m = ticket.matcher(output.getText());
                String last = null;
                while (m.find()) last = m.group(1);
                line = line.replace("{TICKET}", last == null ? "none" : last);
            }
            if (ConsoleIO.isReadingPassword()) {
                passwordPrompts++;
                Thread.sleep(250); // let the window's 100 ms timer switch the echo character
                if (input.getEchoChar() != 0) masked++;
            }
            final String text = line;
            SwingUtilities.invokeAndWait(() -> {
                input.setText(text);
                send.doClick();
            });
            waitIdle();
            if (output.getText().contains("Session ended")) break;
        }
        for (int i = 0; i < 50 && !output.getText().contains("Session ended"); i++) Thread.sleep(100);

        String all = output.getText();
        Files.write(Paths.get(args[1]), all.getBytes(StandardCharsets.UTF_8));
        boolean leaked = false;
        for (int i = 2; i < args.length; i++) leaked |= all.contains(args[i]);
        int errors = 0;
        Matcher err = Pattern.compile("Please enter a whole number|Exception").matcher(all);
        while (err.find()) errors++;

        out.println("password prompts: " + passwordPrompts + ", masked: " + masked);
        out.println("password visible in window: " + (leaked ? "YES" : "no"));
        out.println("menu-input errors / exceptions: " + errors);
        out.println("session ended normally: " + all.contains("Session ended"));
        boolean ok = passwordPrompts > 0 && masked == passwordPrompts && !leaked && errors == 0
                && all.contains("Session ended");
        out.println(ok ? "GUI TEST PASSED" : "GUI TEST FAILED");
        System.exit(ok ? 0 : 1);
    }

    private static void find(Container c) {
        for (Component k : c.getComponents()) {
            if (k instanceof JTextArea) output = (JTextArea) k;
            if (k instanceof JPasswordField) input = (JPasswordField) k;
            if (k instanceof AbstractButton && "Send".equals(((AbstractButton) k).getText())) send = (AbstractButton) k;
            if (k instanceof Container) find((Container) k);
        }
    }

    /** Waits until the window text stops changing (the program is waiting for input again). */
    private static void waitIdle() throws InterruptedException {
        int last = -1;
        int stable = 0;
        while (stable < 3) {
            Thread.sleep(60);
            int now = output.getText().length();
            stable = now == last ? stable + 1 : 0;
            last = now;
        }
    }
}
