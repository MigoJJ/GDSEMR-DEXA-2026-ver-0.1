package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.WhoClassification;

/**
 * Evaluates WHO bone mineral density classification based on T-scores.
 * - Normal: T-score >= -1.0
 * - Osteopenia: -2.5 < T-score < -1.0
 * - Osteoporosis: T-score <= -2.5
 */
public class WhoRuleEngine {

    public WhoClassification classify(Double tScore) {
        if (tScore == null) {
            throw new IllegalArgumentException("T-score cannot be null for WHO classification");
        }
        return WhoClassification.fromTScore(tScore);
    }

    public boolean isOsteoporosis(Double tScore) {
        return tScore != null && tScore <= -2.5;
    }

    public boolean isOsteopenia(Double tScore) {
        return tScore != null && tScore > -2.5 && tScore < -1.0;
    }

    public boolean isNormal(Double tScore) {
        return tScore != null && tScore >= -1.0;
    }
}
