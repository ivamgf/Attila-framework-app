package br.ufsc.egc.attila.ui;

import br.ufsc.egc.attila.application.Preferences;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import javafx.scene.Scene;
import javafx.scene.text.Font;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Aplica o tema e as opções de acessibilidade (RF10, RNF09). Os tokens do design system ficam
 * em {@code app.css}; os valores do tema e do usuário são gerados numa folha de estilo dinâmica.
 */
public final class ThemeManager {

    /** Famílias de fonte oferecidas (inclui fontes acessíveis citadas no checklist). */
    public static final List<String> FONT_FAMILIES = List.of("Roboto", "OpenDyslexic", "Arial", "Verdana", "Tahoma", "System");

    private static final Logger LOG = LoggerFactory.getLogger(ThemeManager.class);
    private static final String BASE_CSS = "/br/ufsc/egc/attila/css/app.css";
    private static boolean fontsLoaded;

    private ThemeManager() {
    }

    public static void loadFonts() {
        if (fontsLoaded) {
            return;
        }
        for (String f : List.of("Roboto-Regular.ttf", "Roboto-Bold.ttf", "OpenDyslexic-Regular.otf", "OpenDyslexic-Bold.otf")) {
            var url = ThemeManager.class.getResource("/br/ufsc/egc/attila/fonts/" + f);
            if (url == null || Font.loadFont(url.toExternalForm(), 14) == null) {
                LOG.warn("Fonte não carregada: {}", f);
            }
        }
        fontsLoaded = true;
    }

    public static void apply(Scene scene, Preferences prefs) {
        String base = ThemeManager.class.getResource(BASE_CSS).toExternalForm();
        String dynamic = "data:text/css;base64," + Base64.getEncoder()
                .encodeToString(css(prefs).getBytes(StandardCharsets.UTF_8));
        scene.getStylesheets().setAll(base, dynamic);
        scene.getRoot().getStyleClass().removeAll("compact", "reduce-motion", "no-underline");
        if (prefs.isCompact()) {
            scene.getRoot().getStyleClass().add("compact");
        }
        if (!prefs.isUnderlineLinks()) {
            scene.getRoot().getStyleClass().add("no-underline");
        }
    }

    /** Folha de estilo gerada a partir da paleta e das preferências. */
    static String css(Preferences p) {
        ThemePalette c = ThemePalette.of(p);
        String family = "System".equals(p.getFontFamily()) ? "System" : p.getFontFamily();
        StringBuilder sb = new StringBuilder();
        sb.append(".root {\n");
        token(sb, "-attila-bg", c.bg());
        token(sb, "-attila-surface", c.surface());
        token(sb, "-attila-surface-alt", c.surfaceAlt());
        token(sb, "-attila-text", c.text());
        token(sb, "-attila-text-muted", c.textMuted());
        token(sb, "-attila-border", c.border());
        token(sb, "-attila-primary", c.primary());
        token(sb, "-attila-on-primary", c.onPrimary());
        token(sb, "-attila-primary-hover", c.primaryHover());
        token(sb, "-attila-sidebar-bg", c.sidebarBg());
        token(sb, "-attila-sidebar-text", c.sidebarText());
        token(sb, "-attila-sidebar-active", c.sidebarActive());
        token(sb, "-attila-focus", c.focus());
        token(sb, "-attila-danger", c.danger());
        token(sb, "-attila-success", c.success());
        token(sb, "-attila-warning", c.warning());
        token(sb, "-attila-link", c.link());
        token(sb, "-fx-base", c.surface());
        token(sb, "-fx-background", c.bg());
        token(sb, "-fx-control-inner-background", c.surface());
        token(sb, "-fx-control-inner-background-alt", c.surfaceAlt());
        token(sb, "-fx-accent", c.primary());
        token(sb, "-fx-default-button", c.primary());
        token(sb, "-fx-focus-color", c.focus());
        token(sb, "-fx-faint-focus-color", "transparent");
        token(sb, "-fx-text-base-color", c.text());
        token(sb, "-fx-text-background-color", c.text());
        token(sb, "-fx-text-inner-color", c.text());
        token(sb, "-fx-mark-color", c.text());
        token(sb, "-fx-selection-bar", c.primary());
        token(sb, "-fx-selection-bar-non-focused", c.border());
        token(sb, "-fx-selection-bar-text", c.onPrimary());
        token(sb, "-fx-box-border", c.border());
        token(sb, "-fx-text-box-border", c.border());
        sb.append("  -fx-font-family: \"").append(family).append("\";\n");
        sb.append(String.format(Locale.ROOT, "  -fx-font-size: %.1fpx;%n", p.effectiveFontSize()));
        sb.append("}\n");
        sb.append(String.format(Locale.ROOT, ".text { -fx-line-spacing: %.1fpx; }%n", p.getLineSpacing()));
        if (p.getOutlineWidth() > 0) {
            sb.append(String.format(Locale.ROOT,
                    ".label .text, .button .text, .toggle-button .text, .hyperlink .text, .check-box .text,"
                            + " .radio-button .text, .tab .text, .table-cell .text, .list-cell .text, .text-flow .text"
                            + " { -fx-stroke: %s; -fx-stroke-width: %.1fpx; -fx-stroke-type: outside; }%n",
                    p.getOutlineColor(), p.getOutlineWidth()));
        }
        // foco visível (WCAG 2.4.7 / 2.4.11): anel sólido sem alterar o layout
        sb.append(String.format(Locale.ROOT,
                ".button:focused, .toggle-button:focused, .text-field:focused, .text-area:focused, .combo-box-base:focused,"
                        + " .check-box:focused > .box, .radio-button:focused > .radio, .list-view:focused, .table-view:focused,"
                        + " .hyperlink:focused, .slider:focused > .thumb, .tab-pane:focused > .tab-header-area > .headers-region > .tab:selected,"
                        + " .likert-option:focused, .menu-button:focused, .scroll-pane:focused"
                        + " { -fx-effect: dropshadow(one-pass-box, %s, %.1f, 1.0, 0, 0); }%n",
                c.focus(), p.getFocusWidth()));
        return sb.toString();
    }

    private static void token(StringBuilder sb, String name, String value) {
        sb.append("  ").append(name).append(": ").append(value).append(";\n");
    }
}
