package br.ufsc.egc.attila.ui.component;

import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/** Notificações discretas (toasts) no canto da janela, lidas por leitores de tela. */
public final class Toast {

    /** Tipo da notificação. */
    public enum Kind { INFO, SUCCESS, ERROR }

    private final VBox host = new VBox(8);

    public Toast(StackPane overlayParent) {
        host.setAlignment(Pos.BOTTOM_RIGHT);
        host.setPadding(new Insets(16));
        host.setPickOnBounds(false);
        host.setMouseTransparent(false);
        StackPane.setAlignment(host, Pos.BOTTOM_RIGHT);
        overlayParent.getChildren().add(host);
        host.setMaxSize(VBox.USE_PREF_SIZE, VBox.USE_PREF_SIZE);
    }

    public void show(String message, Kind kind) {
        Label text = new Label(message);
        text.setWrapText(true);
        HBox box = new HBox(text);
        box.getStyleClass().add("toast");
        if (kind == Kind.ERROR) {
            box.getStyleClass().add("error");
        } else if (kind == Kind.SUCCESS) {
            box.getStyleClass().add("success");
        }
        box.setAccessibleRole(AccessibleRole.TEXT);
        box.setAccessibleText(message);
        box.setOnMouseClicked(e -> host.getChildren().remove(box));
        host.getChildren().add(box);
        text.requestFocus();
        PauseTransition t = new PauseTransition(Duration.seconds(kind == Kind.ERROR ? 8 : 4));
        t.setOnFinished(e -> host.getChildren().remove(box));
        t.play();
    }
}
