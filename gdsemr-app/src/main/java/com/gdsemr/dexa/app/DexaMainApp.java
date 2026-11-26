package com.gdsemr.dexa.app;

import com.gdsemr.dexa.app.service.EmrIntegrationService;
import com.gdsemr.dexa.app.ui.DexaMainView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Main JavaFX application entrypoint for GDSEMR-DEXA-2026.
 */
public class DexaMainApp extends Application {

    private EmrIntegrationService emrService;

    @Override
    public void init() throws Exception {
        super.init();
        emrService = new EmrIntegrationService();
        emrService.init();
    }

    @Override
    public void start(Stage primaryStage) {
        DexaMainView mainView = new DexaMainView(primaryStage, emrService);
        Scene scene = new Scene(mainView, 1280, 850);
        scene.getStylesheets().add(DexaMainApp.class.getResource("/theme/cezanne.css").toExternalForm());

        primaryStage.setTitle("GDSEMR-DEXA-2026 : DEXA 판독 및 급여 적정성 검증 시스템");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
