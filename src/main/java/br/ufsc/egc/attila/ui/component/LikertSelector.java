package br.ufsc.egc.attila.ui.component;

import static br.ufsc.egc.attila.ui.I18n.t;

import br.ufsc.egc.attila.domain.model.Likert;
import java.util.function.BiConsumer;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Button;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;

/**
 * Seleção na escala Likert 0–5, operável pelo teclado (setas, números 0–5, Delete limpa)
 * e com descrição de cada valor para leitores de tela.
 */
public final class LikertSelector extends HBox {

    private final ToggleGroup group = new ToggleGroup();
    private final ToggleButton[] options = new ToggleButton[Likert.MAX + 1];
    private final Button clear = new Button("—");
    private BiConsumer<Integer, Integer> onChange = (oldV, newV) -> { };
    private boolean updating;
    private Integer value;

    public LikertSelector(String criterionLabel) {
        super(4);
        setAccessibleRole(AccessibleRole.TOGGLE_BUTTON);
        for (int i = Likert.MIN; i <= Likert.MAX; i++) {
            ToggleButton b = new ToggleButton(String.valueOf(i));
            b.getStyleClass().add("likert-option");
            b.setToggleGroup(group);
            b.setUserData(i);
            String desc = t("likert." + i);
            b.setTooltip(new Tooltip(i + " — " + desc));
            b.setAccessibleText(criterionLabel + ": " + i + ", " + desc);
            options[i] = b;
            getChildren().add(b);
        }
        clear.getStyleClass().addAll("button", "small", "link");
        clear.setTooltip(new Tooltip(t("checklist.clear")));
        clear.setAccessibleText(criterionLabel + ": " + t("checklist.clear"));
        clear.setOnAction(e -> userSet(null));
        getChildren().add(clear);

        group.selectedToggleProperty().addListener((obs, o, n) -> {
            if (updating) {
                return;
            }
            Integer nv = n == null ? null : (Integer) n.getUserData();
            Integer old = value;
            value = nv;
            if (n == null && o != null) {
                // clique na opção já selecionada não deve apagar sem querer
                updating = true;
                o.setSelected(true);
                updating = false;
                value = old;
                return;
            }
            onChange.accept(old, nv);
        });
        setOnKeyPressed(e -> {
            KeyCode k = e.getCode();
            if (k.isDigitKey()) {
                int d = Integer.parseInt(e.getText().isBlank() ? "-1" : e.getText().substring(0, 1).replaceAll("\\D", "-1"));
                if (d >= Likert.MIN && d <= Likert.MAX) {
                    userSet(d);
                    options[d].requestFocus();
                    e.consume();
                }
            } else if (k == KeyCode.DELETE || k == KeyCode.BACK_SPACE) {
                userSet(null);
                e.consume();
            }
        });
    }

    private void userSet(Integer v) {
        Integer old = value;
        if (java.util.Objects.equals(old, v)) {
            return;
        }
        setValue(v);
        onChange.accept(old, v);
    }

    /** Define o valor sem disparar o evento de alteração. */
    public void setValue(Integer v) {
        updating = true;
        value = v;
        if (v == null) {
            group.selectToggle(null);
        } else {
            group.selectToggle(options[v]);
        }
        updating = false;
    }

    public Integer getValue() {
        return value;
    }

    /** Ouvinte chamado com (valor anterior, novo valor) quando o usuário altera. */
    public void setOnChange(BiConsumer<Integer, Integer> listener) {
        this.onChange = listener;
    }
}
