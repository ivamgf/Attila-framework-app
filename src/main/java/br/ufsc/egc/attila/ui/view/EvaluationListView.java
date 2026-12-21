package br.ufsc.egc.attila.ui.view;

import static br.ufsc.egc.attila.ui.I18n.t;

import br.ufsc.egc.attila.domain.model.EvaluationStatus;
import br.ufsc.egc.attila.domain.model.VirtualWorld;
import br.ufsc.egc.attila.domain.repository.EvaluationQuery;
import br.ufsc.egc.attila.domain.repository.EvaluationRow;
import br.ufsc.egc.attila.infrastructure.config.AppInfo;
import br.ufsc.egc.attila.ui.AppContext;
import br.ufsc.egc.attila.ui.Async;
import br.ufsc.egc.attila.ui.I18n;
import br.ufsc.egc.attila.ui.Navigator;
import br.ufsc.egc.attila.ui.Printing;
import br.ufsc.egc.attila.ui.Ui;
import br.ufsc.egc.attila.ui.View;
import br.ufsc.egc.attila.ui.component.Dialogs;
import br.ufsc.egc.attila.ui.component.EmptyState;
import br.ufsc.egc.attila.ui.component.Toast;
import java.nio.file.Path;
import java.util.List;
import javafx.animation.PauseTransition;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import javafx.util.StringConverter;

/** Lista de avaliações com busca, filtros e ordenação (RF02, RF03, UC02, UC03). */
public final class EvaluationListView implements View {

    private final AppContext ctx;
    private final Navigator nav;
    private final TextField search = new TextField();
    private final ComboBox<EvaluationStatus> status = new ComboBox<>();
    private final ComboBox<VirtualWorld> world = new ComboBox<>();
    private final ComboBox<EvaluationQuery.SortField> sort = new ComboBox<>();
    private final ComboBox<Boolean> direction = new ComboBox<>();
    private final TableView<EvaluationRow> table = new TableView<>();
    private final Label resultCount = new Label();
    private final PauseTransition debounce = new PauseTransition(Duration.millis(300));
    private final VBox body;
    private final Node node;
    private List<EvaluationRow> rows = List.of();
    private boolean loading;

    public EvaluationListView(AppContext ctx, Navigator nav) {
        this.ctx = ctx;
        this.nav = nav;

        search.setPromptText(t("list.search.prompt"));
        search.getStyleClass().add("search-field");
        search.setAccessibleText(t("list.search"));
        search.textProperty().addListener((o, a, b) -> debounce.playFromStart());
        debounce.setOnFinished(e -> reload());

        status.getItems().add(null);
        status.getItems().addAll(EvaluationStatus.values());
        status.setConverter(nullable(EvaluationStatus::label, t("list.filter.allStatus")));
        status.setAccessibleText(t("list.filter.status"));
        status.valueProperty().addListener((o, a, b) -> reload());

        world.setConverter(nullable(VirtualWorld::name, t("list.filter.allWorlds")));
        world.setAccessibleText(t("list.filter.world"));
        world.valueProperty().addListener((o, a, b) -> reload());

        sort.getItems().addAll(EvaluationQuery.SortField.values());
        sort.setConverter(nullable(f -> t("sort." + f.name()), ""));
        sort.setValue(EvaluationQuery.SortField.UPDATED_AT);
        sort.setAccessibleText(t("list.sort"));
        sort.valueProperty().addListener((o, a, b) -> reload());
        direction.getItems().addAll(false, true);
        direction.setConverter(nullable(b -> t(b ? "sort.asc" : "sort.desc"), ""));
        direction.setValue(false);
        direction.setAccessibleText(t("list.sortDirection"));
        direction.valueProperty().addListener((o, a, b) -> reload());

        Button clear = Ui.button(t("list.clearFilters"), "link", e -> clearFilters());

        GridPane filters = new GridPane();
        filters.setHgap(12);
        filters.setVgap(4);
        // pesquisa em linha própria (largura total); filtros e ordenação na linha de baixo
        filters.add(label(t("list.search"), search), 0, 0, 6, 1);
        filters.add(search, 0, 1, 6, 1);
        filters.addRow(2, label(t("list.filter.status"), status), label(t("list.filter.world"), world),
                label(t("list.sort"), sort), label(t("list.sortDirection"), direction));
        filters.addRow(3, status, world, sort, direction, clear);
        GridPane.setHgrow(search, Priority.ALWAYS);
        search.setMaxWidth(Double.MAX_VALUE);
        filters.setVgap(6);
        // as listas mostram o texto inteiro (sem "..."); a pesquisa ocupa o espaço que sobra
        for (javafx.scene.control.Control c : new javafx.scene.control.Control[] {status, world, sort, direction, clear}) {
            c.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        }

        buildTable();

        Button newButton = Ui.withTip(Ui.primary(t("evaluation.new"), e -> createNew()), t("evaluation.new") + " (Ctrl+N)");
        Button open = Ui.button(t("action.open"), null, e -> openSelected());
        Button delete = Ui.button(t("action.delete"), "danger", e -> deleteSelected());
        open.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        delete.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        MenuButton export = new MenuButton(t("list.export"));
        MenuItem csv = new MenuItem(t("list.export.csv"));
        csv.setOnAction(e -> exportCsv());
        MenuItem json = new MenuItem(t("list.export.json"));
        json.setOnAction(e -> exportJson());
        MenuItem pdf = new MenuItem(t("list.export.pdf"));
        pdf.setOnAction(e -> exportPdf());
        export.getItems().addAll(csv, json, pdf);
        export.setAccessibleText(t("list.export"));
        Button print = Ui.withTip(Ui.button(t("action.print"), null, e -> print()), t("action.print") + " (Ctrl+P)");

        resultCount.getStyleClass().add("muted");
        body = Ui.page(t("nav.evaluations"), t("list.subtitle"),
                Ui.toolbar(newButton, open, delete, Ui.grow(), export, print),
                Ui.card(filters), resultCount, table);
        VBox.setVgrow(table, Priority.ALWAYS);
        node = body;
    }

