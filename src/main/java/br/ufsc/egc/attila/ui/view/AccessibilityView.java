package br.ufsc.egc.attila.ui.view;

import static br.ufsc.egc.attila.ui.I18n.t;

import br.ufsc.egc.attila.application.Preferences;
import br.ufsc.egc.attila.application.Preferences.Theme;
import br.ufsc.egc.attila.ui.AppContext;
import br.ufsc.egc.attila.ui.I18n;
import br.ufsc.egc.attila.ui.Navigator;
import br.ufsc.egc.attila.ui.ThemeManager;
import br.ufsc.egc.attila.ui.ThemePalette;
import br.ufsc.egc.attila.ui.Ui;
import br.ufsc.egc.attila.ui.View;
import br.ufsc.egc.attila.ui.component.Toast;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;

/**
 * Ferramenta de acessibilidade (RNF09): tema e alto contraste, inversão de cores, fonte,
 * tamanho, zoom, espaçamento entre linhas, contorno do texto, cores personalizadas e foco.
 * Cobre os critérios da categoria "Texto" do checklist do framework Attila. As mudanças são
 * aplicadas na hora e gravadas nas preferências.
 */
public final class AccessibilityView implements View {

    private final AppContext ctx;
    private final Navigator nav;
    private final Node node;
    private final ComboBox<Theme> theme = new ComboBox<>();
    private final CheckBox invert = new CheckBox(t("a11y.invert"));
    private final ComboBox<String> font = new ComboBox<>();
    private final Slider fontSize = slider(10, 32, 1);
    private final Slider zoom = slider(0.75, 3.0, 0.05);
    private final Slider lineSpacing = slider(0, 20, 1);
    private final Slider outlineWidth = slider(0, 3, 0.1);
    private final ColorPicker outlineColor = new ColorPicker();
    private final CheckBox customColors = new CheckBox(t("a11y.customColors"));
    private final ColorPicker textColor = new ColorPicker();
    private final ColorPicker backgroundColor = new ColorPicker();
    private final Slider focusWidth = slider(1, 6, 0.5);
    private final CheckBox reduceMotion = new CheckBox(t("a11y.reduceMotion"));
    private final CheckBox underline = new CheckBox(t("a11y.underlineLinks"));
    private final CheckBox compact = new CheckBox(t("a11y.compact"));
    private final Label contrast = new Label();
    private boolean loading;

