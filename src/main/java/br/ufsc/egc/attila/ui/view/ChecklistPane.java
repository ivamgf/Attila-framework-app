package br.ufsc.egc.attila.ui.view;

import static br.ufsc.egc.attila.ui.I18n.t;

import br.ufsc.egc.attila.application.UndoManager;
import br.ufsc.egc.attila.domain.model.Category;
import br.ufsc.egc.attila.domain.model.ChecklistType;
import br.ufsc.egc.attila.domain.model.CriteriaCatalog;
import br.ufsc.egc.attila.domain.model.Criterion;
import br.ufsc.egc.attila.domain.scoring.AccessibilityCalculator;
import br.ufsc.egc.attila.domain.scoring.CategoryResult;
import br.ufsc.egc.attila.domain.scoring.PhaseResult;
import br.ufsc.egc.attila.infrastructure.io.PdfReportWriter;
import br.ufsc.egc.attila.ui.I18n;
import br.ufsc.egc.attila.ui.Navigator;
import br.ufsc.egc.attila.ui.Ui;
import br.ufsc.egc.attila.ui.component.LikertSelector;
import br.ufsc.egc.attila.ui.component.Toast;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import javafx.geometry.Pos;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Checklist do framework Attila: critérios agrupados nas sete categorias, resposta em escala
 * Likert 0–5 e cálculo imediato das equações 1–3. Cada resposta é gravada na hora (autosave)
 * e pode ser desfeita (Ctrl+Z).
 */
public final class ChecklistPane extends VBox {

    /** Persistência das respostas. */
    public interface Store {
        Map<String, Integer> load();

        void save(String criterionCode, Integer likert);
    }

    private final ChecklistType type;
    private final CriteriaCatalog catalog;
    private final AccessibilityCalculator calculator;
    private final UndoManager undo;
    private final Navigator nav;
    private final Store store;
    private final Runnable onChange;
    private final Map<String, Integer> answers = new HashMap<>();
    private final Map<String, LikertSelector> selectors = new HashMap<>();
    private final Map<Category, Label> categoryScores = new EnumMap<>(Category.class);
    private final Map<Category, TitledPane> sections = new EnumMap<>(Category.class);
    private final Label phaseScore = new Label();
    private final Label progress = new Label();
    private final ComboBox<Category> jump = new ComboBox<>();

    public ChecklistPane(ChecklistType type, CriteriaCatalog catalog, UndoManager undo, Navigator nav,
                         Store store, Runnable onChange) {
        super(12);
        this.type = type;
        this.catalog = catalog;
        this.calculator = new AccessibilityCalculator(catalog);
        this.undo = undo;
        this.nav = nav;
        this.store = store;
        this.onChange = onChange;

        phaseScore.getStyleClass().add("big-number");
        progress.getStyleClass().add("muted");
        jump.getItems().addAll(Category.values());
        jump.setPromptText(t("checklist.jump"));
        jump.setAccessibleText(t("checklist.jump"));
        jump.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(Category c) {
                return c == null ? "" : c.label();
            }

            @Override
            public Category fromString(String s) {
                return null;
            }
        });
        jump.valueProperty().addListener((o, a, c) -> {
            if (c != null) {
                sections.values().forEach(p -> p.setExpanded(false));
                TitledPane p = sections.get(c);
                p.setExpanded(true);
                p.requestFocus();
            }
        });

        VBox summary = new VBox(4, Ui.heading(type.label(), "h3"), Ui.muted(t("checklist.instructions")),
                new HBox(16, phaseScore, progress, Ui.grow(), jump));
        ((HBox) summary.getChildren().get(2)).setAlignment(Pos.CENTER_LEFT);
        summary.getStyleClass().addAll("card", "card-accent");
        getChildren().add(summary);

        Function<Criterion, String> question = c -> c.questionFor(type);
        boolean first = true;
        for (Category cat : Category.values()) {
            VBox rows = new VBox();
            for (Criterion c : catalog.criteria(cat)) {
                rows.getChildren().add(row(c, question.apply(c)));
            }
            Label score = new Label();
            score.getStyleClass().add("score-pill");
            categoryScores.put(cat, score);
            Label title = new Label(cat.label() + " (" + catalog.criteria(cat).size() + ")");
            title.getStyleClass().add("h4");
            HBox head = new HBox(12, title, Ui.grow(), score);
            head.setAlignment(Pos.CENTER_LEFT);
            head.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(head, Priority.ALWAYS);
            TitledPane pane = new TitledPane(null, rows);
            pane.setGraphic(head);
            pane.setExpanded(first);
            pane.setAccessibleText(cat.label());
            head.prefWidthProperty().bind(pane.widthProperty().subtract(48));
            first = false;
            sections.put(cat, pane);
            getChildren().add(pane);
        }
    }

    private VBox row(Criterion c, String questionText) {
        Label code = new Label(c.code());
        code.getStyleClass().add("criterion-code");
        Label name = new Label(c.name());
        name.getStyleClass().add("criterion-name");
        name.setWrapText(true);
        HBox top = new HBox(8, code, name);
        if (c.complementary()) {
            Label comp = new Label(t("checklist.complementary"));
            comp.getStyleClass().add("criterion-complementary");
            top.getChildren().add(comp);
        }
        Label q = new Label(questionText);
        q.setWrapText(true);
        q.getStyleClass().add("muted");
        LikertSelector selector = new LikertSelector(c.code() + " " + c.name());
        selector.setOnChange((oldV, newV) -> change(c.code(), oldV, newV));
        selectors.put(c.code(), selector);
        VBox box = new VBox(4, top, q, selector);
        box.getStyleClass().add("criterion-row");
        return box;
    }

    /** Recarrega as respostas gravadas. */
    public void reload() {
        try {
            answers.clear();
            answers.putAll(store.load());
            selectors.forEach((code, s) -> s.setValue(answers.get(code)));
            updateScores();
        } catch (RuntimeException e) {
            nav.toast(I18n.error(e), Toast.Kind.ERROR);
        }
    }

    private void change(String code, Integer oldV, Integer newV) {
        if (Objects.equals(oldV, newV)) {
            return;
        }
        try {
            undo.perform(new UndoManager.Command() {
                @Override
                public String description() {
                    return t("undo.answer", code);
                }

                @Override
                public void execute() {
                    apply(code, newV);
                }

                @Override
                public void undo() {
                    apply(code, oldV);
                }
            });
        } catch (RuntimeException e) {
            selectors.get(code).setValue(oldV);
            nav.toast(I18n.error(e), Toast.Kind.ERROR);
        }
    }

    private void apply(String code, Integer value) {
        store.save(code, value);
        if (value == null) {
            answers.remove(code);
        } else {
            answers.put(code, value);
        }
        LikertSelector s = selectors.get(code);
        if (s != null) {
            s.setValue(value);
        }
        updateScores();
        onChange.run();
    }

    private void updateScores() {
        PhaseResult r = calculator.phase(type, answers);
        for (CategoryResult c : r.categories()) {
            Label l = categoryScores.get(c.category());
            l.setText(c.answered() + "/" + c.criteriaCount() + " · " + PdfReportWriter.pct(c.percent()));
            l.setAccessibleText(t("checklist.categoryScore", c.category().label(), c.answered(), c.criteriaCount(),
                    PdfReportWriter.pct(c.percent())));
        }
        phaseScore.setText(PdfReportWriter.pct(r.percent()));
        phaseScore.setAccessibleText(t("checklist.phaseScore", PdfReportWriter.pct(r.percent())));
        progress.setText(t("checklist.progress", answers.size(), catalog.size(), r.level().label()));
    }
}