    private static Label label(String text, Node target) {
        Label l = new Label(text);
        l.getStyleClass().add("field-label");
        l.setLabelFor(target);
        return l;
    }

    private static <T> StringConverter<T> nullable(java.util.function.Function<T, String> f, String nullText) {
        return new StringConverter<>() {
            @Override
            public String toString(T v) {
                return v == null ? nullText : f.apply(v);
            }

            @Override
            public T fromString(String s) {
                return null;
            }
        };
    }

    private void buildTable() {
        TableColumn<EvaluationRow, String> title = col(t("evaluation.title"), r -> r.title());
        title.setPrefWidth(260);
        TableColumn<EvaluationRow, String> w = col(t("evaluation.world"), EvaluationRow::virtualWorldName);
        w.setPrefWidth(180);
        TableColumn<EvaluationRow, String> a = col(t("evaluation.approach"), r -> r.approachName() == null ? "—" : r.approachName());
        a.setPrefWidth(180);
        TableColumn<EvaluationRow, String> ev = col(t("evaluation.evaluator"), r -> r.evaluator() == null ? "" : r.evaluator());
        ev.setPrefWidth(140);
        TableColumn<EvaluationRow, String> st = col(t("evaluation.status"), r -> r.status().label());
        st.setCellFactory(c -> new javafx.scene.control.TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                EvaluationRow r = empty ? null : getTableRow().getItem();
                setText(null);
                setGraphic(r == null ? null : Ui.statusBadge(r.status()));
                setAccessibleText(item);
            }
        });
        st.setPrefWidth(130);
        st.setMinWidth(120);
        TableColumn<EvaluationRow, String> up = col(t("evaluation.updatedAt"), r -> Ui.format(r.updatedAt()));
        up.setPrefWidth(150);
        table.getColumns().setAll(List.of(title, w, a, ev, st, up));
        // a ordenação é feita no banco (seletor acima) para funcionar com grandes volumes
        table.getColumns().forEach(c -> c.setSortable(false));
        table.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setAccessibleText(t("list.table"));
        table.setPlaceholder(new EmptyState(t("list.empty.title"), t("list.empty.text"),
                Ui.primary(t("evaluation.new"), e -> createNew())));
        table.setRowFactory(tv -> {
            TableRow<EvaluationRow> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    nav.openEvaluation(row.getItem().id());
                }
            });
            return row;
        });
        table.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                openSelected();
            } else if (e.getCode() == KeyCode.DELETE) {
                deleteSelected();
            }
        });
    }

    private static TableColumn<EvaluationRow, String> col(String title, java.util.function.Function<EvaluationRow, String> f) {
        TableColumn<EvaluationRow, String> c = new TableColumn<>(title);
        c.setCellValueFactory(d -> new SimpleStringProperty(f.apply(d.getValue())));
        return c;
    }

    @Override
    public Node node() {
        return node;
    }

    @Override
    public String title() {
        return t("nav.evaluations");
    }

    @Override
    public void onShow() {
        VirtualWorld selected = world.getValue();
        Async.run(() -> ctx.worlds().list(null), list -> {
            world.getItems().setAll((VirtualWorld) null);
            world.getItems().addAll(list);
            if (selected != null) {
                list.stream().filter(v -> v.id().equals(selected.id())).findFirst().ifPresent(world::setValue);
            }
            reload();
        }, e -> nav.toast(I18n.error(e), Toast.Kind.ERROR));
    }

    private EvaluationQuery query() {
        VirtualWorld w = world.getValue();
        return new EvaluationQuery(search.getText(), status.getValue(), w == null ? null : w.id(),
                sort.getValue(), Boolean.TRUE.equals(direction.getValue()));
    }

    private void reload() {
        if (loading) {
            debounce.playFromStart();
            return;
        }
        loading = true;
        EvaluationQuery q = query();
        Long keep = table.getSelectionModel().getSelectedItem() == null ? null : table.getSelectionModel().getSelectedItem().id();
        Async.run(() -> ctx.evaluations().search(q), list -> {
            loading = false;
            rows = list;
            table.setItems(FXCollections.observableArrayList(list));
            resultCount.setText(t("list.count", list.size()));
            if (keep != null) {
                list.stream().filter(r -> r.id() == keep).findFirst().ifPresent(r -> table.getSelectionModel().select(r));
            }
        }, e -> {
            loading = false;
            nav.toast(I18n.error(e), Toast.Kind.ERROR);
        });
    }

    private void clearFilters() {
        search.clear();
        status.setValue(null);
        world.setValue(null);
        sort.setValue(EvaluationQuery.SortField.UPDATED_AT);
        direction.setValue(false);
        reload();
        search.requestFocus();
    }

    private void openSelected() {
        EvaluationRow r = table.getSelectionModel().getSelectedItem();
        if (r != null) {
            nav.openEvaluation(r.id());
        }
    }

    private void deleteSelected() {
        EvaluationRow r = table.getSelectionModel().getSelectedItem();
        if (r == null) {
            return;
        }
        if (!Dialogs.confirm(nav.window(), t("evaluation.delete.title"), t("evaluation.delete.text", r.title()),
                t("action.delete"))) {
            return;
        }
        Async.run(() -> {
            ctx.evaluations().delete(r.id());
            return null;
        }, v -> {
            nav.toast(t("evaluation.deleted", r.title()), Toast.Kind.SUCCESS);
            reload();
        }, e -> nav.toast(I18n.error(e), Toast.Kind.ERROR));
    }

    @Override
    public void createNew() {
        nav.openEvaluation(null);
    }

    @Override
    public void focusSearch() {
        search.requestFocus();
        search.selectAll();
    }

    // ------------------------------------------------------------------ exportação e impressão

    private void exportCsv() {
        Path p = Ui.saveFile(nav.window(), ctx.preferences().get(), t("list.export.csv"), "avaliacoes.csv", "CSV", ".csv");
        if (p != null) {
            List<EvaluationRow> data = rows;
            Async.run(() -> ctx.importExport().exportCsv(data, p),
                    n -> nav.toast(t("export.done", n, p.getFileName()), Toast.Kind.SUCCESS),
                    e -> nav.toast(I18n.error(e), Toast.Kind.ERROR));
        }
    }

    private void exportJson() {
        Path p = Ui.saveFile(nav.window(), ctx.preferences().get(), t("list.export.json"), "avaliacoes.json", "JSON", ".json");
        if (p != null) {
            List<Long> ids = rows.stream().map(EvaluationRow::id).toList();
            Async.run(() -> ctx.importExport().exportJson(ids, p, AppInfo.VERSION),
                    n -> nav.toast(t("export.done", n, p.getFileName()), Toast.Kind.SUCCESS),
                    e -> nav.toast(I18n.error(e), Toast.Kind.ERROR));
        }
    }

    private void exportPdf() {
        Path p = Ui.saveFile(nav.window(), ctx.preferences().get(), t("list.export.pdf"), "avaliacoes.pdf", "PDF", ".pdf");
        if (p != null) {
            List<EvaluationRow> data = rows;
            Async.run(() -> {
                ctx.pdf().writeList(data, p);
                return data.size();
            }, n -> nav.toast(t("export.done", n, p.getFileName()), Toast.Kind.SUCCESS),
                    e -> nav.toast(I18n.error(e), Toast.Kind.ERROR));
        }
    }

    @Override
    public void print() {
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(4);
        g.addRow(0, bold(t("evaluation.title")), bold(t("evaluation.world")), bold(t("evaluation.approach")),
                bold(t("evaluation.status")), bold(t("evaluation.updatedAt")));
        int i = 1;
        for (EvaluationRow r : rows) {
            g.addRow(i++, new Label(r.title()), new Label(r.virtualWorldName()),
                    new Label(r.approachName() == null ? "—" : r.approachName()), new Label(r.status().label()),
                    new Label(Ui.format(r.updatedAt())));
        }
        VBox doc = new VBox(12, Ui.heading(AppInfo.NAME + " — " + t("nav.evaluations"), "h2"),
                Ui.muted(t("list.count", rows.size())), g);
        doc.setPadding(new javafx.geometry.Insets(16));
        try {
            if (Printing.print(nav.window(), doc, t("nav.evaluations"))) {
                nav.toast(t("print.sent"), Toast.Kind.SUCCESS);
            }
        } catch (IllegalStateException e) {
            nav.toast(t("print.noPrinter"), Toast.Kind.ERROR);
        }
    }

    private static Label bold(String s) {
        Label l = new Label(s);
        l.getStyleClass().add("label-strong");
        return l;
    }
}