    public AccessibilityView(AppContext ctx, Navigator nav) {
        this.ctx = ctx;
        this.nav = nav;

        theme.getItems().setAll(Theme.values());
        theme.setConverter(converter(th -> t("theme." + th.name())));
        font.getItems().setAll(ThemeManager.FONT_FAMILIES);

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(12);
        int row = 0;
        row = addRow(grid, row, t("a11y.theme"), theme, t("a11y.theme.help"));
        row = addRow(grid, row, null, invert, t("a11y.invert.help"));
        row = addRow(grid, row, t("a11y.font"), font, t("a11y.font.help"));
        row = addRow(grid, row, t("a11y.fontSize"), withValue(fontSize, v -> String.format(Locale.ROOT, "%.0f px", v)), null);
        row = addRow(grid, row, t("a11y.zoom"), withValue(zoom, v -> Math.round(v * 100) + "%"), t("a11y.zoom.help"));
        row = addRow(grid, row, t("a11y.lineSpacing"), withValue(lineSpacing, v -> String.format(Locale.ROOT, "%.0f px", v)), null);
        row = addRow(grid, row, t("a11y.outlineWidth"), withValue(outlineWidth, v -> String.format(Locale.ROOT, "%.1f px", v)),
                t("a11y.outline.help"));
        row = addRow(grid, row, t("a11y.outlineColor"), outlineColor, null);
        row = addRow(grid, row, null, customColors, t("a11y.customColors.help"));
        row = addRow(grid, row, t("a11y.textColor"), textColor, null);
        row = addRow(grid, row, t("a11y.backgroundColor"), backgroundColor, null);
        row = addRow(grid, row, t("a11y.focusWidth"), withValue(focusWidth, v -> String.format(Locale.ROOT, "%.1f px", v)), null);
        row = addRow(grid, row, null, reduceMotion, null);
        row = addRow(grid, row, null, underline, null);
        addRow(grid, row, null, compact, null);

        contrast.getStyleClass().add("label-strong");
        contrast.setWrapText(true);
        Label sample = new Label(t("a11y.preview.text"));
        sample.setWrapText(true);
        VBox preview = Ui.card(Ui.heading(t("a11y.preview"), "h2"), sample, contrast);

        Button reset = Ui.button(t("a11y.reset"), "secondary", e -> {
            Preferences p = ctx.preferences().get();
            Preferences d = new Preferences();
            p.setTheme(d.getTheme());
            p.setInvertColors(false);
            p.setFontFamily(d.getFontFamily());
            p.setFontSize(d.getFontSize());
            p.setZoom(d.getZoom());
            p.setLineSpacing(d.getLineSpacing());
            p.setOutlineWidth(d.getOutlineWidth());
            p.setOutlineColor(d.getOutlineColor());
            p.setTextColor(null);
            p.setBackgroundColor(null);
            p.setFocusWidth(d.getFocusWidth());
            p.setReduceMotion(false);
            p.setUnderlineLinks(true);
            p.setCompact(false);
            ctx.preferences().update(p);
            load();
            nav.toast(t("a11y.resetDone"), Toast.Kind.SUCCESS);
        });

        VBox settings = Ui.card(Ui.heading(t("a11y.settings"), "h2"), Ui.muted(t("a11y.shortcuts")), grid,
                Ui.toolbar(reset));
        node = Ui.scroll(Ui.page(t("nav.accessibility"), t("a11y.subtitle"), settings, preview));
        bind();
        load();
    }

    // ------------------------------------------------------------------ montagem

    private static Slider slider(double min, double max, double step) {
        Slider s = new Slider(min, max, min);
        s.setBlockIncrement(step);
        s.setMajorTickUnit(step);
        s.setMinorTickCount(0);
        s.setSnapToTicks(true);
        s.setPrefWidth(260);
        return s;
    }

    private static HBox withValue(Slider s, Function<Double, String> fmt) {
        Label v = new Label(fmt.apply(s.getValue()));
        v.setMinWidth(64);
        s.valueProperty().addListener((o, a, b) -> {
            v.setText(fmt.apply(b.doubleValue()));
        });
        HBox h = new HBox(8, s, v);
        HBox.setHgrow(s, Priority.ALWAYS);
        return h;
    }

    private static int addRow(GridPane grid, int row, String label, Node control, String help) {
        Node target = control instanceof HBox h ? h.getChildren().get(0) : control;
        if (label != null) {
            Label l = new Label(label);
            l.getStyleClass().add("field-label");
            l.setLabelFor(target);
            target.setAccessibleText(label);
            grid.add(l, 0, row);
        }
        VBox cell = new VBox(2, control);
        if (help != null) {
            cell.getChildren().add(Ui.muted(help));
            target.setAccessibleHelp(help);
        }
        grid.add(cell, 1, row);
        return row + 1;
    }

