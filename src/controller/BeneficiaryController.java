package controller;

import model.Beneficiary;
import model.ResourceDistribution;
import model.managers.BeneficiaryManager;
import database.JsonDatabase;
import patterns.singleton.SystemLogger;
import view.BeneficiaryView;

import java.time.LocalDate;

/** CONTROLLER - Beneficiaries menu: CRUD and resource distribution records. */
public class BeneficiaryController {
    private final BeneficiaryManager manager;
    private final BeneficiaryView view;
    private final SystemLogger logger = SystemLogger.getInstance();

    public BeneficiaryController(BeneficiaryManager manager, BeneficiaryView view) {
        this.manager = manager;
        this.view = view;
    }

    public void run() {
        logger.log("BENEFICIARY", "Opened Beneficiaries menu");
        boolean back = false;
        while (!back) {
            switch (view.showMenu()) {
                case 1: addBeneficiary(); break;
                case 2: view.displayBeneficiaries(manager.getAllBeneficiaries());
                        logger.log("BENEFICIARY", "Viewed beneficiary list"); break;
                case 3: editBeneficiary(); break;
                case 4: deleteBeneficiary(); break;
                case 5: recordDistribution(); break;
                case 6: view.displayDistributions(manager.getAllDistributions(), manager.getTotalsByResource());
                        logger.log("BENEFICIARY", "Viewed distributions"); break;
                case 7: deleteDistribution(); break;
                default: back = true; break;
            }
            if (!back) saveData();
        }
    }

    private void addBeneficiary() {
        String[] f = view.promptNewBeneficiary();
        Beneficiary b = manager.addBeneficiary(f[0], f[1], f[2], f[3]);
        logger.log("BENEFICIARY", "Beneficiary created: #" + b.getId() + " " + b.getName());
        view.showSuccess("Beneficiary #" + b.getId() + " (" + b.getName() + ") added.");
    }

    private Beneficiary selectBeneficiary(String prompt) {
        if (manager.getAllBeneficiaries().isEmpty()) {
            view.showError("No beneficiaries registered yet.");
            return null;
        }
        view.displayBeneficiaries(manager.getAllBeneficiaries());
        Beneficiary b = manager.findBeneficiary(view.promptId(prompt));
        if (b == null) view.showError("Beneficiary not found.");
        return b;
    }

    private void editBeneficiary() {
        Beneficiary b = selectBeneficiary("Beneficiary ID to edit: ");
        if (b == null) return;
        String[] f = view.promptEditBeneficiary(b);
        manager.updateBeneficiary(b, f[0], f[1], f[2], f[3]);
        logger.log("BENEFICIARY", "Beneficiary updated: #" + b.getId() + " " + b.getName());
        view.showSuccess("Beneficiary #" + b.getId() + " updated.");
    }

    private void deleteBeneficiary() {
        Beneficiary b = selectBeneficiary("Beneficiary ID to delete: ");
        if (b == null) return;
        int count = manager.getDistributionsFor(b.getId()).size();
        if (count > 0) {
            view.showError(b.getName() + " has " + count
                    + " distribution record(s). Delete those records first to keep the audit trail.");
            return;
        }
        if (view.confirm("Delete beneficiary " + b.getName() + "?")) {
            manager.deleteBeneficiary(b.getId());
            logger.log("BENEFICIARY", "Beneficiary deleted: #" + b.getId() + " " + b.getName());
            view.showSuccess("Beneficiary deleted.");
        } else {
            view.showInfo("Delete cancelled.");
        }
    }

    private void recordDistribution() {
        Beneficiary b = selectBeneficiary("Beneficiary ID receiving resources: ");
        if (b == null) return;
        String resource = view.promptResource();
        int quantity = view.promptQuantity();
        LocalDate date = view.promptDate();
        ResourceDistribution d = manager.recordDistribution(b, resource, quantity, date);
        logger.log("BENEFICIARY", "Distribution #" + d.getId() + ": " + quantity + " x " + resource
                + " to " + b.getName());
        view.showSuccess("Distribution #" + d.getId() + " recorded.");
    }

    private void deleteDistribution() {
        if (manager.getAllDistributions().isEmpty()) {
            view.showError("No distribution records yet.");
            return;
        }
        view.displayDistributions(manager.getAllDistributions(), manager.getTotalsByResource());
        ResourceDistribution d = manager.findDistribution(view.promptId("Distribution ID to delete: "));
        if (d == null) {
            view.showError("Distribution not found.");
            return;
        }
        if (view.confirm("Delete distribution #" + d.getId() + "?")) {
            manager.deleteDistribution(d.getId());
            logger.log("BENEFICIARY", "Distribution #" + d.getId() + " deleted");
            view.showSuccess("Distribution deleted.");
        }
    }

    /** Persists every change through the JsonDatabase singleton. */
    private void saveData() {
        JsonDatabase db = JsonDatabase.getInstance();
        if (!db.save()) {
            view.showError("Could not save to database: " + db.getLastError());
        }
    }
}
