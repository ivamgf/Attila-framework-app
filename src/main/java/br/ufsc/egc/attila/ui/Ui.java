package br.ufsc.egc.attila.ui;

import br.ufsc.egc.attila.application.Preferences;
import br.ufsc.egc.attila.domain.model.EvaluationStatus;
import br.ufsc.egc.attila.domain.scoring.AccessibilityLevel;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import static br.ufsc.egc.attila.ui.I18n.t;

/** Fábricas de componentes recorrentes da interface (seguem o design system). */
public final class Ui {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault());

    private Ui() {
    }

    public static Button button(String text, String styleClass, EventHandler<ActionEvent> action) {
        Button b = new Button(text);
        if (styleClass != null) {
            b.getStyleClass().addAll(styleClass.split(" "));
        }
        b.setOnAction(action);
        b.setMnemonicParsing(true);
        return b;
    }

    public static Button primary(String text, EventHandler<ActionEvent> action) {
        return button(text, "primary", action);
    }

    public static Button withTip(Button b, String tip) {
        b.setTooltip(new Tooltip(tip));
        b.setAccessibleHelp(tip);
        return b;
    }

    public static Label heading(String text, String styleClass) {
        Label l = new Label(text);
        l.getStyleClass().add(styleClass);
        l.setAccessibleRole(AccessibleRole.TEXT);
        l.setWrapText(true);
        return l;
    }

    public static Label muted(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("muted");
        l.setWrapText(true);
        return l;
    }

    public static Region grow() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    public static HBox toolbar(Node... nodes) {
        HBox h = new HBox(8, nodes);
        h.getStyleClass().add("toolbar");
        return h;
    }

    public static VBox card(Node... nodes) {
        VBox v = new VBox(8, nodes);
        v.getStyleClass().add("card");
        return v;
    }

    /** Página padrão: título, subtítulo opcional e conteúdo com rolagem. */
    public static VBox page(String title, String subtitle, Node... content) {
        VBox body = new VBox(16);
        body.getStyleClass().add("page");
        Label h = heading(title, "h1");
        // barra laranja curta sob o título, como no logotipo do design system
        Region accent = new Region();
        accent.getStyleClass().add("title-accent");
        VBox titleBox = new VBox(6, h, accent);
        titleBox.getStyleClass().add("page-title");
        body.getChildren().add(titleBox);
        if (subtitle != null) {
            body.getChildren().add(muted(subtitle));
        }
        body.getChildren().addAll(content);
        return body;
    }

    public static ScrollPane scroll(Node content) {
        ScrollPane sp = new ScrollPane(content);
        sp.setFitToWidth(true);
        sp.getStyleClass().add("page-scroll");
        sp.setFocusTraversable(false);
        return sp;
    }

    public static Label statusBadge(EvaluationStatus s) {
        Label l = new Label(s.label());
        l.getStyleClass().addAll("badge", switch (s) {
            case DRAFT -> "badge-draft";
            case IN_PROGRESS -> "badge-progress";
            case COMPLETED -> "badge-done";
        });
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    public static Label levelBadge(AccessibilityLevel level) {
        Label l = new Label(level.label());
        l.getStyleClass().addAll("badge", "badge-" + level.name().toLowerCase());
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    public static String format(Instant i) {
        return i == null ? "" : DATE_TIME.withLocale(I18n.locale()).format(i);
    }

    // ------------------------------------------------------------------ arquivos

    public static File initialDir(Preferences p) {
        if (p.getDefaultFolder() != null && Files.isDirectory(Path.of(p.getDefaultFolder()))) {
            return new File(p.getDefaultFolder());
        }
        return new File(System.getProperty("user.home"));
    }

    public static Path saveFile(Window w, Preferences p, String title, String suggested, String desc, String ext) {
        FileChooser fc = new FileChooser();
        fc.setTitle(title);
        fc.setInitialDirectory(initialDir(p));
        fc.setInitialFileName(suggested);
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(desc, "*" + ext));
        File f = fc.showSaveDialog(w);
        if (f == null) {
            return null;
        }
        String name = f.getName().toLowerCase();
        return name.endsWith(ext) ? f.toPath() : f.toPath().resolveSibling(f.getName() + ext);
    }

    public static Path openFile(Window w, Preferences p, String title, FileChooser.ExtensionFilter... filters) {
        FileChooser fc = new FileChooser();
        fc.setTitle(title);
        fc.setInitialDirectory(initialDir(p));
        fc.getExtensionFilters().addAll(filters);
        File f = fc.showOpenDialog(w);
        return f == null ? null : f.toPath();
    }

    public static Path chooseDir(Window w, Preferences p, String title) {
        DirectoryChooser dc = new DirectoryChooser();
        dc.setTitle(title);
        dc.setInitialDirectory(initialDir(p));
        File f = dc.showDialog(w);
        return f == null ? null : f.toPath();
    }

    public static String safeFileName(String s) {
        String n = s == null ? "" : s.replaceAll("[\\\\/:*?\"<>|]+", "_").trim();
        return n.isEmpty() ? t("app.name") : (n.length() > 60 ? n.substring(0, 60) : n);
    }
}
