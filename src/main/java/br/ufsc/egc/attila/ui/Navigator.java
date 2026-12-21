package br.ufsc.egc.attila.ui;

import br.ufsc.egc.attila.ui.component.Toast;
import javafx.stage.Window;

/** Navegação entre telas e feedback global, oferecidos pela janela principal. */
public interface Navigator {

    enum Section { HOME, EVALUATIONS, WORLDS, APPROACHES, IMPORT_EXPORT, BACKUP, ACCESSIBILITY, PREFERENCES, HELP }

    void show(Section section);

    /** Abre uma tela de detalhe (ex.: editor de avaliação) dentro da seção atual. */
    void open(View view);

    void openEvaluation(Long evaluationId);

    void toast(String message, Toast.Kind kind);

    Window window();

    void refreshStatus();
}
