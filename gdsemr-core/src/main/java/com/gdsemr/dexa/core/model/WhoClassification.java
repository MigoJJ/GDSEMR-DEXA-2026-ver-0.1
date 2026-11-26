package com.gdsemr.dexa.core.model;

/**
 * World Health Organization (WHO) BMD diagnostic classification.
 */
public enum WhoClassification {
    NORMAL("정상 (Normal)", -1.0, Double.MAX_VALUE),
    OSTEOPENIA("골감소증 (Osteopenia)", -2.5, -1.0),
    OSTEOPOROSIS("골다공증 (Osteoporosis)", -Double.MAX_VALUE, -2.5);

    private final String koreanLabel;
    private final double minTScoreInclusive;
    private final double maxTScoreExclusive;

    WhoClassification(String koreanLabel, double minTScoreInclusive, double maxTScoreExclusive) {
        this.koreanLabel = koreanLabel;
        this.minTScoreInclusive = minTScoreInclusive;
        this.maxTScoreExclusive = maxTScoreExclusive;
    }

    public String getKoreanLabel() {
        return koreanLabel;
    }

    public double getMinTScoreInclusive() {
        return minTScoreInclusive;
    }

    public double getMaxTScoreExclusive() {
        return maxTScoreExclusive;
    }

    public static WhoClassification fromTScore(double tScore) {
        java.math.BigDecimal t = java.math.BigDecimal.valueOf(tScore);
        if (t.compareTo(new java.math.BigDecimal("-1.0")) >= 0) {
            return NORMAL;
        } else if (t.compareTo(new java.math.BigDecimal("-2.5")) > 0) {
            return OSTEOPENIA;
        } else {
            return OSTEOPOROSIS;
        }
    }
}
