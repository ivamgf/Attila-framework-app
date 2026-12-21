package br.ufsc.egc.attila.ui.view;

import static br.ufsc.egc.attila.ui.I18n.t;

import br.ufsc.egc.attila.application.ApproachService;
import br.ufsc.egc.attila.domain.exception.ReferencedRecordException;
import br.ufsc.egc.attila.domain.model.AssistiveApproach;
import br.ufsc.egc.attila.domain.validation.ValidationException;
import br.ufsc.egc.attila.domain.validation.Validators;
import br.ufsc.egc.attila.ui.AppContext;
import br.ufsc.egc.attila.ui.I18n;
import br.ufsc.egc.attila.ui.Navigator;
import br.ufsc.egc.attila.ui.Ui;
import br.ufsc.egc.attila.ui.View;
import br.ufsc.egc.attila.ui.component.Dialogs;
import br.ufsc.egc.attila.ui.component.EmptyState;
import br.ufsc.egc.attila.ui.component.FormField;
import br.ufsc.egc.attila.ui.component.Toast;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javafx.animation.PauseTransition;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/** Ferramentas assistivas analisadas na fase 2 do framework. */
public final class ApproachView implements View {

    private final AppContext ctx;
    private final Navigator nav;
    private final ApproachService service;
    private final TextField search = new TextField();
    private final ListView<AssistiveApproach> list = new ListView<>();
    private final VBox detail = new VBox(16);
    private final PauseTransition debounce = new PauseTransition(Duration.millis(250));
    private final TextField name = new TextField();
    private final TextField vendor = new TextField();
    private final TextField technology = new TextField();
    private final TextField reference = new TextField();
    private final TextArea description = new TextArea();
    private final Map<String, FormField> fields = new LinkedHashMap<>();
    private final Node node;
    private AssistiveApproach editing;

