package br.ufsc.egc.attila.ui.view;

import static br.ufsc.egc.attila.ui.I18n.t;

import br.ufsc.egc.attila.domain.model.Category;
import br.ufsc.egc.attila.domain.model.FrameworkPhase;
import br.ufsc.egc.attila.domain.model.Likert;
import br.ufsc.egc.attila.domain.scoring.AccessibilityLevel;
import br.ufsc.egc.attila.infrastructure.config.AppInfo;
import br.ufsc.egc.attila.ui.AppContext;
import br.ufsc.egc.attila.ui.Navigator;
import br.ufsc.egc.attila.ui.Ui;
import br.ufsc.egc.attila.ui.View;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/**
 * Ajuda local, sem internet (RF13): o framework Attila, a escala Likert, o cálculo do índice,
 * os atalhos de teclado, o tutorial e a tela "Sobre" (versão, licença e local dos dados).
 */
public final class HelpView implements View {

    /** Atalhos de teclado globais: tecla e chave do texto. */
    static final List<String[]> SHORTCUTS = List.of(
            new String[] {"Ctrl+N", "help.key.new"},
            new String[] {"Ctrl+S", "help.key.save"},
            new String[] {"Ctrl+F", "help.key.search"},
            new String[] {"Ctrl+P", "help.key.print"},
            new String[] {"Ctrl+Z / Ctrl+Y", "help.key.undo"},
            new String[] {"Ctrl+ + / Ctrl+ - / Ctrl+0", "help.key.zoom"},
            new String[] {"Ctrl+Shift+I", "help.key.invert"},
            new String[] {"Alt+1 … Alt+9", "help.key.sections"},
            new String[] {"F1", "help.key.help"},
            new String[] {"Tab / Shift+Tab", "help.key.tab"},
            new String[] {"Esc", "help.key.esc"});

    private final Node node;

    public HelpView(AppContext ctx, Navigator nav) {
        VBox start = Ui.card(Ui.heading(t("help.start.title"), "h2"), Ui.muted(t("help.start.text")),
                Ui.toolbar(Ui.primary(t("help.tutorial"), e -> TutorialDialog.show(nav.window(), ctx))));

        VBox phases = new VBox(6);
        for (FrameworkPhase p : FrameworkPhase.values()) {
            phases.getChildren().add(new Label(p.number() + ". " + p.label() + " — " + p.artifact()));
        }
        VBox categories = new VBox(4);
        for (Category c : Category.values()) {
            categories.getChildren().add(new Label("• " + c.label()));
        }
        VBox likert = new VBox(4);
        for (int i = Likert.MIN; i <= Likert.MAX; i++) {
            Label l = new Label(i + " — " + Likert.description(i));
            l.setWrapText(true);
            likert.getChildren().add(l);
        }
        Label scoring = new Label(t("help.scoring.text", (int) AccessibilityLevel.INSUFFICIENT.lowerBound(),
                (int) AccessibilityLevel.MINIMUM_RECOMMENDED));
        scoring.setWrapText(true);

        VBox topics = new VBox(8,
                topic(t("help.framework.title"), Ui.muted(t("help.framework.text")), phases),
                topic(t("help.categories.title"), Ui.muted(t("help.categories.text")), categories),
                topic(t("help.likert.title"), likert),
                topic(t("help.scoring.title"), scoring),
                topic(t("help.data.title"), Ui.muted(t("help.data.text"))));

        GridPane keys = new GridPane();
        keys.setHgap(24);
        keys.setVgap(6);
        keys.setAccessibleText(t("help.shortcuts"));
        for (int i = 0; i < SHORTCUTS.size(); i++) {
            Label k = new Label(SHORTCUTS.get(i)[0]);
            k.getStyleClass().add("label-strong");
            Label d = new Label(t(SHORTCUTS.get(i)[1]));
            d.setWrapText(true);
            keys.addRow(i, k, d);
        }

        GridPane about = new GridPane();
        about.setHgap(16);
        about.setVgap(6);
        String[][] rows = {
            {t("about.app"), AppInfo.NAME},
            {t("about.version"), AppInfo.VERSION},
            {t("about.license"), AppInfo.LICENSE},
            {t("about.author"), AppInfo.AUTHOR},
            {t("about.data"), ctx.paths().dataDir().toString()},
            {t("about.database"), ctx.paths().databaseFile().toString()},
            {t("about.schema"), String.valueOf(ctx.dataStore().schemaVersion())},
            {t("about.java"), System.getProperty("java.version") + " · JavaFX " + System.getProperty("javafx.runtime.version", "?")},
        };
        for (int i = 0; i < rows.length; i++) {
            Label k = new Label(rows[i][0]);
            k.getStyleClass().add("label-strong");
            Label v = new Label(rows[i][1]);
            v.setWrapText(true);
            about.addRow(i, k, v);
        }

        node = Ui.scroll(Ui.page(t("nav.help"), t("help.subtitle"), start,
                Ui.card(Ui.heading(t("help.topics"), "h2"), topics),
                Ui.card(Ui.heading(t("help.shortcuts"), "h2"), keys),
                Ui.card(Ui.heading(t("about.title"), "h2"), about, Ui.muted(t("about.privacy")))));
    }

    private static TitledPane topic(String title, Node... content) {
        TitledPane tp = new TitledPane(title, new VBox(8, content));
        tp.setExpanded(false);
        tp.setAccessibleText(title);
        return tp;
    }

    @Override
    public Node node() {
        return node;
    }

    @Override
    public String title() {
        return t("nav.help");
    }
}
