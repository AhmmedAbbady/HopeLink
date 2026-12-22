package model.managers;

import model.Beneficiary;
import model.ImpactAssessment;
import model.ResourceDistribution;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** MODEL - in-memory store for beneficiaries and resource distributions. */
public class BeneficiaryManager {
    private final List<Beneficiary> beneficiaries = new ArrayList<>();
    private final List<ResourceDistribution> distributions = new ArrayList<>();
    private int nextBeneficiaryId = 1;
    private int nextDistributionId = 1;
    private final List<ImpactAssessment> assessments = new ArrayList<>();
    private int nextAssessmentId = 1;

    // ---------- Beneficiary CRUD ----------
    public Beneficiary addBeneficiary(String name, String email, String phone, String needs) {
        Beneficiary b = new Beneficiary(nextBeneficiaryId++, name, email, phone, needs);
        beneficiaries.add(b);
        return b;
    }

    public Beneficiary findBeneficiary(int id) {
        for (Beneficiary b : beneficiaries) {
            if (b.getId() == id) return b;
        }
        return null;
    }

    public List<Beneficiary> getAllBeneficiaries() { return Collections.unmodifiableList(beneficiaries); }

    public void updateBeneficiary(Beneficiary b, String name, String email, String phone, String needs) {
        b.setName(name);
        b.setEmail(email);
        b.setPhone(phone);
        b.setNeeds(needs);
    }

    public boolean deleteBeneficiary(int id) {
        Beneficiary b = findBeneficiary(id);
        return b != null && beneficiaries.remove(b);
    }

    // ---------- Distributions ----------
    public ResourceDistribution recordDistribution(Beneficiary b, String resource, int quantity, LocalDate date) {
        ResourceDistribution d = new ResourceDistribution(nextDistributionId++, b, resource, quantity, date);
        distributions.add(d);
        return d;
    }

    public ResourceDistribution findDistribution(int id) {
        for (ResourceDistribution d : distributions) {
            if (d.getId() == id) return d;
        }
        return null;
    }

    public List<ResourceDistribution> getAllDistributions() { return Collections.unmodifiableList(distributions); }

    public List<ResourceDistribution> getDistributionsFor(int beneficiaryId) {
        List<ResourceDistribution> result = new ArrayList<>();
        for (ResourceDistribution d : distributions) {
            if (d.getBeneficiary().getId() == beneficiaryId) result.add(d);
        }
        return result;
    }

    public boolean deleteDistribution(int id) {
        ResourceDistribution d = findDistribution(id);
        return d != null && distributions.remove(d);
    }

    // ---------- Program impact assessment ----------
    public ImpactAssessment recordAssessment(Beneficiary b, String programName, int score, String comment,
                                             LocalDate date) {
        if (programName == null || programName.trim().isEmpty()) {
            throw new IllegalArgumentException("Program name is required.");
        }
        ImpactAssessment a = new ImpactAssessment(nextAssessmentId, b, programName.trim(), score,
                comment == null ? "" : comment.trim(), date);  // checks the 1-5 score
        nextAssessmentId++;
        assessments.add(a);
        return a;
    }

    public List<ImpactAssessment> getAllAssessments() { return Collections.unmodifiableList(assessments); }

    public List<ImpactAssessment> getAssessmentsFor(int beneficiaryId) {
        List<ImpactAssessment> result = new ArrayList<>();
        for (ImpactAssessment a : assessments) {
            if (a.getBeneficiary().getId() == beneficiaryId) result.add(a);
        }
        return result;
    }

    public ImpactAssessment findAssessment(int id) {
        for (ImpactAssessment a : assessments) {
            if (a.getId() == id) return a;
        }
        return null;
    }

    public boolean deleteAssessment(int id) {
        ImpactAssessment a = findAssessment(id);
        return a != null && assessments.remove(a);
    }

    /** Program names in the order first assessed, grouped ignoring letter case. */
    public List<String> getProgramNames() {
        Map<String, String> names = new LinkedHashMap<>();
        for (ImpactAssessment a : assessments) {
            String key = a.getProgramName().toLowerCase();
            if (!names.containsKey(key)) names.put(key, a.getProgramName());
        }
        return new ArrayList<>(names.values());
    }

    /** Impact of one program: how many assessments it has and their average score (letter case ignored). */
    public String getProgramImpact(String program) {
        int count = 0;
        int total = 0;
        for (ImpactAssessment a : assessments) {
            if (a.getProgramName().equalsIgnoreCase(program.trim())) {
                count++;
                total += a.getScore();
            }
        }
        if (count == 0) return program + ": no assessments yet";
        return String.format("%s: %d assessment(s), average score %.1f / 5", program, count, (double) total / count);
    }

    // ---------- Persistence support (used by JsonDatabase) ----------
    public void clearAll() {
        beneficiaries.clear();
        distributions.clear();
        assessments.clear();
        nextBeneficiaryId = 1;
        nextDistributionId = 1;
        nextAssessmentId = 1;
    }

    public void restoreBeneficiary(Beneficiary b) {
        beneficiaries.add(b);
        nextBeneficiaryId = Math.max(nextBeneficiaryId, b.getId() + 1);
    }

    public void restoreAssessment(ImpactAssessment a) {
        assessments.add(a);
        nextAssessmentId = Math.max(nextAssessmentId, a.getId() + 1);
    }

    public void restoreDistribution(ResourceDistribution d) {
        distributions.add(d);
        nextDistributionId = Math.max(nextDistributionId, d.getId() + 1);
    }

    public Map<String, Integer> getNextIds() {
        Map<String, Integer> ids = new LinkedHashMap<>();
        ids.put("beneficiary", nextBeneficiaryId);
        ids.put("distribution", nextDistributionId);
        ids.put("assessment", nextAssessmentId);
        return ids;
    }

    public void restoreNextIds(Map<String, Integer> ids) {
        if (ids.containsKey("beneficiary")) nextBeneficiaryId = Math.max(nextBeneficiaryId, ids.get("beneficiary"));
        if (ids.containsKey("distribution")) nextDistributionId = Math.max(nextDistributionId, ids.get("distribution"));
        if (ids.containsKey("assessment")) nextAssessmentId = Math.max(nextAssessmentId, ids.get("assessment"));
    }

    /** Total quantity distributed per resource name. */
    public Map<String, Integer> getTotalsByResource() {
        Map<String, Integer> totals = new LinkedHashMap<>();
        for (ResourceDistribution d : distributions) {
            String key = d.getResource().toLowerCase();
            Integer current = totals.get(key);
            totals.put(key, (current == null ? 0 : current) + d.getQuantity());
        }
        return totals;
    }
}
