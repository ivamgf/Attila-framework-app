package br.ufsc.egc.attila.ui.view;

import static br.ufsc.egc.attila.ui.I18n.t;

import br.ufsc.egc.attila.application.EvaluationService;
import br.ufsc.egc.attila.application.RecoveryService;
import br.ufsc.egc.attila.application.ReportData;
import br.ufsc.egc.attila.domain.model.AssistiveApproach;
import br.ufsc.egc.attila.domain.model.ChecklistType;
import br.ufsc.egc.attila.domain.model.Evaluation;
import br.ufsc.egc.attila.domain.model.EvaluationStatus;
import br.ufsc.egc.attila.domain.model.Participant;
import br.ufsc.egc.attila.domain.model.VirtualWorld;
import br.ufsc.egc.attila.domain.model.VisionCondition;
import br.ufsc.egc.attila.domain.scoring.AccessibilityLevel;
import br.ufsc.egc.attila.domain.scoring.EvaluationReport;
import br.ufsc.egc.attila.domain.scoring.PhaseResult;
import br.ufsc.egc.attila.domain.scoring.Recommendation;
import br.ufsc.egc.attila.domain.validation.ValidationException;
import br.ufsc.egc.attila.domain.validation.Validators;
import br.ufsc.egc.attila.infrastructure.config.AppInfo;
import br.ufsc.egc.attila.infrastructure.io.PdfReportWriter;
import br.ufsc.egc.attila.ui.AppContext;
import br.ufsc.egc.attila.ui.Async;
import br.ufsc.egc.attila.ui.I18n;
import br.ufsc.egc.attila.ui.Navigator;
import br.ufsc.egc.attila.ui.Printing;
import br.ufsc.egc.attila.ui.Ui;
import br.ufsc.egc.attila.ui.View;
import br.ufsc.egc.attila.ui.component.CategoryBars;
import br.ufsc.egc.attila.ui.component.Dialogs;
import br.ufsc.egc.attila.ui.component.FormField;
import br.ufsc.egc.attila.ui.component.Toast;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import javafx.util.StringConverter;

/**
 * Editor de uma avaliação, organizado pelas cinco etapas do framework Attila (abas 1–5).
 * A aba 1 é o formulário principal (RF01, RN01) com rascunho automático (RNF06).
 */
public final class EvaluationEditorView implements View {

    private final AppContext ctx;
    private final Navigator nav;
    private final EvaluationService service;
    private Evaluation evaluation;

    private final Label heading = Ui.heading("", "h1");
    private final Label statusBadgeHolder = new Label();
    private final TabPane tabs = new TabPane();
    private final Tab dataTab = new Tab();
    private final Tab approachTab = new Tab();
    private final Tab worldTab = new Tab();
    private final Tab testsTab = new Tab();
    private final Tab reportTab = new Tab();

    // aba 1
    private final TextField title = new TextField();
    private final ComboBox<VirtualWorld> world = new ComboBox<>();
    private final ComboBox<AssistiveApproach> approach = new ComboBox<>();
    private final TextField evaluator = new TextField();
    private final ComboBox<EvaluationStatus> status = new ComboBox<>();
    private final TextArea notes = new TextArea();
    private final Map<String, FormField> fields = new LinkedHashMap<>();
    private final VBox mapping = new VBox(6);
    private final Label draftInfo = Ui.muted("");
    private final PauseTransition draftTimer = new PauseTransition(Duration.seconds(2));
    private boolean dirty;
    private boolean filling;

    // abas 2–4
    private ChecklistPane approachChecklist;
    private ChecklistPane worldChecklist;
    private final ListView<Participant> participants = new ListView<>();
    private final BorderPane participantDetail = new BorderPane();
    private final Label testsSummary = new Label();

    // aba 5
    private final VBox reportBox = new VBox(16);
    private final TextArea conclusions = new TextArea();

    private final Node node;

