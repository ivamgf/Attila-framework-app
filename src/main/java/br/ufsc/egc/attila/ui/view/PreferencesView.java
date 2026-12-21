package br.ufsc.egc.attila.ui.view;

import static br.ufsc.egc.attila.ui.I18n.t;

import br.ufsc.egc.attila.application.Preferences;
import br.ufsc.egc.attila.application.Preferences.Theme;
import br.ufsc.egc.attila.ui.AppContext;
import br.ufsc.egc.attila.ui.Navigator;
import br.ufsc.egc.attila.ui.Ui;
import br.ufsc.egc.attila.ui.View;
import br.ufsc.egc.attila.ui.component.Dialogs;
import br.ufsc.egc.attila.ui.component.Toast;
import java.nio.file.Path;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * Preferências locais (RF10/UC09): tema claro/escuro, idioma, tamanho da fonte, pasta padrão
 * de backup e exportação, backup automático e posição do menu. Mostra também onde ficam os
 * dados (RD02).
 */
public final class PreferencesView implements View {

    /** Idiomas com textos disponíveis (RNF10). */
    static final List<String> LANGUAGES = List.of("pt-BR", "en");

    private final AppContext ctx;
    private final Navigator nav;
    private final Node node;
    private final ComboBox<Theme> theme = new ComboBox<>();
    private final ComboBox<String> language = new ComboBox<>();
    private final ComboBox<Integer> fontSize = new ComboBox<>();
    private final TextField folder = new TextField();
    private final CheckBox autoBackup = new CheckBox(t("backup.auto"));
    private final CheckBox sidebarRight = new CheckBox(t("prefs.sidebarRight"));
    private final CheckBox showTutorial = new CheckBox(t("prefs.showTutorial"));
    private boolean loading;

    public PreferencesView(AppContext ctx, Navigator nav) {
        this.ctx = ctx;
        this.nav = nav;
        theme.getItems().setAll(Theme.values());
        theme.setConverter(converter(th -> t("theme." + th.name())));
        language.getItems().setAll(LANGUAGES);
        language.setConverter(converter(l -> t("language." + l)));
        fontSize.getItems().setAll(12, 13, 14, 16, 18, 20, 24, 28, 32);
        folder.setEditable(false);
        folder.setPromptText(t("prefs.folder.none"));
        HBox.setHgrow(folder, Priority.ALWAYS);
        Button choose = Ui.button(t("prefs.folder.choose"), null, e -> chooseFolder());
        Button clear = Ui.button(t("prefs.folder.clear"), "link", e -> {
            folder.clear();
            change(p -> p.setDefaultFolder(null));
        });

        GridPane g = new GridPane();
        g.setHgap(16);
        g.setVgap(12);
        row(g, 0, t("prefs.theme"), theme);
        row(g, 1, t("prefs.language"), language);
        row(g, 2, t("prefs.fontSize"), fontSize);
        row(g, 3, t("prefs.folder"), new HBox(8, folder, choose, clear));
        g.add(new VBox(8, autoBackup, sidebarRight, showTutorial), 1, 4);
        Label restart = Ui.muted(t("prefs.language.restart"));

        Button reset = Ui.button(t("prefs.reset"), "danger", e -> {
            if (Dialogs.confirm(nav.window(), t("prefs.reset"), t("prefs.reset.text"), t("prefs.reset"))) {
                ctx.preferences().reset();
                load();
                nav.toast(t("prefs.resetDone"), Toast.Kind.SUCCESS);
            }
        });

        VBox general = Ui.card(Ui.heading(t("prefs.general"), "h2"), g, restart, Ui.toolbar(reset));
        VBox data = Ui.card(Ui.heading(t("prefs.data"), "h2"), Ui.muted(t("prefs.data.text")),
                info(t("prefs.data.folder"), ctx.paths().dataDir().toString()),
                info(t("prefs.data.database"), ctx.paths().databaseFile().toString()),
                info(t("prefs.data.backups"), ctx.paths().backupsDir().toString()),
                info(t("prefs.data.logs"), ctx.paths().logsDir().toString()));
        node = Ui.scroll(Ui.page(t("nav.preferences"), t("prefs.subtitle"), general, data));

        theme.valueProperty().addListener((o, a, b) -> change(p -> p.setTheme(b)));
        language.valueProperty().addListener((o, a, b) -> change(p -> p.setLanguage(b)));
        fontSize.valueProperty().addListener((o, a, b) -> change(p -> p.setFontSize(b == null ? 14 : b)));
        autoBackup.selectedProperty().addListener((o, a, b) -> change(p -> p.setAutoBackupOnExit(b)));
        sidebarRight.selectedProperty().addListener((o, a, b) -> change(p -> p.setSidebarRight(b)));
        showTutorial.selectedProperty().addListener((o, a, b) -> change(p -> p.setTutorialSeen(!b)));
        load();
    }

    private static void row(GridPane g, int r, String label, Node control) {
        Label l = new Label(label);
        l.getStyleClass().add("field-label");
        Node target = control instanceof HBox h ? h.getChildren().get(0) : control;
        l.setLabelFor(target);
        target.setAccessibleText(label);
        g.add(l, 0, r);
        g.add(control, 1, r);
    }

    private static HBox info(String label, String value) {
        Label l = new Label(label + ":");
        l.getStyleClass().add("label-strong");
        TextField v = new TextField(value);
        v.setEditable(false);
        v.setAccessibleText(label + ": " + value);
        HBox.setHgrow(v, Priority.ALWAYS);
        HBox h = new HBox(8, l, v);
        h.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        return h;
    }

    private static <T> StringConverter<T> converter(java.util.function.Function<T, String> f) {
        return new StringConverter<>() {
            @Override
            public String toString(T o) {
                return o == null ? "" : f.apply(o);
            }

            @Override
            public T fromString(String s) {
                return null;
            }
        };
    }

    private void chooseFolder() {
        Path dir = Ui.chooseDir(nav.window(), ctx.preferences().get(), t("prefs.folder.choose"));
        if (dir != null) {
            folder.setText(dir.toString());
            change(p -> p.setDefaultFolder(dir.toString()));
        }
    }

    private void change(java.util.function.Consumer<Preferences> mutation) {
        if (loading) {
            return;
        }
        Preferences p = ctx.preferences().get();
        mutation.accept(p);
        ctx.preferences().update(p);
        nav.toast(t("prefs.saved"), Toast.Kind.SUCCESS);
    }

    private void load() {
        loading = true;
        try {
            Preferences p = ctx.preferences().get();
            theme.setValue(p.getTheme());
            language.setValue(LANGUAGES.contains(p.getLanguage()) ? p.getLanguage() : "pt-BR");
            int size = (int) Math.round(p.getFontSize());
            if (!fontSize.getItems().contains(size)) {
                fontSize.getItems().add(size);
                fontSize.getItems().sort(Integer::compare);
            }
            fontSize.setValue(size);
            folder.setText(p.getDefaultFolder() == null ? "" : p.getDefaultFolder());
            autoBackup.setSelected(p.isAutoBackupOnExit());
            sidebarRight.setSelected(p.isSidebarRight());
            showTutorial.setSelected(!p.isTutorialSeen());
        } finally {
            loading = false;
        }
    }

    @Override
    public Node node() {
        return node;
    }

    @Override
    public String title() {
        return t("nav.preferences");
    }

    @Override
    public void onShow() {
        load();
    }
}
