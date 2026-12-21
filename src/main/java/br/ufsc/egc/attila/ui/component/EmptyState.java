package br.ufsc.egc.attila.ui.component;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Estado vazio com orientação de primeiros passos. */
public final class EmptyState extends VBox {

    public EmptyState(String title, String message, Node... actions) {
        getStyleClass().add("empty-state");
        Label t = new Label(title);
        t.getStyleClass().add("h2");
        Label m = new Label(message);
        m.setWrapText(true);
        m.getStyleClass().add("muted");
        m.setMaxWidth(520);
        getChildren().addAll(t, m);
        getChildren().addAll(actions);
    }
}