    public EvaluationEditorView(AppContext ctx, Navigator nav, Long evaluationId) {
        this.ctx = ctx;
        this.nav = nav;
        this.service = ctx.evaluations();
        this.evaluation = evaluationId == null ? EvaluationService.blank() : service.get(evaluationId);

        dataTab.setContent(Ui.scroll(buildDataTab()));
        approachTab.setContent(Ui.scroll(new VBox()));
        worldTab.setContent(Ui.scroll(new VBox()));
        testsTab.setContent(buildTestsTab());
        reportTab.setContent(Ui.scroll(buildReportTab()));
        dataTab.setText("1. " + t("editor.tab.mapping"));
        approachTab.setText("2. " + t("editor.tab.approach"));
        worldTab.setText("3. " + t("editor.tab.world"));
        testsTab.setText("4. " + t("editor.tab.tests"));
        reportTab.setText("5. " + t("editor.tab.report"));
        tabs.getTabs().addAll(dataTab, approachTab, worldTab, testsTab, reportTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> refreshTab(b));
        VBox.setVgrow(tabs, Priority.ALWAYS);

        Button back = Ui.button("← " + t("nav.evaluations"), "link", e -> nav.show(Navigator.Section.EVALUATIONS));
        HBox head = new HBox(12, heading, statusBadgeHolder);
        head.setAlignment(Pos.CENTER_LEFT);
        head.getStyleClass().add("page-header");
        VBox page = new VBox(8, back, head, tabs);
        page.getStyleClass().add("page");
        node = page;

        fill(evaluation);
        offerDraft();
        updateHeader();
    }

    // ------------------------------------------------------------------ aba 1: dados e mapeamento

    private Node buildDataTab() {
        title.setPromptText(t("editor.title.prompt"));
        world.setConverter(converter(VirtualWorld::name));
        approach.setConverter(converter(a -> a == null ? t("editor.approach.none") : a.name()));
        status.getItems().setAll(EvaluationStatus.values());
        status.setConverter(converter(EvaluationStatus::label));
        notes.setWrapText(true);
        notes.setPrefRowCount(5);

        fields.put("title", new FormField(t("evaluation.title"), title, true, t("editor.title.help")));
        fields.put("virtualWorld", new FormField(t("evaluation.world"), world, true, t("editor.world.help")));
        fields.put("approach", new FormField(t("evaluation.approach"), approach, false, t("editor.approach.help")));
        fields.put("evaluator", new FormField(t("evaluation.evaluator"), evaluator, false));
        fields.put("status", new FormField(t("evaluation.status"), status, false));
        fields.put("notes", new FormField(t("evaluation.notes"), notes, false));

        title.textProperty().addListener((o, a, b) -> changed());
        evaluator.textProperty().addListener((o, a, b) -> changed());
        notes.textProperty().addListener((o, a, b) -> changed());
        world.valueProperty().addListener((o, a, b) -> {
            changed();
            showMapping(b);
        });
        approach.valueProperty().addListener((o, a, b) -> changed());
        status.valueProperty().addListener((o, a, b) -> changed());
        draftTimer.setOnFinished(e -> saveDraft());

        Hyperlink newWorld = new Hyperlink(t("editor.world.manage"));
        newWorld.setOnAction(e -> nav.show(Navigator.Section.WORLDS));
        Hyperlink newApproach = new Hyperlink(t("editor.approach.manage"));
        newApproach.setOnAction(e -> nav.show(Navigator.Section.APPROACHES));

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(12);
        grid.add(fields.get("title"), 0, 0, 2, 1);
        grid.add(new VBox(2, fields.get("virtualWorld"), newWorld), 0, 1);
        grid.add(new VBox(2, fields.get("approach"), newApproach), 1, 1);
        grid.add(fields.get("evaluator"), 0, 2);
        grid.add(fields.get("status"), 1, 2);
        grid.add(fields.get("notes"), 0, 3, 2, 1);
        javafx.scene.layout.ColumnConstraints cc = new javafx.scene.layout.ColumnConstraints();
        cc.setPercentWidth(50);
        grid.getColumnConstraints().addAll(cc, cc);

        Button save = Ui.withTip(Ui.primary(t("action.save"), e -> save()), t("action.save") + " (Ctrl+S)");
        Button cancel = Ui.button(t("action.discard"), null, e -> discard());
        Label required = Ui.muted(t("form.requiredLegend"));

        VBox mappingCard = Ui.card(Ui.heading(t("editor.mapping.title"), "h3"), mapping);
        return new VBox(16, Ui.muted(t("editor.mapping.intro")), Ui.card(grid, required),
                Ui.toolbar(save, cancel, draftInfo), mappingCard);
    }

