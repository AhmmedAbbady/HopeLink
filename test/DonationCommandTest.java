import database.JsonDatabase;
import model.Donation;
import model.Donor;
import model.managers.BeneficiaryManager;
import model.managers.DonationManager;
import model.managers.EventManager;
import model.managers.UserManager;
import model.managers.VolunteerManager;
import patterns.command.Command;
import patterns.command.CommandInvoker;
import patterns.command.DeleteDonationCommand;
import patterns.command.RecordDonationCommand;
import patterns.command.UpdateDonationCommand;
import patterns.facade.DonationFacade;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Tests for Facade + Command. Plain Java, no libraries. Uses a temporary data file, never the real one. */
public class DonationCommandTest {
    private static int passed = 0;
    private static int failed = 0;
    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);

    private static Path folder;
    private static DonationManager manager;
    private static DonationFacade facade;
    private static CommandInvoker invoker;
    private static final List<String> events = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        folder = Files.createTempDirectory("hopelink-test").resolve("data");
        System.setProperty("hopelink.db", folder.resolve("test.json").toString());
        manager = new DonationManager();
        JsonDatabase db = JsonDatabase.getInstance();
        db.attach(manager, new VolunteerManager(), new EventManager(), new BeneficiaryManager(), new UserManager());
        manager.registerObserver((type, message) -> events.add(type));
        facade = new DonationFacade(manager, db);
        invoker = new CommandInvoker();
        Donor amina = manager.addDonor("Amina", "amina@mail.com", "+201001112233", "Cairo");
        Donor omar = manager.addDonor("Omar", "omar@mail.com", "+201001112244", "Giza");

        // record
        RecordDonationCommand record = record(amina, 500);
        run(record);
        int id = record.getResult().getId();
        check("record adds the donation", manager.findDonation(id) == record.getResult());
        check("record is saved to the file", file().contains("\"amount\": 500") || file().contains("\"amount\":500"));
        check("record notifies observers", events.toString().equals("[DONATION_RECORDED]"));
        check("undo record removes it", invoker.undo() && manager.findDonation(id) == null);
        check("only one level of undo", !invoker.undo());

        RecordDonationCommand second = record(amina, 500);
        run(second);
        int id2 = second.getResult().getId();
        check("a deleted ID is not reused", id2 > id);

        // undo of record is refused when a receipt exists
        facade.generateReceipt(id2, true, true, true);
        check("undo record refused when a receipt exists", undoFails() && manager.findDonation(id2) != null);
        check("a refused undo is still remembered", invoker.describeLast() != null);

        // update + receipt tax amount
        run(new UpdateDonationCommand(facade, id2, 900, DAY.plusDays(1)));
        check("update changes amount and date", manager.findDonation(id2).getAmount() == 900
                && manager.findDonation(id2).getDate().equals(DAY.plusDays(1)));
        check("receipt tax amount follows the update", receipt(id2).contains("Tax-deductible amount: $900.00"));
        invoker.undo();
        check("undo update restores amount and date", manager.findDonation(id2).getAmount() == 500
                && manager.findDonation(id2).getDate().equals(DAY));
        check("undo update restores the receipt tax amount", receipt(id2).contains("Tax-deductible amount: $500.00"));

        // delete keeps ID, object, position and receipt
        RecordDonationCommand third = record(omar, 70);
        run(third);
        Donation original = manager.findDonation(id2);
        String receiptBefore = receipt(id2);
        run(new DeleteDonationCommand(facade, id2));
        check("delete removes donation and receipt", manager.findDonation(id2) == null && facade.getReceipt(id2) == null);
        invoker.undo();
        check("undo delete restores the same object and ID", manager.findDonation(id2) == original);
        check("undo delete restores the position", manager.getAllDonations().get(0) == original);
        check("undo delete restores the receipt", receipt(id2).equals(receiptBefore));

        // donor removed in between
        run(new DeleteDonationCommand(facade, third.getResult().getId()));
        manager.deleteDonor(omar.getId());
        check("undo delete refused when the donor is gone", undoFails()
                && manager.findDonation(third.getResult().getId()) == null);

        // failed command is not remembered
        invoker.clearHistory();
        run(new UpdateDonationCommand(facade, id2, 600, DAY));
        check("invalid command fails", fails(new UpdateDonationCommand(facade, id2, -5, DAY)));
        check("unknown donation fails", fails(new DeleteDonationCommand(facade, 9999)));
        check("failed commands do not replace the last one", ("edit donation #" + id2).equals(invoker.describeLast()));
        invoker.undo();
        check("undo still reverses the last good command", manager.findDonation(id2).getAmount() == 500);

        // save failure: memory is rolled back and observers hear nothing
        String fileBefore = file();
        breakFile();
        events.clear();
        int count = manager.getAllDonations().size();
        check("record fails when the file cannot be saved", fails(record(amina, 10)));
        check("... and memory is unchanged", manager.getAllDonations().size() == count);
        check("update fails and is rolled back", fails(new UpdateDonationCommand(facade, id2, 1, DAY))
                && manager.findDonation(id2).getAmount() == 500 && receipt(id2).contains("$500.00"));
        check("delete fails and is rolled back", fails(new DeleteDonationCommand(facade, id2))
                && manager.findDonation(id2) == original && receipt(id2).equals(receiptBefore));
        check("observers hear nothing when the save fails", events.isEmpty());
        check("nothing becomes undoable", invoker.describeLast() == null);
        repairFile();
        check("the saved file was not damaged", file().equals(fileBefore));

        // undo that cannot be saved
        run(new DeleteDonationCommand(facade, id2));
        breakFile();
        check("undo fails when the file cannot be saved", undoFails() && manager.findDonation(id2) == null);
        repairFile();
        check("... and can be tried again", invoker.undo() && manager.findDonation(id2) == original);

        // renamed donor, then reload from disk
        manager.updateDonor(amina, "Amina Ali", amina.getEmail(), amina.getPhone(), amina.getAddress());
        facade.refreshReceiptsOfDonor(amina.getId());
        check("thank-you message follows a renamed donor", receipt(id2).contains("Dear Amina Ali"));
        db.save();
        String before = receipt(id2);
        check("file loads again", db.load() == JsonDatabase.LoadResult.LOADED);
        check("donation and receipt are the same after restart", manager.findDonation(id2).getAmount() == 500
                && receipt(id2).equals(before));

        System.out.println("\n" + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static RecordDonationCommand record(Donor donor, double amount) {
        return new RecordDonationCommand(facade, "ONLINE", donor.getId(), amount, DAY, "PayPal", "TX-1");
    }

    private static void run(Command command) {
        invoker.setCommand(command);
        invoker.execute();
    }

    private static boolean fails(Command command) {
        try {
            run(command);
            return false;
        } catch (IllegalArgumentException | IllegalStateException e) {
            return true;
        }
    }

    private static boolean undoFails() {
        try {
            invoker.undo();
            return false;
        } catch (IllegalStateException e) {
            return true;
        }
    }

    private static String receipt(int id) { return facade.getReceipt(id).getDescription(); }

    private static String file() throws Exception {
        return new String(Files.readAllBytes(folder.resolve("test.json")), StandardCharsets.UTF_8);
    }

    /** Swaps the data folder for a plain file, so saving must fail on any operating system. */
    private static void breakFile() throws Exception {
        Files.move(folder, folder.resolveSibling("data-moved"));
        Files.write(folder, new byte[0]);
    }

    private static void repairFile() throws Exception {
        Files.delete(folder);
        Files.move(folder.resolveSibling("data-moved"), folder);
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) passed++; else failed++;
    }
}
