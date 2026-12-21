package br.ufsc.egc.attila.ui.component;

import static br.ufsc.egc.attila.ui.I18n.t;

import java.util.Optional;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.stage.Window;

/** Diálogos padronizados (confirmação de ações destrutivas, avisos e erros). */
public final class Dialogs {

    private Dialogs() {
    }

    /** Confirmação explícita (RN03). O botão padrão é o de cancelar, por segurança. */
    public static boolean confirm(Window owner, String title, String message, String confirmLabel) {
        ButtonType ok = new ButtonType(confirmLabel, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType(t("action.cancel"), ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert a = base(owner, Alert.AlertType.CONFIRMATION, title, message, ok, cancel);
        ((javafx.scene.control.Button) a.getDialogPane().lookupButton(ok)).setDefaultButton(false);
        ((javafx.scene.control.Button) a.getDialogPane().lookupButton(cancel)).setDefaultButton(true);
        Optional<ButtonType> r = a.showAndWait();
        return r.isPresent() && r.get() == ok;
    }

    /** Três opções (ex.: recuperar, descartar, decidir depois). Devolve 0, 1 ou 2. */
    public static int choose(Window owner, String title, String message, String first, String second, String third) {
        ButtonType b1 = new ButtonType(first, ButtonBar.ButtonData.YES);
        ButtonType b2 = new ButtonType(second, ButtonBar.ButtonData.NO);
        ButtonType b3 = new ButtonType(third, ButtonBar.ButtonData.CANCEL_CLOSE);
        Optional<ButtonType> r = base(owner, Alert.AlertType.CONFIRMATION, title, message, b1, b2, b3).showAndWait();
        if (r.isEmpty() || r.get() == b3) {
            return 2;
        }
        return r.get() == b1 ? 0 : 1;
    }

    public static void info(Window owner, String title, String message) {
        base(owner, Alert.AlertType.INFORMATION, title, message, ButtonType.OK).showAndWait();
    }

    public static void error(Window owner, String title, String message) {
        base(owner, Alert.AlertType.ERROR, title, message, ButtonType.OK).showAndWait();
    }

    private static Alert base(Window owner, Alert.AlertType type, String title, String message, ButtonType... buttons) {
        Alert a = new Alert(type, "", buttons);
        if (owner != null) {
            a.initOwner(owner);
            if (owner.getScene() != null) {
                a.getDialogPane().getStylesheets().setAll(owner.getScene().getStylesheets());
                a.getDialogPane().setStyle(owner.getScene().getRoot().getStyle());
            }
        }
        a.setTitle(title);
        a.setHeaderText(title);
        Label content = new Label(message);
        content.setWrapText(true);
        content.setMaxWidth(560);
        a.getDialogPane().setContent(content);
        a.getDialogPane().setAccessibleText(title + ". " + message);
        return a;
    }
}