    private static <T> StringConverter<T> converter(java.util.function.Function<T, String> f) {
        return new StringConverter<>() {
            @Override
            public String toString(T v) {
                return v == null ? "" : f.apply(v);
            }

            @Override
            public T fromString(String s) {
                return null;
            }
        };
    }

    private void loadChoices() {
        Long w = world.getValue() == null ? evaluation.virtualWorldId() : world.getValue().id();
        Long a = approach.getValue() == null ? evaluation.approachId() : approach.getValue().id();
        boolean wasDirty = dirty;
        filling = true;
        world.getItems().setAll(ctx.worlds().list(null));
        approach.getItems().setAll((AssistiveApproach) null);
        approach.getItems().addAll(ctx.approaches().list(null));
        world.setValue(world.getItems().stream().filter(v -> Objects.equals(v.id(), w)).findFirst().orElse(null));
        approach.setValue(approach.getItems().stream().filter(v -> v != null && Objects.equals(v.id(), a))
                .findFirst().orElse(null));
        filling = false;
        dirty = wasDirty;
    }

    private void fill(Evaluation e) {
        filling = true;
        title.setText(e.title() == null ? "" : e.title());
        evaluator.setText(e.evaluator() == null ? "" : e.evaluator());
        notes.setText(e.notes() == null ? "" : e.notes());
        status.setValue(e.status());
        conclusions.setText(e.recommendations() == null ? "" : e.recommendations());
        filling = false;
        loadChoices();
        dirty = false;
        fields.values().forEach(FormField::clearError);
    }

    private Evaluation formValue() {
        VirtualWorld w = world.getValue();
        AssistiveApproach a = approach.getValue();
        return new Evaluation(evaluation.id(), evaluation.uuid(), title.getText(), w == null ? null : w.id(),
                a == null ? null : a.id(), evaluator.getText(), status.getValue(), notes.getText(),
                conclusions.getText(), evaluation.createdAt(), evaluation.updatedAt());
    }

    private void changed() {
        if (filling) {
            return;
        }
        dirty = true;
        draftTimer.playFromStart();
        // validação em linha só para campos já marcados com erro
        if (fields.values().stream().anyMatch(FormField::hasError)) {
            FormField.apply(fields, Validators.validate(formValue()).errors());
        }
    }

    private void showMapping(VirtualWorld w) {
        mapping.getChildren().clear();
        if (w == null) {
            mapping.getChildren().add(Ui.muted(t("editor.mapping.none")));
            return;
        }
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(4);
        g.addRow(0, strong(t("world.platform")), new Label(orDash(w.platform())));
        g.addRow(1, strong(t("world.url")), new Label(orDash(w.url())));
        g.addRow(2, strong(t("world.context")), new Label(orDash(w.learningContext())));
        Label desc = new Label(orDash(w.description()));
        desc.setWrapText(true);
        g.addRow(3, strong(t("world.description")), desc);
        int assets = w.id() == null ? 0 : ctx.worlds().assets(w.id()).size();
        g.addRow(4, strong(t("world.assets")), new Label(t("editor.mapping.assets", assets)));
        mapping.getChildren().add(g);
    }

