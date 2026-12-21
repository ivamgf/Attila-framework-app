package br.ufsc.egc.attila.ui.view;

import static br.ufsc.egc.attila.ui.I18n.t;

import br.ufsc.egc.attila.application.io.ImportItem;
import br.ufsc.egc.attila.application.io.ImportSummary;
import br.ufsc.egc.attila.domain.repository.EvaluationQuery;
import br.ufsc.egc.attila.domain.repository.EvaluationRow;
import br.ufsc.egc.attila.infrastructure.config.AppInfo;
import br.ufsc.egc.attila.ui.AppContext;
import br.ufsc.egc.attila.ui.Async;
import br.ufsc.egc.attila.ui.I18n;
import br.ufsc.egc.attila.ui.Navigator;
import br.ufsc.egc.attila.ui.Ui;
import br.ufsc.egc.attila.ui.View;
import br.ufsc.egc.attila.ui.component.Dialogs;
import br.ufsc.egc.attila.ui.component.Toast;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

/**
 * Importação e exportação de avaliações em CSV e JSON (RF05, RF06, UC05, RN04): prévia antes
 * de gravar, registros inválidos listados com o motivo e opção de substituir existentes.
 */
public final class ImportExportView implements View {

    private final AppContext ctx;
    private final Navigator nav;
    private final TableView<ImportItem> preview = new TableView<>();
    private final CheckBox replace = new CheckBox(t("import.replace"));
    private final Label previewInfo = new Label();
    private final Button confirm;
    private final ProgressIndicator busy = new ProgressIndicator();
    private final VBox result = new VBox(8);
    private final Node node;
    private Path file;

    public ImportExportView(AppContext ctx, Navigator nav) {
        this.ctx = ctx;
        this.nav = nav;

        Button exportCsv = Ui.button(t("export.csv"), null, e -> exportAll(".csv"));
        Button exportJson = Ui.button(t("export.json"), null, e -> exportAll(".json"));
        VBox exportCard = Ui.card(Ui.heading(t("export.title"), "h2"), Ui.muted(t("export.text")),
                Ui.toolbar(exportCsv, exportJson));

        Button choose = Ui.primary(t("import.choose"), e -> chooseFile());
        replace.setAccessibleHelp(t("import.replace.help"));
        replace.setTooltip(new javafx.scene.control.Tooltip(t("import.replace.help")));
        confirm = Ui.primary(t("import.confirm"), e -> apply());
        confirm.setDisable(true);
        Button cancel = Ui.button(t("action.cancel"), null, e -> clear());
        busy.setVisible(false);
        busy.setPrefSize(24, 24);
        buildPreview();
        previewInfo.setWrapText(true);
        VBox importCard = Ui.card(Ui.heading(t("import.title"), "h2"), Ui.muted(t("import.text")),
                Ui.toolbar(choose, busy), previewInfo, preview, replace, Ui.toolbar(confirm, cancel), result);

        node = Ui.scroll(Ui.page(t("nav.importExport"), t("importExport.subtitle"), importCard, exportCard));
    }

    private void buildPreview() {
        TableColumn<ImportItem, String> pos = col(t("import.col.position"), i -> String.valueOf(i.position()));
        pos.setPrefWidth(70);
        TableColumn<ImportItem, String> title = col(t("evaluation.title"), i -> i.title() == null ? "" : i.title());
        title.setPrefWidth(260);
        TableColumn<ImportItem, String> action = col(t("import.col.action"), i -> t("import.action." + i.action().name()));
        TableColumn<ImportItem, String> issues = col(t("import.col.issues"), i -> i.issues().stream()
                .map(x -> t(x.messageKey()) + (x.detail() == null ? "" : " (" + x.detail() + ")"))
                .collect(Collectors.joining("; ")));
        issues.setPrefWidth(360);
        preview.getColumns().setAll(List.of(pos, title, action, issues));
        preview.setPlaceholder(Ui.muted(t("import.noFile")));
        preview.setPrefHeight(280);
        preview.setAccessibleText(t("import.preview"));
    }