    public ApproachView(AppContext ctx, Navigator nav) {
        this.ctx = ctx;
        this.nav = nav;
        this.service = ctx.approaches();
        search.setPromptText(t("approach.search"));
        search.setAccessibleText(t("approach.search"));
        search.getStyleClass().add("search-field");
        search.textProperty().addListener((o, a, b) -> debounce.playFromStart());
        debounce.setOnFinished(e -> reload(null));
        list.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(AssistiveApproach a, boolean empty) {
                super.updateItem(a, empty);
                setText(empty || a == null ? null : a.name());
            }
        });
        list.setAccessibleText(t("nav.approaches"));
        list.setPlaceholder(new EmptyState(t("approach.empty.title"), t("approach.empty.text")));
        list.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> {
            if (b != null) {
                edit(b);
            }
        });
        Button add = Ui.withTip(Ui.primary(t("approach.new"), e -> createNew()), t("approach.new") + " (Ctrl+N)");
        VBox left = new VBox(8, Ui.toolbar(add), search, list);
        left.getStyleClass().add("master-pane");
        VBox.setVgrow(list, Priority.ALWAYS);
        left.setMinWidth(240);
        description.setWrapText(true);
        description.setPrefRowCount(5);
        fields.put("name", new FormField(t("approach.name"), name, true));
        fields.put("vendor", new FormField(t("approach.vendor"), vendor, false));
        fields.put("technology", new FormField(t("approach.technology"), technology, false, t("approach.technology.help")));
        fields.put("reference", new FormField(t("approach.reference"), reference, false, t("approach.reference.help")));
        fields.put("description", new FormField(t("approach.description"), description, false));
        SplitPane split = new SplitPane(left, Ui.scroll(detail));
        split.setDividerPositions(0.3);
        split.getStyleClass().add("master-detail");
        VBox.setVgrow(split, Priority.ALWAYS);
        node = Ui.page(t("nav.approaches"), t("approach.subtitle"), split);
        showEmpty();
    }

    private void showEmpty() {
        detail.getChildren().setAll(new EmptyState(t("approach.select.title"), t("approach.select.text"),
                Ui.primary(t("approach.new"), e -> createNew())));
    }

    private void reload(Long select) {
        try {
            List<AssistiveApproach> items = service.list(search.getText());
            list.getItems().setAll(items);
            if (select != null) {
                items.stream().filter(a -> a.id().equals(select)).findFirst().ifPresent(a -> list.getSelectionModel().select(a));
            }
        } catch (RuntimeException e) {
            nav.toast(I18n.error(e), Toast.Kind.ERROR);
        }
    }

    private static String orEmpty(String s) {
        return s == null ? "" : s;
    }

    private void edit(AssistiveApproach a) {
        editing = a;
        name.setText(orEmpty(a.name()));
        vendor.setText(orEmpty(a.vendor()));
        technology.setText(orEmpty(a.technology()));
        reference.setText(orEmpty(a.reference()));
        description.setText(orEmpty(a.description()));
        fields.values().forEach(FormField::clearError);
        Button save = Ui.withTip(Ui.primary(t("action.save"), e -> save()), t("action.save") + " (Ctrl+S)");
        Button delete = Ui.button(t("action.delete"), "danger", e -> delete());
        delete.setDisable(a.id() == null);
        GridPane g = new GridPane();
        g.setHgap(16);
        g.setVgap(12);
        g.add(fields.get("name"), 0, 0);
        g.add(fields.get("vendor"), 1, 0);
        g.add(fields.get("technology"), 0, 1);
        g.add(fields.get("reference"), 1, 1);
        g.add(fields.get("description"), 0, 2, 2, 1);
        javafx.scene.layout.ColumnConstraints cc = new javafx.scene.layout.ColumnConstraints();
        cc.setPercentWidth(50);
        g.getColumnConstraints().setAll(cc, cc);
        detail.getChildren().setAll(Ui.card(Ui.heading(a.id() == null ? t("approach.new") : a.name(), "h2"), g,
                Ui.muted(t("form.requiredLegend")), Ui.toolbar(save, delete)));
        name.requestFocus();
    }

    @Override
    public void save() {
        if (editing == null) {
            return;
        }
        AssistiveApproach a = new AssistiveApproach(editing.id(), editing.uuid(), name.getText(), vendor.getText(),
                technology.getText(), reference.getText(), description.getText(), editing.createdAt(), editing.updatedAt());
        if (!FormField.apply(fields, Validators.validate(a).errors())) {
            nav.toast(t("error.validation"), Toast.Kind.ERROR);
            return;
        }
        try {
            AssistiveApproach saved = service.save(a);
            nav.toast(t("approach.saved", saved.name()), Toast.Kind.SUCCESS);
            reload(saved.id());
            edit(saved);
        } catch (ValidationException e) {
            FormField.apply(fields, e.errors());
        } catch (RuntimeException e) {
            nav.toast(I18n.error(e), Toast.Kind.ERROR);
        }
    }

    private void delete() {
        if (editing == null || editing.id() == null || !Dialogs.confirm(nav.window(), t("approach.delete.title"),
                t("approach.delete.text", editing.name()), t("action.delete"))) {
            return;
        }
        try {
            service.delete(editing.id());
            nav.toast(t("approach.deleted", editing.name()), Toast.Kind.SUCCESS);
            editing = null;
            reload(null);
            showEmpty();
        } catch (ReferencedRecordException e) {
            Dialogs.error(nav.window(), t("approach.delete.title"), t("approach.delete.referenced", e.references()));
        } catch (RuntimeException e) {
            nav.toast(I18n.error(e), Toast.Kind.ERROR);
        }
    }

    @Override
    public Node node() {
        return node;
    }

    @Override
    public String title() {
        return t("nav.approaches");
    }

    @Override
    public void onShow() {
        reload(editing == null ? null : editing.id());
    }

    @Override
    public void createNew() {
        list.getSelectionModel().clearSelection();
        edit(ApproachService.blank());
    }

    @Override
    public void focusSearch() {
        search.requestFocus();
    }
}