    private static Label strong(String s) {
        Label l = new Label(s);
        l.getStyleClass().add("label-strong");
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    private static String orDash(String s) {
        return s == null || s.isBlank() ? "—" : s;
    }

    private String draftKey() {
        return "evaluation-" + (evaluation.id() == null ? "new" : evaluation.id());
    }

    private void saveDraft() {
        if (!dirty) {
            return;
        }
        Map<String, String> f = new LinkedHashMap<>();
        f.put("title", title.getText());
        f.put("evaluator", evaluator.getText());
        f.put("notes", notes.getText());
        f.put("conclusions", conclusions.getText());
        f.put("worldId", world.getValue() == null ? "" : String.valueOf(world.getValue().id()));
        f.put("approachId", approach.getValue() == null ? "" : String.valueOf(approach.getValue().id()));
        f.put("status", status.getValue() == null ? "" : status.getValue().name());
        f.put("uuid", evaluation.uuid());
        ctx.recovery().saveDraft(draftKey(), title.getText(), f);
        draftInfo.setText(t("editor.draft.saved", Ui.format(Instant.now())));
    }

    private void offerDraft() {
        ctx.recovery().draft(draftKey()).ifPresent(d -> {
            int c = Dialogs.choose(nav.window(), t("recovery.title"),
                    t("recovery.draft", d.title() == null || d.title().isBlank() ? t("editor.untitled") : d.title(),
                            d.savedAt()),
                    t("recovery.restore"), t("recovery.discard"), t("recovery.later"));
            if (c == 0) {
                applyDraft(d);
            } else if (c == 1) {
                ctx.recovery().discardDraft(draftKey());
            }
        });
    }

    /** Preenche o formulário com um rascunho recuperado. */
    public void applyDraft(RecoveryService.Draft d) {
        Map<String, String> f = d.fields();
        filling = true;
        title.setText(f.getOrDefault("title", ""));
        evaluator.setText(f.getOrDefault("evaluator", ""));
        notes.setText(f.getOrDefault("notes", ""));
        conclusions.setText(f.getOrDefault("conclusions", ""));
        String st = f.getOrDefault("status", "");
        if (!st.isEmpty()) {
            status.setValue(EvaluationStatus.valueOf(st));
        }
        selectById(world, f.get("worldId"), VirtualWorld::id);
        selectById(approach, f.get("approachId"), a -> a == null ? null : a.id());
        filling = false;
        dirty = true;
        draftInfo.setText(t("editor.draft.restored"));
    }

    private static <T> void selectById(ComboBox<T> box, String id, java.util.function.Function<T, Long> idOf) {
        if (id == null || id.isEmpty()) {
            return;
        }
        long v = Long.parseLong(id);
        box.getItems().stream().filter(i -> i != null && Objects.equals(idOf.apply(i), v)).findFirst().ifPresent(box::setValue);
    }

    @Override
    public void save() {
        Evaluation e = formValue();
        if (!FormField.apply(fields, Validators.validate(e).errors())) {
            tabs.getSelectionModel().select(dataTab);
            nav.toast(t("error.validation"), Toast.Kind.ERROR);
            return;
        }
        String oldKey = draftKey();
        try {
            evaluation = service.save(e);
        } catch (ValidationException ex) {
            FormField.apply(fields, ex.errors());
            nav.toast(t("error.validation"), Toast.Kind.ERROR);
            return;
        } catch (RuntimeException ex) {
            nav.toast(I18n.error(ex), Toast.Kind.ERROR);
            return;
        }
        ctx.recovery().discardDraft(oldKey);
        ctx.recovery().discardDraft(draftKey());
        dirty = false;
        draftInfo.setText(t("editor.saved.at", Ui.format(Instant.now())));
        updateHeader();
        nav.toast(t("editor.saved"), Toast.Kind.SUCCESS);
    }

    private void discard() {
        if (dirty && !Dialogs.confirm(nav.window(), t("editor.discard.title"), t("editor.discard.text"),
                t("action.discard"))) {
            return;
        }
        ctx.recovery().discardDraft(draftKey());
        if (evaluation.id() == null) {
            dirty = false;
            nav.show(Navigator.Section.EVALUATIONS);
        } else {
            evaluation = service.get(evaluation.id());
            fill(evaluation);
            draftInfo.setText("");
        }
    }

    private void updateHeader() {
        boolean saved = evaluation.id() != null;
        heading.setText(saved ? evaluation.title() : t("evaluation.new"));
        statusBadgeHolder.setGraphic(saved ? Ui.statusBadge(evaluation.status()) : null);
        for (Tab tab : List.of(approachTab, worldTab, testsTab, reportTab)) {
            tab.setDisable(!saved);
            tab.setTooltip(saved ? null : new javafx.scene.control.Tooltip(t("editor.saveFirst")));
        }
    }

    // ------------------------------------------------------------------ abas 2 e 3: checklists

    private ChecklistPane checklist(ChecklistType type) {
        long id = evaluation.id();
        return new ChecklistPane(type, service.catalog(), ctx.undo(), nav, new ChecklistPane.Store() {
            @Override
            public Map<String, Integer> load() {
                return service.answers(id, type);
            }

            @Override
            public void save(String code, Integer likert) {
                service.setAnswer(id, type, code, likert, null);
            }
        }, this::afterAnswer);
    }

    private void afterAnswer() {
        Evaluation fresh = service.get(evaluation.id());
        evaluation = new Evaluation(fresh.id(), fresh.uuid(), evaluation.title(), evaluation.virtualWorldId(),
                evaluation.approachId(), evaluation.evaluator(), fresh.status(), evaluation.notes(),
                evaluation.recommendations(), fresh.createdAt(), fresh.updatedAt());
        if (!dirty) {
            filling = true;
            status.setValue(fresh.status());
            filling = false;
        }
        updateHeader();
    }

    private void refreshTab(Tab tab) {
        if (evaluation.id() == null || tab == null) {
            return;
        }
        if (tab == approachTab) {
            if (approachChecklist == null) {
                approachChecklist = checklist(ChecklistType.ASSISTIVE_APPROACH);
                VBox v = new VBox(12);
                if (evaluation.approachId() == null) {
                    v.getChildren().add(alert(t("editor.approach.missing")));
                }
                v.getChildren().add(approachChecklist);
                approachTab.setContent(Ui.scroll(v));
            }
            approachChecklist.reload();
        } else if (tab == worldTab) {
            if (worldChecklist == null) {
                worldChecklist = checklist(ChecklistType.VIRTUAL_WORLD);
                worldTab.setContent(Ui.scroll(worldChecklist));
            }
            worldChecklist.reload();
        } else if (tab == testsTab) {
            reloadParticipants(null);
        } else if (tab == reportTab) {
            renderReport();
        } else if (tab == dataTab) {
            loadChoices();
            showMapping(world.getValue());
        }
    }

    private static VBox alert(String text) {
        Label l = new Label(text);
        l.setWrapText(true);
        VBox b = new VBox(l);
        b.getStyleClass().add("alert-box");
        return b;
    }

    // ------------------------------------------------------------------ aba 4: testes com usuários

    private Node buildTestsTab() {
        participants.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Participant p, boolean empty) {
                super.updateItem(p, empty);
                setText(empty || p == null ? null : p.code() + " — " + p.condition().label());
            }
        });
        participants.setAccessibleText(t("tests.participants"));
        participants.setPrefWidth(280);
        participants.setPlaceholder(Ui.muted(t("tests.empty")));
        participants.getSelectionModel().selectedItemProperty().addListener((o, a, p) -> showParticipant(p));

        Button add = Ui.primary(t("tests.add"), e -> addParticipant());
        Button remove = Ui.button(t("action.delete"), "danger", e -> deleteParticipant());
        remove.disableProperty().bind(participants.getSelectionModel().selectedItemProperty().isNull());
        VBox left = new VBox(8, Ui.heading(t("tests.participants"), "h3"), Ui.toolbar(add, remove), participants);
        VBox.setVgrow(participants, Priority.ALWAYS);
        left.setMinWidth(260);
        testsSummary.getStyleClass().add("muted");
        testsSummary.setWrapText(true);
        participantDetail.setCenter(Ui.muted(t("tests.select")));
        BorderPane bp = new BorderPane();
        bp.setTop(new VBox(8, Ui.muted(t("tests.intro")), testsSummary));
        BorderPane.setMargin(bp.getTop(), new Insets(0, 0, 12, 0));
        bp.setLeft(left);
        BorderPane.setMargin(left, new Insets(0, 16, 0, 0));
        bp.setCenter(participantDetail);
        bp.setPadding(new Insets(12, 0, 0, 0));
        return bp;
    }

    private void reloadParticipants(Long selectId) {
        long id = evaluation.id();
        Participant selected = participants.getSelectionModel().getSelectedItem();
        Long keep = selectId != null ? selectId : selected == null ? null : selected.id();
        List<Participant> list = service.participants(id);
        participants.getItems().setAll(list);
        if (keep != null) {
            list.stream().filter(p -> p.id().equals(keep)).findFirst()
                    .ifPresent(p -> participants.getSelectionModel().select(p));
        }
        updateTestsSummary();
    }

    private void updateTestsSummary() {
        PhaseResult r = service.report(evaluation.id()).phase(ChecklistType.USER_TEST).orElse(null);
        if (r == null || !r.hasData()) {
            testsSummary.setText(t("tests.summary.none", participants.getItems().size()));
        } else {
            testsSummary.setText(t("tests.summary", participants.getItems().size(), r.respondents(),
                    PdfReportWriter.pct(r.percent()), r.level().label()));
        }
    }

    private void addParticipant() {
        try {
            Participant p = service.addParticipant(evaluation.id(), VisionCondition.NONE, null);
            reloadParticipants(p.id());
            nav.toast(t("tests.added", p.code()), Toast.Kind.SUCCESS);
        } catch (RuntimeException e) {
            nav.toast(I18n.error(e), Toast.Kind.ERROR);
        }
    }

    private void deleteParticipant() {
        Participant p = participants.getSelectionModel().getSelectedItem();
        if (p == null || !Dialogs.confirm(nav.window(), t("tests.delete.title"), t("tests.delete.text", p.code()),
                t("action.delete"))) {
            return;
        }
        try {
            service.deleteParticipant(evaluation.id(), p.id());
            ctx.undo().clear();
            participantDetail.setCenter(Ui.muted(t("tests.select")));
            reloadParticipants(null);
            nav.toast(t("tests.deleted", p.code()), Toast.Kind.SUCCESS);
        } catch (RuntimeException e) {
            nav.toast(I18n.error(e), Toast.Kind.ERROR);
        }
    }

    private void showParticipant(Participant p) {
        if (p == null) {
            participantDetail.setCenter(Ui.muted(t("tests.select")));
            return;
        }
        TextField code = new TextField(p.code());
        ComboBox<VisionCondition> condition = new ComboBox<>();
        condition.getItems().setAll(VisionCondition.values());
        condition.setValue(p.condition());
        TextField pNotes = new TextField(p.notes() == null ? "" : p.notes());
        FormField codeField = new FormField(t("tests.code"), code, true, t("tests.code.help"));
        FormField condField = new FormField(t("tests.condition"), condition, false, t("tests.condition.help"));
        FormField notesField = new FormField(t("tests.notes"), pNotes, false);
        Button save = Ui.button(t("tests.saveParticipant"), null, e -> {
            Participant changed = new Participant(p.id(), p.evaluationId(), code.getText(), condition.getValue(), pNotes.getText());
            Map<String, FormField> f = Map.of("code", codeField, "notes", notesField);
            if (!FormField.apply(f, Validators.validate(changed).errors())) {
                return;
            }
            try {
                service.saveParticipant(changed);
                reloadParticipants(p.id());
                nav.toast(t("tests.saved", changed.code()), Toast.Kind.SUCCESS);
            } catch (RuntimeException ex) {
                codeField.setError(I18n.error(ex));
            }
        });
        GridPane g = new GridPane();
        g.setHgap(12);
        g.addRow(0, codeField, condField, notesField);
        GridPane.setHgrow(notesField, Priority.ALWAYS);
        HBox actions = Ui.toolbar(save);

        long evalId = evaluation.id();
        ChecklistPane pane = new ChecklistPane(ChecklistType.USER_TEST, service.catalog(), ctx.undo(), nav,
                new ChecklistPane.Store() {
                    @Override
                    public Map<String, Integer> load() {
                        return service.participantAnswers(p.id());
                    }

                    @Override
                    public void save(String c, Integer likert) {
                        service.setParticipantAnswer(evalId, p.id(), c, likert, null);
                    }
                }, () -> {
                    afterAnswer();
                    updateTestsSummary();
                });
        pane.reload();
        VBox v = new VBox(12, Ui.card(Ui.heading(t("tests.participant", p.code()), "h3"), g, actions), pane);
        participantDetail.setCenter(Ui.scroll(v));
    }

    // ------------------------------------------------------------------ aba 5: relatório final

    private Node buildReportTab() {
        conclusions.setWrapText(true);
        conclusions.setPrefRowCount(6);
        conclusions.textProperty().addListener((o, a, b) -> changed());
        return reportBox;
    }

    private void renderReport() {
        Async.run(() -> service.reportData(evaluation.id()), this::showReport,
                e -> nav.toast(I18n.error(e), Toast.Kind.ERROR));
    }

    private void showReport(ReportData d) {
        reportBox.getChildren().setAll(reportContent(d, true));
        Button pdf = Ui.primary(t("report.exportPdf"), e -> exportPdf());
        Button print = Ui.withTip(Ui.button(t("action.print"), null, e -> print()), t("action.print") + " (Ctrl+P)");
        reportBox.getChildren().add(0, Ui.toolbar(pdf, print));
    }

    /** Conteúdo do relatório (também usado na impressão). */
    private List<Node> reportContent(ReportData d, boolean interactive) {
        EvaluationReport r = d.report();
        List<Node> out = new java.util.ArrayList<>();

        Label general = new Label(PdfReportWriter.pct(r.generalPercent()));
        general.getStyleClass().add("big-number");
        general.setAccessibleText(t("report.general.a11y", PdfReportWriter.pct(r.generalPercent()), r.level().label()));
        String verdict = r.meetsMinimum() ? t("report.meets", (int) AccessibilityLevel.MINIMUM_RECOMMENDED)
                : t("report.below", (int) AccessibilityLevel.MINIMUM_RECOMMENDED);
        VBox summary = Ui.card(Ui.heading(t("report.general"), "h3"),
                new HBox(16, general, Ui.levelBadge(r.level())), Ui.muted(verdict),
                CategoryBars.bar(r.generalPercent(), t("report.general")),
                Ui.muted(r.isComplete() ? t("report.complete") : t("report.incomplete")));
        summary.getStyleClass().add("card-accent");
        out.add(summary);

        GridPane info = new GridPane();
        info.setHgap(12);
        info.setVgap(4);
        info.addRow(0, strong(t("evaluation.world")), new Label(d.world().name() + " (" + d.world().platform() + ")"));
        info.addRow(1, strong(t("evaluation.approach")), new Label(d.approach() == null ? "—" : d.approach().name()));
        info.addRow(2, strong(t("evaluation.evaluator")), new Label(orDash(d.evaluation().evaluator())));
        info.addRow(3, strong(t("world.assets")), new Label(String.valueOf(d.assets().size())));
        info.addRow(4, strong(t("tests.participants")), new Label(String.valueOf(d.participants().size())));
        out.add(Ui.card(Ui.heading(t("report.mapping"), "h3"), info));

        for (ChecklistType type : ChecklistType.values()) {
            PhaseResult p = r.phase(type).orElse(null);
            VBox card = Ui.card();
            Label h = Ui.heading(type.phase().number() + ". " + type.phase().label(), "h3");
            if (p == null || !p.hasData()) {
                card.getChildren().addAll(h, Ui.muted(t("report.phase.noData")));
            } else {
                Label pct = new Label(PdfReportWriter.pct(p.percent()));
                pct.getStyleClass().add("label-strong");
                HBox head = new HBox(12, h, Ui.grow(), pct, Ui.levelBadge(p.level()));
                head.setAlignment(Pos.CENTER_LEFT);
                card.getChildren().addAll(head, new CategoryBars(p));
                if (type == ChecklistType.USER_TEST) {
                    card.getChildren().add(Ui.muted(t("report.respondents", p.respondents())));
                }
            }
            out.add(card);
        }

        VBox recs = Ui.card(Ui.heading(t("report.recommendations"), "h3"));
        if (r.recommendations().isEmpty()) {
            recs.getChildren().add(Ui.muted(t("report.recommendations.none")));
        } else {
            recs.getChildren().add(Ui.muted(t("report.recommendations.intro")));
            for (Recommendation rec : r.recommendations()) {
                Label l = new Label("[" + rec.priority().label() + "] " + rec.criterion().code() + " — " + rec.text()
                        + " (" + t("report.recommendations.avg", String.format(I18n.locale(), "%.1f", rec.lowestAverage())) + ")");
                l.setWrapText(true);
                recs.getChildren().add(l);
            }
        }
        out.add(recs);

        if (interactive) {
            FormField cf = new FormField(t("report.conclusions"), conclusions, false, t("report.conclusions.help"));
            fields.put("recommendations", cf);
            Button save = Ui.primary(t("action.save"), e -> save());
            Button complete = Ui.button(t("report.markComplete"), null, e -> {
                status.setValue(EvaluationStatus.COMPLETED);
                save();
                renderReport();
            });
            out.add(Ui.card(cf, Ui.toolbar(save, complete)));
        } else if (d.evaluation().recommendations() != null) {
            Label c = new Label(d.evaluation().recommendations());
            c.setWrapText(true);
            out.add(Ui.card(Ui.heading(t("report.conclusions"), "h3"), c));
        }
        return out;
    }

    private void exportPdf() {
        if (dirty) {
            save();
        }
        Path p = Ui.saveFile(nav.window(), ctx.preferences().get(), t("report.exportPdf"),
                "relatorio-" + Ui.safeFileName(evaluation.title()) + ".pdf", "PDF", ".pdf");
        if (p == null) {
            return;
        }
        long id = evaluation.id();
        Async.run(() -> {
            ctx.pdf().writeReport(service.reportData(id), p);
            return p;
        }, f -> nav.toast(t("report.exported", f.getFileName()), Toast.Kind.SUCCESS),
                e -> nav.toast(I18n.error(e), Toast.Kind.ERROR));
    }

    @Override
    public void print() {
        if (evaluation.id() == null) {
            nav.toast(t("editor.saveFirst"), Toast.Kind.INFO);
            return;
        }
        ReportData d = service.reportData(evaluation.id());
        VBox doc = new VBox(12);
        doc.getChildren().add(Ui.heading(AppInfo.NAME + " — " + t("editor.tab.report"), "h2"));
        doc.getChildren().add(Ui.heading(d.evaluation().title(), "h3"));
        doc.getChildren().addAll(reportContent(d, false));
        doc.setPadding(new Insets(16));
        try {
            if (Printing.print(nav.window(), doc, d.evaluation().title())) {
                nav.toast(t("print.sent"), Toast.Kind.SUCCESS);
            }
        } catch (IllegalStateException e) {
            nav.toast(t("print.noPrinter"), Toast.Kind.ERROR);
        }
    }

    // ------------------------------------------------------------------ ciclo de vida

    @Override
    public Node node() {
        return node;
    }

    @Override
    public String title() {
        return evaluation.id() == null ? t("evaluation.new") : evaluation.title();
    }

    @Override
    public void onShow() {
        refreshTab(tabs.getSelectionModel().getSelectedItem());
        if (evaluation.id() == null) {
            title.requestFocus();
        }
    }

    @Override
    public boolean onLeave() {
        if (!dirty) {
            return true;
        }
        int c = Dialogs.choose(nav.window(), t("editor.leave.title"), t("editor.leave.text"),
                t("action.save"), t("action.discard"), t("action.cancel"));
        if (c == 0) {
            save();
            return !dirty;
        }
        if (c == 1) {
            ctx.recovery().discardDraft(draftKey());
            dirty = false;
            return true;
        }
        return false;
    }

    /** Usado ao recuperar rascunhos na abertura do aplicativo. */
    public static EvaluationEditorView fromDraft(AppContext ctx, Navigator nav, RecoveryService.Draft d) {
        String key = d.key();
        Long id = key.endsWith("-new") ? null : Long.valueOf(key.substring(key.lastIndexOf('-') + 1));
        return new EvaluationEditorView(ctx, nav, id);
    }

    @Override
    public void createNew() {
        nav.openEvaluation(null);
    }
}