    private static <T> StringConverter<T> converter(Function<T, String> f) {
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

    private void bind() {
        theme.valueProperty().addListener((o, a, b) -> change((p, v) -> p.setTheme(b), null));
        invert.selectedProperty().addListener((o, a, b) -> change((p, v) -> p.setInvertColors(b), null));
        font.valueProperty().addListener((o, a, b) -> change((p, v) -> p.setFontFamily(b), null));
        onRelease(fontSize, Preferences::setFontSize);
        onRelease(zoom, Preferences::setZoom);
        onRelease(lineSpacing, Preferences::setLineSpacing);
        onRelease(outlineWidth, Preferences::setOutlineWidth);
        onRelease(focusWidth, Preferences::setFocusWidth);
        outlineColor.valueProperty().addListener((o, a, b) -> change((p, v) -> p.setOutlineColor(hex(b)), null));
        customColors.selectedProperty().addListener((o, a, b) -> {
            textColor.setDisable(!b);
            backgroundColor.setDisable(!b);
            change((p, v) -> {
                p.setTextColor(b ? hex(textColor.getValue()) : null);
                p.setBackgroundColor(b ? hex(backgroundColor.getValue()) : null);
            }, null);
        });
        textColor.valueProperty().addListener((o, a, b) -> {
            if (customColors.isSelected()) {
                change((p, v) -> p.setTextColor(hex(b)), null);
            }
        });
        backgroundColor.valueProperty().addListener((o, a, b) -> {
            if (customColors.isSelected()) {
                change((p, v) -> p.setBackgroundColor(hex(b)), null);
            }
        });
        reduceMotion.selectedProperty().addListener((o, a, b) -> change((p, v) -> p.setReduceMotion(b), null));
        underline.selectedProperty().addListener((o, a, b) -> change((p, v) -> p.setUnderlineLinks(b), null));
        compact.selectedProperty().addListener((o, a, b) -> change((p, v) -> p.setCompact(b), null));
    }

    /** Sliders gravam ao soltar o mouse ou ao mudar pelo teclado (evita gravar a cada pixel). */
    private void onRelease(Slider s, BiConsumer<Preferences, Double> setter) {
        s.valueChangingProperty().addListener((o, was, now) -> {
            if (!now) {
                change((p, v) -> setter.accept(p, s.getValue()), null);
            }
        });
        s.valueProperty().addListener((o, a, b) -> {
            if (!s.isValueChanging()) {
                change((p, v) -> setter.accept(p, b.doubleValue()), null);
            }
        });
    }

    private void change(BiConsumer<Preferences, Object> mutation, Object value) {
        if (loading) {
            return;
        }
        Preferences p = ctx.preferences().get();
        mutation.accept(p, value);
        ctx.preferences().update(p);
        updateContrast(ctx.preferences().get());
    }

    private void load() {
        loading = true;
        try {
            Preferences p = ctx.preferences().get();
            theme.setValue(p.getTheme());
            invert.setSelected(p.isInvertColors());
            font.setValue(p.getFontFamily());
            fontSize.setValue(p.getFontSize());
            zoom.setValue(p.getZoom());
            lineSpacing.setValue(p.getLineSpacing());
            outlineWidth.setValue(p.getOutlineWidth());
            outlineColor.setValue(Color.web(p.getOutlineColor()));
            ThemePalette palette = ThemePalette.of(p);
            boolean custom = p.getTextColor() != null || p.getBackgroundColor() != null;
            customColors.setSelected(custom);
            textColor.setValue(Color.web(palette.text()));
            backgroundColor.setValue(Color.web(palette.bg()));
            textColor.setDisable(!custom);
            backgroundColor.setDisable(!custom);
            focusWidth.setValue(p.getFocusWidth());
            reduceMotion.setSelected(p.isReduceMotion());
            underline.setSelected(p.isUnderlineLinks());
            compact.setSelected(p.isCompact());
            updateContrast(p);
        } finally {
            loading = false;
        }
    }

    private void updateContrast(Preferences p) {
        ThemePalette c = ThemePalette.of(p);
        double ratio = ThemePalette.contrast(c.text(), c.bg());
        String verdict = ratio >= 7 ? "AAA" : ratio >= 4.5 ? "AA" : t("a11y.contrast.fail");
        contrast.setText(t("a11y.contrast", String.format(I18n.locale(), "%.2f", ratio), verdict));
    }

    /** Cor JavaFX em #RRGGBB. */
    static String hex(Color c) {
        if (c == null) {
            return null;
        }
        return String.format(Locale.ROOT, "#%02X%02X%02X",
                Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255), Math.round(c.getBlue() * 255));
    }

    @Override
    public Node node() {
        return node;
    }

    @Override
    public String title() {
        return t("nav.accessibility");
    }

    @Override
    public void onShow() {
        load();
    }
}
