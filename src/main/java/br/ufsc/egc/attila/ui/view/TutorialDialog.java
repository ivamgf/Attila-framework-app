package br.ufsc.egc.attila.ui.view;

import static br.ufsc.egc.attila.ui.I18n.t;

import br.ufsc.egc.attila.application.Preferences;
import br.ufsc.egc.attila.ui.AppContext;
import java.util.List;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/**
 * Tutorial de primeiros passos (RF13/UC01): passos curtos, navegáveis pelo teclado, que
 * explicam o fluxo das cinco etapas do framework Attila no aplicativo.
 */
public final class TutorialDialog {

    /** Chaves de título e texto de cada passo. */
    static final List<String> STEPS = List.of("welcome", "world", "approach", "evaluation", "checklist",
            "tests", "report", "data", "accessibility");

    private TutorialDialog() {
    }

    public static void show(Window owner, AppContext ctx) {
        Dialog<Void> d = new Dialog<>();
        if (owner != null) {
            d.initOwner(owner);
            if (owner.getScene() != null) {
                d.getDialogPane().getStylesheets().setAll(owner.getScene().getStylesheets());
            }
        }
        d.setTitle(t("tutorial.title"));
        ButtonType back = new ButtonType(t("tutorial.back"), ButtonBar.ButtonData.BACK_PREVIOUS);
        ButtonType next = new ButtonType(t("tutorial.next"), ButtonBar.ButtonData.NEXT_FORWARD);
        ButtonType close = new ButtonType(t("tutorial.close"), ButtonBar.ButtonData.CANCEL_CLOSE);
        d.getDialogPane().getButtonTypes().setAll(back, next, close);

        Label step = new Label();
        step.getStyleClass().add("caption");
        Label title = new Label();
        title.getStyleClass().add("h2");
        title.setWrapText(true);
        Label text = new Label();
        text.setWrapText(true);
        text.setMaxWidth(520);
        VBox box = new VBox(12, step, title, text);
        box.setPrefWidth(560);
        d.getDialogPane().setContent(box);

        int[] index = {0};
        Runnable render = () -> {
            String key = STEPS.get(index[0]);
            step.setText(t("tutorial.step", index[0] + 1, STEPS.size()));
            title.setText(t("tutorial." + key + ".title"));
            text.setText(t("tutorial." + key + ".text"));
            d.getDialogPane().setAccessibleText(title.getText() + ". " + text.getText());
            ((Button) d.getDialogPane().lookupButton(back)).setDisable(index[0] == 0);
            ((Button) d.getDialogPane().lookupButton(next)).setText(
                    index[0] == STEPS.size() - 1 ? t("tutorial.finish") : t("tutorial.next"));
        };
        Button nextButton = (Button) d.getDialogPane().lookupButton(next);
        nextButton.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            if (index[0] < STEPS.size() - 1) {
                index[0]++;
                render.run();
                e.consume();
            }
        });
        ((Button) d.getDialogPane().lookupButton(back)).addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            if (index[0] > 0) {
                index[0]--;
                render.run();
            }
            e.consume();
        });
        render.run();
        d.showAndWait();

        Preferences p = ctx.preferences().get();
        if (!p.isTutorialSeen()) {
            p.setTutorialSeen(true);
            ctx.preferences().update(p);
        }
    }
}
