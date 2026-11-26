package com.gdsemr.dexa.core.model;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Encapsulates all AP Spine (L1-L4) individual vertebra and combination scores.
 */
public class LumbarSpineData {
    private final Map<SpineVertebra, BoneScore> vertebraScores = new EnumMap<>(SpineVertebra.class);
    private final Map<SpineCombination, BoneScore> combinationScores = new EnumMap<>(SpineCombination.class);

    public LumbarSpineData() {
    }

    public void setVertebraScore(SpineVertebra vertebra, BoneScore score) {
        vertebraScores.put(vertebra, score);
    }

    public BoneScore getVertebraScore(SpineVertebra vertebra) {
        return vertebraScores.get(vertebra);
    }

    public void setCombinationScore(SpineCombination combination, BoneScore score) {
        combinationScores.put(combination, score);
    }

    public BoneScore getCombinationScore(SpineCombination combination) {
        return combinationScores.get(combination);
    }

    public Map<SpineVertebra, BoneScore> getVertebraScores() {
        return vertebraScores;
    }

    public Map<SpineCombination, BoneScore> getCombinationScores() {
        return combinationScores;
    }

    public boolean hasVertebra(SpineVertebra v) {
        return vertebraScores.containsKey(v) && vertebraScores.get(v) != null && vertebraScores.get(v).getTScore() != null;
    }

    public boolean hasCombination(SpineCombination c) {
        return combinationScores.containsKey(c) && combinationScores.get(c) != null && combinationScores.get(c).getTScore() != null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        LumbarSpineData that = (LumbarSpineData) o;
        return Objects.equals(vertebraScores, that.vertebraScores) &&
                Objects.equals(combinationScores, that.combinationScores);
    }

    @Override
    public int hashCode() {
        return Objects.hash(vertebraScores, combinationScores);
    }

    @Override
    public String toString() {
        return "LumbarSpineData{" +
                "vertebraScores=" + vertebraScores +
                ", combinationScores=" + combinationScores +
                '}';
    }
}
