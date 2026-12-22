package model;

import java.time.LocalDate;

/**
 * How much a program helped one beneficiary, scored from 1 (poor) to 5 (excellent).
 * Used for monitoring and evaluating the impact of programs.
 */
public class ImpactAssessment {
    public static final int MIN_SCORE = 1;
    public static final int MAX_SCORE = 5;

    private final int id;
    private final Beneficiary beneficiary;
    private final String programName;
    private final int score;
    private final String comment;
    private final LocalDate date;

    public ImpactAssessment(int id, Beneficiary beneficiary, String programName, int score, String comment,
                            LocalDate date) {
        if (score < MIN_SCORE || score > MAX_SCORE) {
            throw new IllegalArgumentException("Score must be from " + MIN_SCORE + " to " + MAX_SCORE + ".");
        }
        this.id = id;
        this.beneficiary = beneficiary;
        this.programName = programName;
        this.score = score;
        this.comment = comment;
        this.date = date;
    }

    public int getId() { return id; }
    public Beneficiary getBeneficiary() { return beneficiary; }
    public String getProgramName() { return programName; }
    public int getScore() { return score; }
    public String getComment() { return comment; }
    public LocalDate getDate() { return date; }

    @Override
    public String toString() {
        return String.format("#%-3d %-20s %-22s %d/5  %-10s  %s",
                id, beneficiary.getName(), programName, score, date, comment);
    }
}
