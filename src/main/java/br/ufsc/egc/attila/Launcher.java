package br.ufsc.egc.attila;

import br.ufsc.egc.attila.infrastructure.config.AppPaths;
import javafx.application.Application;

/**
 * Ponto de entrada do jar executável. Fica fora de {@link App} (que estende
 * {@code Application}) para o jar único rodar no classpath, sem module-path do JavaFX.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        AppPaths paths = AppPaths.detect();
        // usado pelo logback.xml; precisa ser definido antes do primeiro logger (RNF12)
        System.setProperty("attila.logDir", paths.logsDir().toString());
        App.paths = paths;
        Application.launch(App.class, args);
    }
}
