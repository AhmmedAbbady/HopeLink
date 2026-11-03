package model.managers;

import model.Beneficiary;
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

    // ---------- Persistence support (used by JsonDatabase) ----------
    public void clearAll() {
        beneficiaries.clear();
        distributions.clear();
        nextBeneficiaryId = 1;
        nextDistributionId = 1;
    }

    public void restoreBeneficiary(Beneficiary b) {
        beneficiaries.add(b);
        nextBeneficiaryId = Math.max(nextBeneficiaryId, b.getId() + 1);
    }

    public void restoreDistribution(ResourceDistribution d) {
        distributions.add(d);
        nextDistributionId = Math.max(nextDistributionId, d.getId() + 1);
    }

    public Map<String, Integer> getNextIds() {
        Map<String, Integer> ids = new LinkedHashMap<>();
        ids.put("beneficiary", nextBeneficiaryId);
        ids.put("distribution", nextDistributionId);
        return ids;
    }

    public void restoreNextIds(Map<String, Integer> ids) {
        if (ids.containsKey("beneficiary")) nextBeneficiaryId = Math.max(nextBeneficiaryId, ids.get("beneficiary"));
        if (ids.containsKey("distribution")) nextDistributionId = Math.max(nextDistributionId, ids.get("distribution"));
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
