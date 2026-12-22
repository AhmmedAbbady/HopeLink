import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JPasswordField;
import javax.swing.Timer;
import view.ConsoleIO;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Swing launcher for HopeLink.
 *
 * Opens a window and runs the unchanged console application (Main) inside it:
 *  - System.out / System.err are redirected into a JTextArea
 *  - System.in is fed from the input box (and quick-input buttons)
 *  - while ConsoleIO asks for a password, the input box hides the typing and the echo shows ********
 *
 * "java Main" still runs the plain console version.
 */
public class GuiMain {

    private static final int MAX_CHARS = 400_000; // keep the text area from growing forever

    private final LinkedBlockingQueue<Integer> inputBytes = new LinkedBlockingQueue<>();
    private JFrame frame;
    private JTextArea output;
    private JPasswordField input;   // shows text normally; hides it while a password is asked
    private JButton sendButton;

    public static void main(String[] args) throws Exception {
        final GuiMain gui = new GuiMain();
        SwingUtilities.invokeAndWait(new Runnable() {
            public void run() { gui.buildWindow(); }
        });
        gui.redirectStreams();   // must happen before ConsoleIO creates its Scanner
        ConsoleIO.disableTerminalMasking(); // passwords come from the window, masked there
        gui.startApplication(args);
    }

    // ------------------------------------------------------------------ window
    private void buildWindow() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // default look and feel is fine
        }

        frame = new JFrame("HopeLink - Non-Profit Organization Management System");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setLayout(new BorderLayout());

        output = new JTextArea();
        output.setEditable(false);
        output.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        output.setBackground(new Color(0x1E1E1E));
        output.setForeground(new Color(0xE6E6E6));
        output.setCaretColor(new Color(0xE6E6E6));
        output.setMargin(new java.awt.Insets(8, 10, 8, 10));
        JScrollPane scroll = new JScrollPane(output);
        frame.add(scroll, BorderLayout.CENTER);

        // input row
        input = new JPasswordField();
        input.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        input.setEchoChar((char) 0);   // (char) 0 = show the text as typed
        input.addActionListener(e -> submit(new String(input.getPassword())));
        sendButton = new JButton("Send");
        sendButton.addActionListener(e -> submit(new String(input.getPassword())));
        // every 100 ms: hide the typing while the program is asking for a password
        new Timer(100, e -> input.setEchoChar(ConsoleIO.isReadingPassword() ? '\u2022' : (char) 0)).start();

        JPanel inputRow = new JPanel(new BorderLayout(6, 0));
        inputRow.add(new JLabel("Input:"), BorderLayout.WEST);
        inputRow.add(input, BorderLayout.CENTER);
        inputRow.add(sendButton, BorderLayout.EAST);

        // quick-input buttons (menu numbers, y/n, blank Enter)
        JPanel quick = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        quick.add(new JLabel("Quick:"));
        for (int i = 0; i <= 12; i++) {
            addQuickButton(quick, String.valueOf(i), String.valueOf(i));
        }
        addQuickButton(quick, "y", "y");
        addQuickButton(quick, "n", "n");
        addQuickButton(quick, "Enter (keep / today)", "");
        JButton clear = new JButton("Clear screen");
        clear.addActionListener(e -> { output.setText(""); input.requestFocusInWindow(); });
        quick.add(clear);

        JPanel bottom = new JPanel(new BorderLayout(0, 4));
        bottom.setBorder(BorderFactory.createEmptyBorder(6, 8, 8, 8));
        bottom.add(quick, BorderLayout.NORTH);
        bottom.add(inputRow, BorderLayout.SOUTH);
        frame.add(bottom, BorderLayout.SOUTH);

        frame.setPreferredSize(new Dimension(1180, 780));
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        input.requestFocusInWindow();
    }

    private void addQuickButton(JPanel panel, String label, final String value) {
        JButton b = new JButton(label);
        b.setMargin(new java.awt.Insets(2, 8, 2, 8));
        b.addActionListener(e -> submit(value));
        panel.add(b);
    }

    /** Sends one line to the program, exactly as if typed in a terminal. */
    private void submit(String text) {
        if (!input.isEnabled()) return;
        boolean secret = ConsoleIO.isReadingPassword();
        appendText((secret ? (text.isEmpty() ? "" : "********") : text) + "\n"); // echo, but never a password
        byte[] bytes = (text + "\n").getBytes(StandardCharsets.UTF_8);
        for (byte b : bytes) inputBytes.offer(b & 0xFF);
        input.setText("");
        input.requestFocusInWindow();
    }

    private void appendText(final String text) {
        Runnable r = new Runnable() {
            public void run() {
                output.append(text);
                int len = output.getDocument().getLength();
                if (len > MAX_CHARS) {
                    output.replaceRange("", 0, len - MAX_CHARS);
                }
                output.setCaretPosition(output.getDocument().getLength());
            }
        };
        if (SwingUtilities.isEventDispatchThread()) r.run();
        else SwingUtilities.invokeLater(r);
    }

    // ------------------------------------------------------------------ streams
    private void redirectStreams() throws UnsupportedEncodingException {
        OutputStream toWindow = new OutputStream() {
            @Override
            public void write(int b) {
                write(new byte[]{(byte) b}, 0, 1);
            }

            @Override
            public void write(byte[] b, int off, int len) {
                appendText(new String(b, off, len, StandardCharsets.UTF_8));
            }
        };
        PrintStream ps = new PrintStream(toWindow, true, "UTF-8");
        System.setOut(ps);
        System.setErr(ps);

        System.setIn(new InputStream() {
            @Override
            public int read() {
                try {
                    return inputBytes.take();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return -1;
                }
            }

            @Override
            public int read(byte[] b, int off, int len) {
                if (len == 0) return 0;
                int first = read(); // block until at least one byte is available
                if (first < 0) return -1;
                b[off] = (byte) first;
                int n = 1;
                Integer next;
                while (n < len && (next = inputBytes.poll()) != null) {
                    b[off + n++] = (byte) next.intValue();
                }
                return n;
            }

            @Override
            public int available() {
                return inputBytes.size();
            }
        });
    }

    // ------------------------------------------------------------------ app
    private void startApplication(final String[] args) {
        Thread app = new Thread(new Runnable() {
            public void run() {
                try {
                    Main.main(args); // the unchanged console application
                } catch (Throwable t) {
                    t.printStackTrace();
                }
                SwingUtilities.invokeLater(new Runnable() {
                    public void run() {
                        appendText("\n[Session ended - you can close this window]\n");
                        input.setEnabled(false);
                        sendButton.setEnabled(false);
                    }
                });
            }
        }, "HopeLink-App");
        app.setDaemon(true);
        app.start();
    }
}
