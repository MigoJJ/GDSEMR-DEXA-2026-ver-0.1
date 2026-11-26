package com.gdsemr.dexa.app;

/**
 * Launcher wrapper to bypass JavaFX main-class module check when running from classpath.
 */
public class DexaLauncher {
    public static void main(String[] args) {
        DexaMainApp.main(args);
    }
}
