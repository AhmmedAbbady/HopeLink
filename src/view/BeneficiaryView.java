package view;

import model.Beneficiary;
import model.ImpactAssessment;
import model.ResourceDistribution;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** VIEW - console screens for beneficiaries and resource distributions. */
public class BeneficiaryView {

    public int showMenu() {
        ConsoleIO.header("BENEFICIARIES - Beneficiary Management");
        System.out.println(" 1. Add beneficiary");
        System.out.println(" 2. View beneficiaries");
        System.out.println(" 3. Edit beneficiary");
        System.out.println(" 4. Delete beneficiary");
        System.out.println(" 5. Record resource distribution");
        System.out.println(" 6. View distributions (with totals per resource)");
        System.out.println(" 7. Delete distribution record");
        System.out.println(" 8. Record program impact assessment (score 1-5)");
        System.out.println(" 9. Program impact report");
        System.out.println("10. Delete impact assessment");
        System.out.println(" 0. Back to main menu");
        return ConsoleIO.readInt("Choose an option: ", 0, 10);
    }

    /** @return {name, email, phone, needs} - email may be "" */
    public String[] promptNewBeneficiary() {
        ConsoleIO.header("Add Beneficiary");
        String name = ConsoleIO.readNonEmpty("Name             : ");
        String phone = ConsoleIO.readPhone("Contact phone    : ");
        String email = ConsoleIO.readOptionalEmail("Email (optional) : ");
        String needs = ConsoleIO.readNonEmpty("Needs (e.g. Food, Medicine, School supplies): ");
        return new String[]{name, email, phone, needs};
    }

    public String[] promptEditBeneficiary(Beneficiary b) {
        ConsoleIO.header("Edit Beneficiary #" + b.getId() + " (press Enter to keep current value)");
        String name = ConsoleIO.readOrKeep("Name ", b.getName());
        String phone = ConsoleIO.readPhoneOrKeep("Phone", b.getPhone());
        String email;
        if (b.getEmail().isEmpty()) {
            email = ConsoleIO.readOptionalEmail("Email (optional) [-]: ");
        } else {
            email = readEmailOrClear(b.getEmail());
        }
        String needs = ConsoleIO.readOrKeep("Needs", b.getNeeds());
        return new String[]{name, email, phone, needs};
    }

    /** Enter keeps the email, "-" removes it (email is optional for beneficiaries). */
    private static String readEmailOrClear(String current) {
        while (true) {
            String s = ConsoleIO.readLine("Email [" + current + "] (- to remove): ");
            if (s.isEmpty()) return current;
            if (s.equals("-")) return "";
            if (s.matches("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$")) return s;
            ConsoleIO.error("Invalid email format (or - to remove).");
        }
    }

    public String promptResource() { return ConsoleIO.readNonEmpty("Resource (e.g. Food parcel, Blanket): "); }

    public int promptQuantity() { return ConsoleIO.readInt("Quantity (1-100000): ", 1, 100000); }

    public LocalDate promptDate() { return ConsoleIO.readDate("Distribution date"); }

    public int promptId(String prompt) { return ConsoleIO.readId(prompt); }

    public void displayBeneficiaries(List<Beneficiary> list) {
        ConsoleIO.printList("Beneficiaries",
                String.format("%-4s %-20s %-14s %-24s %s", "ID", "Name", "Phone", "Email", "Needs"), list);
    }

    public void displayDistributions(List<ResourceDistribution> list, Map<String, Integer> totals) {
        ConsoleIO.printList("Resource Distributions",
                String.format("%-4s %-20s %-24s %-10s %s", "ID", "Beneficiary", "Resource", "Quantity", "Date"), list);
        if (!totals.isEmpty()) {
            System.out.println("  Totals per resource:");
            for (Map.Entry<String, Integer> e : totals.entrySet()) {
                System.out.println(String.format("    %-24s %d", e.getKey(), e.getValue()));
            }
        }
    }

    public String promptProgram() { return ConsoleIO.readNonEmpty("Program name (e.g. Food Support, Literacy Classes): "); }

    public int promptScore() {
        System.out.println("Impact score: 1 = poor, 2 = weak, 3 = fair, 4 = good, 5 = excellent");
        return ConsoleIO.readInt("Score (1-5): ", 1, 5);
    }

    public String promptComment() { return ConsoleIO.readLine("Comment (optional): "); }

    public LocalDate promptAssessmentDate() { return ConsoleIO.readDate("Assessment date"); }

    public void displayAssessments(List<ImpactAssessment> list) {
        ConsoleIO.printList("Impact Assessments", String.format("%-4s %-20s %-22s %-5s %-10s  %s",
                "ID", "Beneficiary", "Program", "Score", "Date", "Comment"), list);
    }

    public void displayImpactReport(List<String> programLines) {
        ConsoleIO.header("Program Impact Report");
        if (programLines.isEmpty()) {
            System.out.println("  (no assessments yet)");
            return;
        }
        for (String line : programLines) System.out.println("  " + line);
    }

    public boolean confirm(String question) { return ConsoleIO.confirm(question); }

    public void showSuccess(String message) { ConsoleIO.success(message); }

    public void showError(String message) { ConsoleIO.error(message); }

    public void showInfo(String message) { ConsoleIO.info(message); }
}
