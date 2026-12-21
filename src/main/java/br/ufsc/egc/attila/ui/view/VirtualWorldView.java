package br.ufsc.egc.attila.ui.view;

import static br.ufsc.egc.attila.ui.I18n.t;

import br.ufsc.egc.attila.application.VirtualWorldService;
import br.ufsc.egc.attila.domain.exception.ReferencedRecordException;
import br.ufsc.egc.attila.domain.model.Asset;
import br.ufsc.egc.attila.domain.model.AssetType;
import br.ufsc.egc.attila.domain.model.VirtualWorld;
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
import javafx.beans.property.SimpleStringProperty;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Virtual worlds avaliados e o inventário de seus artefatos (fase 1 — Mapeamento:
 * especificação do Virtual World e taxonomia Attila Assets Metaverse).
 */
public final class VirtualWorldView implements View {

    private final AppContext ctx;
    private final Navigator nav;
    private final VirtualWorldService service;
    private final TextField search = new TextField();
    private final ListView<VirtualWorld> list = new ListView<>();
    private final VBox detail = new VBox(16);
    private final PauseTransition debounce = new PauseTransition(Duration.millis(250));
    private final Node node;

    // formulário
    private final TextField name = new TextField();
    private final TextField platform = new TextField();
    private final TextField url = new TextField();
    private final TextField context = new TextField();
    private final TextArea description = new TextArea();
    private final Map<String, FormField> fields = new LinkedHashMap<>();
    private final TableView<Asset> assets = new TableView<>();
    private VirtualWorld editing;

