package br.ufsc.egc.attila.ui;

import static br.ufsc.egc.attila.ui.I18n.t;

import br.ufsc.egc.attila.application.Preferences;
import br.ufsc.egc.attila.infrastructure.config.AppInfo;
import br.ufsc.egc.attila.ui.component.Toast;
import br.ufsc.egc.attila.ui.view.AccessibilityView;
import br.ufsc.egc.attila.ui.view.ApproachView;
import br.ufsc.egc.attila.ui.view.BackupView;
import br.ufsc.egc.attila.ui.view.EvaluationEditorView;
import br.ufsc.egc.attila.ui.view.EvaluationListView;
import br.ufsc.egc.attila.ui.view.HelpView;
import br.ufsc.egc.attila.ui.view.HomeView;
import br.ufsc.egc.attila.ui.view.ImportExportView;
import br.ufsc.egc.attila.ui.view.PreferencesView;
import br.ufsc.egc.attila.ui.view.VirtualWorldView;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import javafx.geometry.Pos;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * Janela principal: cabeçalho com a marca, navegação lateral, área de conteúdo e barra de
 * status. Concentra os atalhos de teclado globais (RNF09).
 */
public final class MainWindow implements Navigator {

    private final AppContext ctx;
    private final Stage stage;
    private final BorderPane frame = new BorderPane();
    private final StackPane root = new StackPane(frame);
    private final StackPane content = new StackPane();
    private final VBox sidebar = new VBox();
    private final ToggleGroup navGroup = new ToggleGroup();
    private final Map<Section, ToggleButton> navButtons = new EnumMap<>(Section.class);
    private final Map<Section, View> views = new EnumMap<>(Section.class);
    private final Label statusLeft = new Label();
    private final Label statusRight = new Label();
    private final Label liveRegion = new Label();
    private final Button undoButton = new Button();
    private final Button redoButton = new Button();
    private final Toast toast;
    private final Scene scene;
    private View current;
    private Section currentSection;

    public MainWindow(AppContext ctx, Stage stage) {
        this.ctx = ctx;
        this.stage = stage;
        frame.setTop(header());
        buildSidebar();
        content.getStyleClass().add("content");
        frame.setCenter(content);
        frame.setBottom(statusBar());
        toast = new Toast(root);
        liveRegion.setManaged(false);
        liveRegion.setVisible(false);
        root.getChildren().add(liveRegion);
        scene = new Scene(root, 1200, 780);
        applyPreferences(ctx.preferences().get());
        ctx.preferences().addListener(p -> Async.fx(() -> applyPreferences(p)));
        ctx.undo().setOnChange(() -> Async.fx(this::updateUndo));
        updateUndo();
        installShortcuts();
        stage.setScene(scene);
        stage.setTitle(AppInfo.NAME);
        refreshStatus();
    }

    public Scene scene() {
        return scene;
    }

    // ------------------------------------------------------------------ estrutura

