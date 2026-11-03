package model;

import java.time.LocalDate;

/** Records resources handed out to a Beneficiary. */
public class ResourceDistribution {
    private final int id;
    private final Beneficiary beneficiary;
    private final String resource;
    private final int quantity;
    private final LocalDate date;

    public ResourceDistribution(int id, Beneficiary beneficiary, String resource, int quantity, LocalDate date) {
        this.id = id;
        this.beneficiary = beneficiary;
        this.resource = resource;
        this.quantity = quantity;
        this.date = date;
    }

    public int getId() { return id; }
    public Beneficiary getBeneficiary() { return beneficiary; }
    public String getResource() { return resource; }
    public int getQuantity() { return quantity; }
    public LocalDate getDate() { return date; }

    @Override
    public String toString() {
        return String.format("#%-3d %-20s %-24s qty %-6d %s",
                id, beneficiary.getName(), resource, quantity, date);
    }
}
