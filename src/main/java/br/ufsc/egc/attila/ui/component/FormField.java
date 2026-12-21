package br.ufsc.egc.attila.ui.component;

import static br.ufsc.egc.attila.ui.I18n.t;

import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Campo de formulário com rótulo associado, indicação de obrigatoriedade e mensagem de erro
 * mostrada junto ao próprio campo (RN01, WCAG 3.3.1).
 */
public final class FormField extends VBox {

    private final Control control;
    private final Label error = new Label();
    private final String labelText;

    public FormField(String label, Control control, boolean required) {
        this(label, control, required, null);
    }

    public FormField(String label, Control control, boolean required, String help) {
        this.control = control;
        this.labelText = label;
        getStyleClass().add("form-field");
        Label l = new Label(label);
        l.getStyleClass().add("field-label");
        l.setLabelFor(control);
        HBox head = new HBox(4, l);
        if (required) {
            Label star = new Label("*");
            star.getStyleClass().add("field-required");
            star.setAccessibleText(t("form.required"));
            head.getChildren().add(star);
        }
        control.setAccessibleText(label + (required ? ", " + t("form.required") : ""));
        if (help != null) {
            control.setAccessibleHelp(help);
            control.setTooltip(new javafx.scene.control.Tooltip(help));
        }
        error.getStyleClass().add("field-error");
        error.setWrapText(true);
        error.setVisible(false);
        error.setManaged(false);
        control.setMaxWidth(Double.MAX_VALUE);
        getChildren().addAll(head, control, error);
    }

    public Control control() {
        return control;
    }

    public void setError(String message) {
        if (message == null) {
            clearError();
            return;
        }
        error.setText(message);
        error.setVisible(true);
        error.setManaged(true);
        if (!control.getStyleClass().contains("field-invalid")) {
            control.getStyleClass().add("field-invalid");
        }
        control.setAccessibleText(labelText + ". " + t("form.error") + ": " + message);
        control.notifyAccessibleAttributeChanged(AccessibleAttribute.TEXT);
    }

    public void clearError() {
        error.setVisible(false);
        error.setManaged(false);
        control.getStyleClass().remove("field-invalid");
        control.setAccessibleText(labelText);
    }

    public boolean hasError() {
        return error.isVisible();
    }

    /**
     * Mostra os erros de validação junto aos campos (chaves "validation.*").
     *
     * @return {@code true} se não houver erros
     */
    public static boolean apply(java.util.Map<String, FormField> fields, java.util.Map<String, String> errors) {
        FormField first = null;
        for (var e : fields.entrySet()) {
            String key = errors.get(e.getKey());
            if (key == null) {
                e.getValue().clearError();
            } else {
                e.getValue().setError(t(key));
                if (first == null) {
                    first = e.getValue();
                }
            }
        }
        if (first != null) {
            first.control().requestFocus();
        }
        return errors.isEmpty();
    }

    public static Node spacer() {
        javafx.scene.layout.Region r = new javafx.scene.layout.Region();
        HBox.setHgrow(r, javafx.scene.layout.Priority.ALWAYS);
        return r;
    }
}