    public VirtualWorldView(AppContext ctx, Navigator nav) {
        this.ctx = ctx;
        this.nav = nav;
        this.service = ctx.worlds();

        search.setPromptText(t("world.search"));
        search.setAccessibleText(t("world.search"));
        search.getStyleClass().add("search-field");
        search.textProperty().addListener((o, a, b) -> debounce.playFromStart());
        debounce.setOnFinished(e -> reload(null));
        list.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(VirtualWorld w, boolean empty) {
                super.updateItem(w, empty);
                setText(empty || w == null ? null : w.name() + " — " + w.platform());
            }
        });
        list.setAccessibleText(t("nav.worlds"));
        list.setPlaceholder(new EmptyState(t("world.empty.title"), t("world.empty.text")));
        list.getSelectionModel().selectedItemProperty().addListener((o, a, w) -> {
            if (w != null) {
                edit(w);
            }
        });
        Button add = Ui.withTip(Ui.primary(t("world.new"), e -> createNew()), t("world.new") + " (Ctrl+N)");
        VBox left = new VBox(8, Ui.toolbar(add), search, list);
        left.getStyleClass().add("master-pane");
        VBox.setVgrow(list, Priority.ALWAYS);
        left.setMinWidth(240);

        description.setWrapText(true);
        description.setPrefRowCount(4);
        fields.put("name", new FormField(t("world.name"), name, true));
        fields.put("platform", new FormField(t("world.platform"), platform, true, t("world.platform.help")));
        fields.put("url", new FormField(t("world.url"), url, false, t("world.url.help")));
        fields.put("learningContext", new FormField(t("world.context"), context, false, t("world.context.help")));
        fields.put("description", new FormField(t("world.description"), description, false));
        buildAssetsTable();

        SplitPane split = new SplitPane(left, Ui.scroll(detail));
        split.setDividerPositions(0.3);
        split.getStyleClass().add("master-detail");
        VBox.setVgrow(split, Priority.ALWAYS);
        node = Ui.page(t("nav.worlds"), t("world.subtitle"), split);
        showEmptyDetail();
    }

    private void showEmptyDetail() {
        detail.getChildren().setAll(new EmptyState(t("world.select.title"), t("world.select.text"),
                Ui.primary(t("world.new"), e -> createNew())));
    }

    private void reload(Long select) {
        try {
            List<VirtualWorld> items = service.list(search.getText());
            list.getItems().setAll(items);
            if (select != null) {
                items.stream().filter(w -> w.id().equals(select)).findFirst()
                        .ifPresent(w -> list.getSelectionModel().select(w));
            }
        } catch (RuntimeException e) {
            nav.toast(I18n.error(e), Toast.Kind.ERROR);
        }
    }

    private void edit(VirtualWorld w) {
        editing = w;
        name.setText(orEmpty(w.name()));
        platform.setText(orEmpty(w.platform()));
        url.setText(orEmpty(w.url()));
        context.setText(orEmpty(w.learningContext()));
        description.setText(orEmpty(w.description()));
        fields.values().forEach(FormField::clearError);

        Button save = Ui.withTip(Ui.primary(t("action.save"), e -> save()), t("action.save") + " (Ctrl+S)");
        Button delete = Ui.button(t("action.delete"), "danger", e -> delete());
        delete.setDisable(w.id() == null);
        GridPane g = new GridPane();
        g.setHgap(16);
        g.setVgap(12);
        g.add(fields.get("name"), 0, 0);
        g.add(fields.get("platform"), 1, 0);
        g.add(fields.get("url"), 0, 1);
        g.add(fields.get("learningContext"), 1, 1);
        g.add(fields.get("description"), 0, 2, 2, 1);
        javafx.scene.layout.ColumnConstraints cc = new javafx.scene.layout.ColumnConstraints();
        cc.setPercentWidth(50);
        g.getColumnConstraints().setAll(cc, cc);
        detail.getChildren().setAll(Ui.card(Ui.heading(w.id() == null ? t("world.new") : w.name(), "h2"), g,
                Ui.muted(t("form.requiredLegend")), Ui.toolbar(save, delete)));
        if (w.id() != null) {
            reloadAssets();
            Button addAsset = Ui.button(t("asset.new"), null, e -> editAsset(null));
            Button editAsset = Ui.button(t("action.edit"), null, e -> editAsset(assets.getSelectionModel().getSelectedItem()));
            Button delAsset = Ui.button(t("action.delete"), "danger", e -> deleteAsset());
            editAsset.disableProperty().bind(assets.getSelectionModel().selectedItemProperty().isNull());
            delAsset.disableProperty().bind(assets.getSelectionModel().selectedItemProperty().isNull());
            detail.getChildren().add(Ui.card(Ui.heading(t("asset.title"), "h3"), Ui.muted(t("asset.intro")),
                    Ui.toolbar(addAsset, editAsset, delAsset), assets));
        }
        name.requestFocus();
    }

    private static String orEmpty(String s) {
        return s == null ? "" : s;
    }

    @Override
    public void save() {
        if (editing == null) {
            return;
        }
        VirtualWorld w = new VirtualWorld(editing.id(), editing.uuid(), name.getText(), platform.getText(),
                url.getText(), context.getText(), description.getText(), editing.createdAt(), editing.updatedAt());
        if (!FormField.apply(fields, Validators.validate(w).errors())) {
            nav.toast(t("error.validation"), Toast.Kind.ERROR);
            return;
        }
        try {
            VirtualWorld saved = service.save(w);
            nav.toast(t("world.saved", saved.name()), Toast.Kind.SUCCESS);
            reload(saved.id());
            edit(saved);
        } catch (ValidationException e) {
            FormField.apply(fields, e.errors());
        } catch (RuntimeException e) {
            nav.toast(I18n.error(e), Toast.Kind.ERROR);
        }
    }

    private void delete() {
        if (editing == null || editing.id() == null) {
            return;
        }
        if (!Dialogs.confirm(nav.window(), t("world.delete.title"), t("world.delete.text", editing.name()),
                t("action.delete"))) {
            return;
        }
        try {
            service.delete(editing.id());
            nav.toast(t("world.deleted", editing.name()), Toast.Kind.SUCCESS);
            editing = null;
            reload(null);
            showEmptyDetail();
        } catch (ReferencedRecordException e) {
            Dialogs.error(nav.window(), t("world.delete.title"), t("world.delete.referenced", e.references()));
        } catch (RuntimeException e) {
            nav.toast(I18n.error(e), Toast.Kind.ERROR);
        }
    }

    // ------------------------------------------------------------------ inventário de artefatos

    private void buildAssetsTable() {
        assets.getColumns().setAll(List.of(
                col(t("asset.name"), Asset::name),
                col(t("asset.type"), a -> a.type().label()),
                col(t("asset.altText"), a -> orEmpty(a.altText())),
                col(t("asset.color"), a -> orEmpty(a.color())),
                col(t("asset.lod"), a -> orEmpty(a.levelOfDetail()))));
        assets.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        assets.setPrefHeight(260);
        assets.setPlaceholder(Ui.muted(t("asset.empty")));
        assets.setAccessibleText(t("asset.title"));
        assets.setRowFactory(tv -> {
            var row = new javafx.scene.control.TableRow<Asset>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    editAsset(row.getItem());
                }
            });
            return row;
        });
    }

    private static TableColumn<Asset, String> col(String title, java.util.function.Function<Asset, String> f) {
        TableColumn<Asset, String> c = new TableColumn<>(title);
        c.setCellValueFactory(d -> new SimpleStringProperty(f.apply(d.getValue())));
        return c;
    }

    private void reloadAssets() {
        assets.getItems().setAll(service.assets(editing.id()));
    }

    private void editAsset(Asset a) {
        Asset base = a != null ? a : new Asset(null, editing.id(), null, AssetType.MODEL_3D, null, null, null, null, null, null);
        TextField aName = new TextField(orEmpty(base.name()));
        ComboBox<AssetType> type = new ComboBox<>();
        type.getItems().setAll(AssetType.values());
        type.setValue(base.type());
        TextArea alt = new TextArea(orEmpty(base.altText()));
        alt.setPrefRowCount(3);
        alt.setWrapText(true);
        TextField color = new TextField(orEmpty(base.color()));
        TextField lod = new TextField(orEmpty(base.levelOfDetail()));
        TextField dims = new TextField(orEmpty(base.dimensions()));
        TextField scale = new TextField(orEmpty(base.scale()));
        TextArea desc = new TextArea(orEmpty(base.description()));
        desc.setPrefRowCount(3);
        desc.setWrapText(true);
        Map<String, FormField> f = new LinkedHashMap<>();
        f.put("name", new FormField(t("asset.name"), aName, true));
        f.put("type", new FormField(t("asset.type"), type, true, t("asset.type.help")));
        f.put("altText", new FormField(t("asset.altText"), alt, false, t("asset.altText.help")));
        f.put("color", new FormField(t("asset.color"), color, false));
        f.put("levelOfDetail", new FormField(t("asset.lod"), lod, false, t("asset.lod.help")));
        f.put("dimensions", new FormField(t("asset.dimensions"), dims, false));
        f.put("scale", new FormField(t("asset.scale"), scale, false));
        f.put("description", new FormField(t("asset.description"), desc, false));

        javafx.scene.control.Dialog<Asset> dialog = new javafx.scene.control.Dialog<>();
        dialog.initOwner(nav.window());
        dialog.setTitle(a == null ? t("asset.new") : t("asset.edit"));
        dialog.setHeaderText(dialog.getTitle());
        dialog.getDialogPane().getStylesheets().setAll(nav.window().getScene().getStylesheets());
        dialog.getDialogPane().getStyleClass().addAll(nav.window().getScene().getRoot().getStyleClass());
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(8);
        g.add(f.get("name"), 0, 0);
        g.add(f.get("type"), 1, 0);
        g.add(f.get("altText"), 0, 1, 2, 1);
        g.add(f.get("color"), 0, 2);
        g.add(f.get("levelOfDetail"), 1, 2);
        g.add(f.get("dimensions"), 0, 3);
        g.add(f.get("scale"), 1, 3);
        g.add(f.get("description"), 0, 4, 2, 1);
        g.setPrefWidth(620);
        dialog.getDialogPane().setContent(g);
        javafx.scene.control.ButtonType ok = new javafx.scene.control.ButtonType(t("action.save"),
                javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(ok, new javafx.scene.control.ButtonType(t("action.cancel"),
                javafx.scene.control.ButtonBar.ButtonData.CANCEL_CLOSE));
        Button okButton = (Button) dialog.getDialogPane().lookupButton(ok);
        okButton.addEventFilter(javafx.event.ActionEvent.ACTION, ev -> {
            Asset candidate = new Asset(base.id(), editing.id(), aName.getText(), type.getValue(), alt.getText(),
                    color.getText(), lod.getText(), dims.getText(), scale.getText(), desc.getText());
            if (!FormField.apply(f, Validators.validate(candidate).errors())) {
                ev.consume();
                return;
            }
            try {
                service.saveAsset(candidate);
            } catch (RuntimeException ex) {
                f.get("name").setError(I18n.error(ex));
                ev.consume();
            }
        });
        javafx.application.Platform.runLater(aName::requestFocus);
        dialog.showAndWait().ifPresent(r -> { });
        reloadAssets();
    }

    private void deleteAsset() {
        Asset a = assets.getSelectionModel().getSelectedItem();
        if (a != null && Dialogs.confirm(nav.window(), t("asset.delete.title"), t("asset.delete.text", a.name()),
                t("action.delete"))) {
            try {
                service.deleteAsset(a.id());
                reloadAssets();
                nav.toast(t("asset.deleted", a.name()), Toast.Kind.SUCCESS);
            } catch (RuntimeException e) {
                nav.toast(I18n.error(e), Toast.Kind.ERROR);
            }
        }
    }

    // ------------------------------------------------------------------ View

    @Override
    public Node node() {
        return node;
    }

    @Override
    public String title() {
        return t("nav.worlds");
    }

    @Override
    public void onShow() {
        reload(editing == null ? null : editing.id());
    }

    @Override
    public void createNew() {
        list.getSelectionModel().clearSelection();
        edit(VirtualWorldService.blank());
    }

    @Override
    public void focusSearch() {
        search.requestFocus();
    }
}
