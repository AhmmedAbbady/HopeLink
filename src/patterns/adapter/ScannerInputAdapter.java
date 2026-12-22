package patterns.adapter;

import java.util.Scanner;

/**
 * ADAPTER pattern - Adapter (object adapter).
 * java.util.Scanner (the Adaptee) offers hasNextLine() and nextLine(), but ConsoleIO expects
 * LineInput.readLine(). This class wraps a Scanner and translates between the two,
 * including the end of input, which Scanner reports with hasNextLine() == false.
 */
public class ScannerInputAdapter implements LineInput {
    private final Scanner scanner;

    public ScannerInputAdapter(Scanner scanner) {
        if (scanner == null) throw new IllegalArgumentException("Scanner is required");
        this.scanner = scanner;
    }

    @Override
    public String readLine() {
        if (!scanner.hasNextLine()) return null;
        return scanner.nextLine();
    }
}
