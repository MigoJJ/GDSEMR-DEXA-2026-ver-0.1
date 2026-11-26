package com.gdsemr.dexa.core.model;

import java.util.List;

public enum SpineVertebra {
    L1("L1", 1),
    L2("L2", 2),
    L3("L3", 3),
    L4("L4", 4);

    private final String label;
    private final int level;

    SpineVertebra(String label, int level) {
        this.label = label;
        this.level = level;
    }

    public String getLabel() {
        return label;
    }

    public int getLevel() {
        return level;
    }

    public static List<SpineVertebra> allLevels() {
        return List.of(L1, L2, L3, L4);
    }
}
