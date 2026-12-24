package controller;

import model.Beneficiary;
import model.ImpactAssessment;
import model.ResourceDistribution;
import model.managers.BeneficiaryManager;
import view.BeneficiaryView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** CONTROLLER - Beneficiaries menu: CRUD and resource distribution records. */
public class BeneficiaryController extends AbstractMenuController {
    private final BeneficiaryManager manager;
    private final BeneficiaryView view;

    public BeneficiaryController(BeneficiaryManager manager, BeneficiaryView view) {
        this.manager = manager;
        this.view = view;
    }

    @Override
    protected boolean onOpen() {
        logger.log("BENEFICIARY", "Opened Beneficiaries menu");
        return true;
    }

    @Override
    protected int showMenu() { return view.showMenu(); }

    @Override
    protected boolean handleChoice(int choice) {
        switch (choice) {
            case 1: addBeneficiary(); return true;
            case 2: view.displayBeneficiaries(manager.getAllBeneficiaries());
                    logger.log("BENEFICIARY", "Viewed beneficiary list"); return false;
            case 3: editBeneficiary(); return true;
            case 4: deleteBeneficiary(); return true;
            case 5: recordDistribution(); return true;
            case 6: view.displayDistributions(manager.getAllDistributions(), manager.getTotalsByResource());
                    logger.log("BENEFICIARY", "Viewed distributions"); return false;
            case 7: deleteDistribution(); return true;
            case 8: return recordAssessment();
            case 9: impactReport(); return false;
            case 10: return deleteAssessment();
            default: return false;
        }
    }

    private void addBeneficiary() {
        String[] f = view.promptNewBeneficiary();
        Beneficiary b = manager.addBeneficiary(f[0], f[1], f[2], f[3]);
        whenSaved(() -> {
            logger.log("BENEFICIARY", "Beneficiary created: #" + b.getId() + " " + b.getName());
            view.showSuccess("Beneficiary #" + b.getId() + " (" + b.getName() + ") added.");
        });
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
        whenSaved(() -> {
            logger.log("BENEFICIARY", "Beneficiary updated: #" + b.getId() + " " + b.getName());
            view.showSuccess("Beneficiary #" + b.getId() + " updated.");
        });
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
        int assessed = manager.getAssessmentsFor(b.getId()).size();
        if (assessed > 0) {
            view.showError(b.getName() + " has " + assessed
                    + " impact assessment(s). Delete those first to keep the program results correct.");
            return;
        }
        if (view.confirm("Delete beneficiary " + b.getName() + "?")) {
            manager.deleteBeneficiary(b.getId());
            whenSaved(() -> {
                logger.log("BENEFICIARY", "Beneficiary deleted: #" + b.getId() + " " + b.getName());
                view.showSuccess("Beneficiary deleted.");
            });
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
        whenSaved(() -> {
            logger.log("BENEFICIARY", "Distribution #" + d.getId() + ": " + quantity + " x " + resource
                    + " to " + b.getName());
            view.showSuccess("Distribution #" + d.getId() + " recorded.");
        });
    }

    // ---------------- Program impact assessment ----------------
    private boolean recordAssessment() {
        Beneficiary b = selectBeneficiary("Beneficiary ID being assessed: ");
        if (b == null) return false;
        String program = view.promptProgram();
        int score = view.promptScore();
        String comment = view.promptComment();
        LocalDate date = view.promptAssessmentDate();
        try {
            ImpactAssessment a = manager.recordAssessment(b, program, score, comment, date);
            whenSaved(() -> {
                logger.log("BENEFICIARY", "Impact assessment #" + a.getId() + ": " + a.getProgramName()
                        + " scored " + score + "/5 for " + b.getName());
                view.showSuccess("Assessment #" + a.getId() + " recorded.");
            });
            return true;
        } catch (IllegalArgumentException e) {
            view.showError(e.getMessage());
            return false;
        }
    }

    private void impactReport() {
        view.displayAssessments(manager.getAllAssessments());
        List<String> lines = new ArrayList<>();
        for (String program : manager.getProgramNames()) lines.add(manager.getProgramImpact(program));
        view.displayImpactReport(lines);
        logger.log("BENEFICIARY", "Viewed program impact report (" + lines.size() + " program(s))");
    }

    private boolean deleteAssessment() {
        if (manager.getAllAssessments().isEmpty()) {
            view.showError("No impact assessments yet.");
            return false;
        }
        view.displayAssessments(manager.getAllAssessments());
        ImpactAssessment a = manager.findAssessment(view.promptId("Assessment ID to delete: "));
        if (a == null) {
            view.showError("Assessment not found.");
            return false;
        }
        if (!view.confirm("Delete assessment #" + a.getId() + "?")) {
            view.showInfo("Delete cancelled.");
            return false;
        }
        manager.deleteAssessment(a.getId());
        whenSaved(() -> {
            logger.log("BENEFICIARY", "Impact assessment #" + a.getId() + " deleted");
            view.showSuccess("Assessment deleted.");
        });
        return true;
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
            whenSaved(() -> {
                logger.log("BENEFICIARY", "Distribution #" + d.getId() + " deleted");
                view.showSuccess("Distribution deleted.");
            });
        }
    }


}