    private static TableColumn<ImportItem, String> col(String title, java.util.function.Function<ImportItem, String> f) {
        TableColumn<ImportItem, String> c = new TableColumn<>(title);
        c.setCellValueFactory(d -> new SimpleStringProperty(f.apply(d.getValue())));
        return c;
    }

    private void chooseFile() {
        Path p = Ui.openFile(nav.window(), ctx.preferences().get(), t("import.choose"),
                new FileChooser.ExtensionFilter(t("import.filter"), "*.csv", "*.json"),
                new FileChooser.ExtensionFilter("CSV", "*.csv"), new FileChooser.ExtensionFilter("JSON", "*.json"));
        if (p == null) {
            return;
        }
        file = p;
        result.getChildren().clear();
        busy.setVisible(true);
        Async.run(() -> ctx.importExport().preview(p), items -> {
            busy.setVisible(false);
            preview.getItems().setAll(items);
            long valid = items.stream().filter(ImportItem::valid).count();
            long existing = items.stream().filter(i -> i.action() == ImportItem.Action.EXISTING).count();
            previewInfo.setText(t("import.summary.preview", p.getFileName(), items.size(), valid, items.size() - valid, existing));
            confirm.setDisable(valid == 0);
            nav.toast(previewInfo.getText(), Toast.Kind.INFO);
        }, e -> {
            busy.setVisible(false);
            clear();
            Dialogs.error(nav.window(), t("import.title"), I18n.error(e));
        });
    }

    private void apply() {
        List<ImportItem> items = List.copyOf(preview.getItems());
        boolean rep = replace.isSelected();
        busy.setVisible(true);
        confirm.setDisable(true);
        Async.run(() -> ctx.importExport().apply(items, rep), this::showSummary, e -> {
            busy.setVisible(false);
            Dialogs.error(nav.window(), t("import.title"), I18n.error(e));
        });
    }

    private void showSummary(ImportSummary s) {
        busy.setVisible(false);
        preview.getItems().clear();
        previewInfo.setText("");
        String msg = t("import.summary.done", s.inserted(), s.updated(), s.ignored(), s.invalid().size());
        Label l = new Label(msg);
        l.setWrapText(true);
        result.getChildren().setAll(l);
        result.getStyleClass().setAll("alert-box", s.invalid().isEmpty() ? "success" : "danger");
        for (ImportItem i : s.invalid()) {
            Label x = new Label(t("import.invalidLine", i.position(), i.issues().stream()
                    .map(is -> t(is.messageKey())).collect(Collectors.joining("; "))));
            x.setWrapText(true);
            result.getChildren().add(x);
        }
        ctx.undo().clear();
        nav.toast(msg, Toast.Kind.SUCCESS);
    }

    private void clear() {
        file = null;
        preview.getItems().clear();
        previewInfo.setText("");
        confirm.setDisable(true);
    }

    private void exportAll(String ext) {
        Path p = Ui.saveFile(nav.window(), ctx.preferences().get(), t("export.title"), "attila-avaliacoes" + ext,
                ext.substring(1).toUpperCase(), ext);
        if (p == null) {
            return;
        }
        Async.run(() -> {
            List<EvaluationRow> rows = ctx.evaluations().search(EvaluationQuery.all());
            return ext.equals(".csv") ? ctx.importExport().exportCsv(rows, p)
                    : ctx.importExport().exportJson(rows.stream().map(EvaluationRow::id).toList(), p, AppInfo.VERSION);
        }, n -> nav.toast(t("export.done", n, p.getFileName()), Toast.Kind.SUCCESS),
                e -> nav.toast(I18n.error(e), Toast.Kind.ERROR));
    }

    @Override
    public Node node() {
        return node;
    }

    @Override
    public String title() {
        return t("nav.importExport");
    }

    boolean hasFile() {
        return file != null;
    }
}