    /** Cabeçalho escuro com a marca do design system: pássaro + "ATTILA" entre barras laranja. */
    private HBox header() {
        ImageView bird = new ImageView();
        var url = MainWindow.class.getResource("/br/ufsc/egc/attila/icons/attila-128.png");
        if (url != null) {
            bird.setImage(new Image(url.toExternalForm(), 38, 38, true, true));
        }
        bird.setAccessibleText(AppInfo.NAME);
        Region barTop = new Region();
        barTop.getStyleClass().add("brand-bar");
        Label logo = new Label("ATTILA");
        logo.getStyleClass().add("brand-logo");
        Region barBottom = new Region();
        barBottom.getStyleClass().addAll("brand-bar", "brand-bar-short");
        VBox wordmark = new VBox(2, barTop, logo, barBottom);
        wordmark.setFillWidth(false);
        Label sub = new Label(t("app.subtitle"));
        sub.getStyleClass().add("brand-sub");
        StackPane mark = new StackPane(bird);
        mark.getStyleClass().add("brand-mark");
        HBox brand = new HBox(12, mark, wordmark, sub);
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setAccessibleText(AppInfo.NAME);
        // a barra curta acompanha a largura do logotipo, como na marca
        barTop.prefWidthProperty().bind(logo.widthProperty());
        barBottom.prefWidthProperty().bind(logo.widthProperty().multiply(0.6));

        undoButton.setText(t("action.undo"));
        undoButton.setTooltip(new Tooltip(t("action.undo") + " (Ctrl+Z)"));
        undoButton.setOnAction(e -> undo());
        redoButton.setText(t("action.redo"));
        redoButton.setTooltip(new Tooltip(t("action.redo") + " (Ctrl+Y)"));
        redoButton.setOnAction(e -> redo());

        Button a11y = Ui.withTip(Ui.button(t("nav.accessibility"), null, e -> show(Section.ACCESSIBILITY)),
                t("a11y.tooltip"));
        Button help = Ui.withTip(Ui.button(t("nav.help"), null, e -> show(Section.HELP)), t("nav.help") + " (F1)");
        for (Button b : new Button[] {undoButton, redoButton, a11y, help}) {
            b.getStyleClass().add("header-button");
        }

        HBox h = new HBox(8, brand, Ui.grow(), undoButton, redoButton, a11y, help);
        h.getStyleClass().add("app-header");
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private void buildSidebar() {
        sidebar.getStyleClass().add("sidebar");
        // o menu mantém a largura; o conteúdo é que se ajusta ao espaço restante
        sidebar.setMinWidth(Region.USE_PREF_SIZE);
        sidebar.setAccessibleText(t("nav.label"));
        addNav(Section.HOME, "nav.home", "1");
        addNav(Section.EVALUATIONS, "nav.evaluations", "2");
        addNav(Section.WORLDS, "nav.worlds", "3");
        addNav(Section.APPROACHES, "nav.approaches", "4");
        Label data = new Label(t("nav.section.data"));
        data.getStyleClass().add("nav-section");
        sidebar.getChildren().add(data);
        addNav(Section.IMPORT_EXPORT, "nav.importExport", "5");
        addNav(Section.BACKUP, "nav.backup", "6");
        Label settings = new Label(t("nav.section.settings"));
        settings.getStyleClass().add("nav-section");
        sidebar.getChildren().add(settings);
        addNav(Section.ACCESSIBILITY, "nav.accessibility", "7");
        addNav(Section.PREFERENCES, "nav.preferences", "8");
        addNav(Section.HELP, "nav.help", "9");
    }

    private void addNav(Section s, String key, String shortcut) {
        ToggleButton b = new ToggleButton(t(key));
        b.getStyleClass().add("nav-button");
        b.setToggleGroup(navGroup);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setTooltip(new Tooltip(t(key) + " (Alt+" + shortcut + ")"));
        b.setOnAction(e -> {
            // um botão de navegação nunca fica desmarcado
            b.setSelected(true);
            show(s);
        });
        navButtons.put(s, b);
        sidebar.getChildren().add(b);
    }

    private HBox statusBar() {
        HBox h = new HBox(statusLeft, Ui.grow(), statusRight);
        h.getStyleClass().add("status-bar");
        return h;
    }

    // ------------------------------------------------------------------ navegação

    @Override
    public void show(Section section) {
        View v = views.computeIfAbsent(section, this::create);
        if (current == v) {
            v.onShow();
            return;
        }
        if (!display(v)) {
            ToggleButton prev = currentSection == null ? null : navButtons.get(currentSection);
            if (prev != null) {
                prev.setSelected(true);
            }
            return;
        }
        currentSection = section;
        navButtons.get(section).setSelected(true);
    }

    @Override
    public void open(View view) {
        display(view);
    }

    @Override
    public void openEvaluation(Long evaluationId) {
        if (currentSection != Section.EVALUATIONS) {
            currentSection = Section.EVALUATIONS;
            navButtons.get(Section.EVALUATIONS).setSelected(true);
        }
        open(new EvaluationEditorView(ctx, this, evaluationId));
    }

    private boolean display(View v) {
        if (current != null && current != v && !current.onLeave()) {
            return false;
        }
        current = v;
        content.getChildren().setAll(v.node());
        v.onShow();
        stage.setTitle(v.title() + " — " + AppInfo.NAME);
        announce(v.title());
        return true;
    }

    private View create(Section s) {
        Supplier<View> f = switch (s) {
            case HOME -> () -> new HomeView(ctx, this);
            case EVALUATIONS -> () -> new EvaluationListView(ctx, this);
            case WORLDS -> () -> new VirtualWorldView(ctx, this);
            case APPROACHES -> () -> new ApproachView(ctx, this);
            case IMPORT_EXPORT -> () -> new ImportExportView(ctx, this);
            case BACKUP -> () -> new BackupView(ctx, this);
            case ACCESSIBILITY -> () -> new AccessibilityView(ctx, this);
            case PREFERENCES -> () -> new PreferencesView(ctx, this);
            case HELP -> () -> new HelpView(ctx, this);
        };
        return f.get();
    }

    /** Anuncia uma mensagem para leitores de tela. */
    public void announce(String message) {
        liveRegion.setText(message);
        liveRegion.notifyAccessibleAttributeChanged(AccessibleAttribute.TEXT);
    }

    @Override
    public void toast(String message, Toast.Kind kind) {
        Async.fx(() -> {
            toast.show(message, kind);
            announce(message);
        });
    }

    @Override
    public Window window() {
        return stage;
    }

    @Override
    public void refreshStatus() {
        statusLeft.setText(t("status.database", ctx.paths().databaseFile().toString(), ctx.dataStore().schemaVersion()));
        statusRight.setText(AppInfo.NAME + " " + AppInfo.VERSION + " · " + t("status.offline"));
    }

    // ------------------------------------------------------------------ preferências e atalhos

    private void applyPreferences(Preferences p) {
        I18n.setLanguage(p.getLanguage());
        ThemeManager.apply(scene, p);
        frame.setLeft(p.isSidebarRight() ? null : sidebar);
        frame.setRight(p.isSidebarRight() ? sidebar : null);
    }

    private void updateUndo() {
        undoButton.setDisable(!ctx.undo().canUndo());
        redoButton.setDisable(!ctx.undo().canRedo());
    }

    private void undo() {
        try {
            ctx.undo().undo().ifPresent(d -> {
                toast(t("undo.done", d), Toast.Kind.INFO);
                if (current != null) {
                    current.onShow();
                }
            });
        } catch (RuntimeException e) {
            toast(I18n.error(e), Toast.Kind.ERROR);
        }
    }

    private void redo() {
        try {
            ctx.undo().redo().ifPresent(d -> {
                toast(t("redo.done", d), Toast.Kind.INFO);
                if (current != null) {
                    current.onShow();
                }
            });
        } catch (RuntimeException e) {
            toast(I18n.error(e), Toast.Kind.ERROR);
        }
    }

    private void installShortcuts() {
        var acc = scene.getAccelerators();
        acc.put(new KeyCodeCombination(KeyCode.Z, KeyCombination.SHORTCUT_DOWN), this::undoUnlessText);
        acc.put(new KeyCodeCombination(KeyCode.Y, KeyCombination.SHORTCUT_DOWN), this::redoUnlessText);
        acc.put(new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN), () -> current.save());
        acc.put(new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN), () -> current.createNew());
        acc.put(new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN), () -> current.focusSearch());
        acc.put(new KeyCodeCombination(KeyCode.P, KeyCombination.SHORTCUT_DOWN), () -> current.print());
        acc.put(new KeyCodeCombination(KeyCode.F1), () -> show(Section.HELP));
        acc.put(new KeyCodeCombination(KeyCode.EQUALS, KeyCombination.SHORTCUT_DOWN), () -> zoom(0.1));
        acc.put(new KeyCodeCombination(KeyCode.ADD, KeyCombination.SHORTCUT_DOWN), () -> zoom(0.1));
        acc.put(new KeyCodeCombination(KeyCode.PLUS, KeyCombination.SHORTCUT_DOWN), () -> zoom(0.1));
        acc.put(new KeyCodeCombination(KeyCode.MINUS, KeyCombination.SHORTCUT_DOWN), () -> zoom(-0.1));
        acc.put(new KeyCodeCombination(KeyCode.SUBTRACT, KeyCombination.SHORTCUT_DOWN), () -> zoom(-0.1));
        acc.put(new KeyCodeCombination(KeyCode.DIGIT0, KeyCombination.SHORTCUT_DOWN), () -> zoom(0));
        acc.put(new KeyCodeCombination(KeyCode.I, KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN), () -> {
            Preferences p = ctx.preferences().get();
            p.setInvertColors(!p.isInvertColors());
            ctx.preferences().update(p);
            toast(t(p.isInvertColors() ? "a11y.invert.on" : "a11y.invert.off"), Toast.Kind.INFO);
        });
        Section[] order = {Section.HOME, Section.EVALUATIONS, Section.WORLDS, Section.APPROACHES,
            Section.IMPORT_EXPORT, Section.BACKUP, Section.ACCESSIBILITY, Section.PREFERENCES, Section.HELP};
        KeyCode[] digits = {KeyCode.DIGIT1, KeyCode.DIGIT2, KeyCode.DIGIT3, KeyCode.DIGIT4, KeyCode.DIGIT5,
            KeyCode.DIGIT6, KeyCode.DIGIT7, KeyCode.DIGIT8, KeyCode.DIGIT9};
        for (int i = 0; i < order.length; i++) {
            Section s = order[i];
            acc.put(new KeyCodeCombination(digits[i], KeyCombination.ALT_DOWN), () -> show(s));
        }
    }

    /** Em campos de texto, Ctrl+Z/Ctrl+Y desfazem a digitação do próprio campo. */
    private boolean focusIsText() {
        return scene.getFocusOwner() instanceof javafx.scene.control.TextInputControl;
    }

    private void undoUnlessText() {
        if (focusIsText()) {
            ((javafx.scene.control.TextInputControl) scene.getFocusOwner()).undo();
        } else {
            undo();
        }
    }

    private void redoUnlessText() {
        if (focusIsText()) {
            ((javafx.scene.control.TextInputControl) scene.getFocusOwner()).redo();
        } else {
            redo();
        }
    }

    private void zoom(double delta) {
        Preferences p = ctx.preferences().get();
        p.setZoom(delta == 0 ? 1.0 : Math.round((p.getZoom() + delta) * 100) / 100.0);
        ctx.preferences().update(p);
        toast(t("a11y.zoom.now", Math.round(ctx.preferences().get().getZoom() * 100)), Toast.Kind.INFO);
    }
}
