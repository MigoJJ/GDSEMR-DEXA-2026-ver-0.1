package com.gdsemr.dexa.parser;

import org.junit.jupiter.api.Assumptions;

import java.io.File;

/** Resolves local sample reports from GDSEMR_SAMPLE_DIR; skips (does not fail) when they are absent. */
final class SampleFiles {

    private SampleFiles() {
    }

    static File sample(String name) {
        String dir = System.getenv("GDSEMR_SAMPLE_DIR");
        Assumptions.assumeTrue(dir != null && !dir.isBlank(), "GDSEMR_SAMPLE_DIR is not set");
        File file = new File(dir, name);
        Assumptions.assumeTrue(file.exists(), "sample not found: " + file);
        return file;
    }
}
