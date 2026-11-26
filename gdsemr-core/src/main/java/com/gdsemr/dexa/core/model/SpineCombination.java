package com.gdsemr.dexa.core.model;

import java.util.Set;

public enum SpineCombination {
    L1_L4("L1-L4", Set.of(SpineVertebra.L1, SpineVertebra.L2, SpineVertebra.L3, SpineVertebra.L4)),
    L1_L3("L1-L3", Set.of(SpineVertebra.L1, SpineVertebra.L2, SpineVertebra.L3)),
    L1_L2("L1-L2", Set.of(SpineVertebra.L1, SpineVertebra.L2)),
    L2_L4("L2-L4", Set.of(SpineVertebra.L2, SpineVertebra.L3, SpineVertebra.L4)),
    L2_L3("L2-L3", Set.of(SpineVertebra.L2, SpineVertebra.L3)),
    L3_L4("L3-L4", Set.of(SpineVertebra.L3, SpineVertebra.L4));

    private final String label;
    private final Set<SpineVertebra> includedVertebrae;

    SpineCombination(String label, Set<SpineVertebra> includedVertebrae) {
        this.label = label;
        this.includedVertebrae = includedVertebrae;
    }

    public String getLabel() {
        return label;
    }

    public Set<SpineVertebra> getIncludedVertebrae() {
        return includedVertebrae;
    }

    public int getVertebraCount() {
        return includedVertebrae.size();
    }

    public static SpineCombination fromLabel(String label) {
        if (label == null) return null;
        String clean = label.replace("–", "-").replace("—", "-").trim();
        for (SpineCombination combo : values()) {
            if (combo.label.equalsIgnoreCase(clean) || combo.name().equalsIgnoreCase(clean.replace("-", "_"))) {
                return combo;
            }
        }
        return null;
    }
}
