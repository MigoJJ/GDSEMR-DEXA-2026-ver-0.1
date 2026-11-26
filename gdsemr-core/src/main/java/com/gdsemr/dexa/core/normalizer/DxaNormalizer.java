package com.gdsemr.dexa.core.normalizer;

import com.gdsemr.dexa.core.model.BoneScore;
import com.gdsemr.dexa.core.model.ConfidenceLevel;

import java.util.regex.Pattern;

/**
 * Format and range checks for T/Z scores and BMD. Values are never repaired:
 * a value that does not match its expected format is returned as null and flagged for review.
 */
public class DxaNormalizer {

    private static final Pattern SCORE_FORMAT = Pattern.compile("-?\\d+\\.\\d");
    private static final Pattern BMD_FORMAT = Pattern.compile("\\d\\.\\d{3}");
    private static final double SCORE_MIN = -10.0;
    private static final double SCORE_MAX = 10.0;
    private static final double BMD_MIN = 0.2;
    private static final double BMD_MAX = 2.5;

    public static Double normalizeScore(Double value, BoneScore target, String fieldName) {
        if (value == null) return null;
        if (value < SCORE_MIN || value > SCORE_MAX) {
            flagReview(target, fieldName + " 범위 이탈: " + value);
        }
        return value;
    }

    public static Double parseAndNormalizeScore(String text, BoneScore target, String fieldName) {
        if (text == null || !SCORE_FORMAT.matcher(text.trim()).matches()) {
            flagReview(target, fieldName + " 형식 불일치: '" + text + "'");
            return null;
        }
        return normalizeScore(Double.parseDouble(text.trim()), target, fieldName);
    }

    public static Double normalizeBmd(Double value, BoneScore target) {
        if (value == null) return null;
        if (value < BMD_MIN || value > BMD_MAX) {
            flagReview(target, "BMD 범위 이탈: " + value + " g/cm²");
        }
        return value;
    }

    public static Double parseAndNormalizeBmd(String text, BoneScore target) {
        if (text == null || !BMD_FORMAT.matcher(text.trim()).matches()) {
            flagReview(target, "BMD 형식 불일치: '" + text + "'");
            return null;
        }
        return normalizeBmd(Double.parseDouble(text.trim()), target);
    }

    private static void flagReview(BoneScore target, String note) {
        if (target == null) return;
        target.setConfidenceLevel(ConfidenceLevel.REQUIRES_REVIEW);
        target.addNote(note);
    }
}
