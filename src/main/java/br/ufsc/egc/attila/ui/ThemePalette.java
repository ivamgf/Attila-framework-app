package br.ufsc.egc.attila.ui;

import br.ufsc.egc.attila.application.Preferences;
import br.ufsc.egc.attila.application.Preferences.Theme;

/**
 * Paletas de cores derivadas do Design System Attila (Figma): azul da marca #019BCD,
 * laranja #FE7D05, neutro #454D50 e cores Bootstrap. Inclui as combinações de alto contraste
 * do checklist (branco/preto, amarelo/azul, escuro/branco).
 */
public record ThemePalette(String bg, String surface, String surfaceAlt, String text, String textMuted,
                           String border, String primary, String onPrimary, String primaryHover,
                           String sidebarBg, String sidebarText, String sidebarActive, String focus,
                           String danger, String success, String warning, String link) {

    static final ThemePalette LIGHT = new ThemePalette("#F8F9FA", "#FFFFFF", "#F1F3F5", "#212529", "#5C636A",
            "#D3D3D3", "#0D6EFD", "#FFFFFF", "#0B5ED7", "#212529", "#F8F9FA", "#0D6EFD", "#FE7D05",
            "#B02A37", "#146C43", "#997404", "#0A58CA");
    static final ThemePalette DARK = new ThemePalette("#1C1C1C", "#2B3035", "#343A40", "#F8F9FA", "#C0C0C0",
            "#4F4F4F", "#6EA8FE", "#000000", "#8BB9FE", "#121212", "#F8F9FA", "#0D6EFD", "#FE7D05",
            "#EA868F", "#75B798", "#FFDA6A", "#9EC5FE");
    static final ThemePalette HC_BLACK = new ThemePalette("#000000", "#000000", "#0A0A0A", "#FFFFFF", "#FFFFFF",
            "#FFFFFF", "#FFFF00", "#000000", "#FFFF66", "#000000", "#FFFFFF", "#FFFF00", "#00FFFF",
            "#FF6B6B", "#7CFC00", "#FFFF00", "#FFFF00");
    static final ThemePalette HC_WHITE = new ThemePalette("#FFFFFF", "#FFFFFF", "#F2F2F2", "#000000", "#000000",
            "#000000", "#0000CC", "#FFFFFF", "#000099", "#FFFFFF", "#000000", "#0000CC", "#C00000",
            "#B00000", "#006400", "#5C4400", "#0000CC");
    static final ThemePalette HC_YELLOW_BLUE = new ThemePalette("#00007A", "#00007A", "#000066", "#FFFF00", "#FFFF66",
            "#FFFF00", "#FFFF00", "#00007A", "#FFFF66", "#000055", "#FFFF00", "#FFFF00", "#FFFFFF",
            "#FFB3B3", "#B3FFB3", "#FFFF00", "#FFFFFF");
    static final ThemePalette HC_BLUE_YELLOW = new ThemePalette("#FFFF00", "#FFFF00", "#F5F500", "#00007A", "#00007A",
            "#00007A", "#00007A", "#FFFF00", "#000055", "#FFFF66", "#00007A", "#00007A", "#C00000",
            "#8B0000", "#004D00", "#00007A", "#00007A");

    /** Paleta efetiva, considerando inversão de cores e cores personalizadas. */
    public static ThemePalette of(Preferences p) {
        ThemePalette base = switch (p.getTheme()) {
            case LIGHT -> p.isInvertColors() ? DARK : LIGHT;
            case DARK -> p.isInvertColors() ? LIGHT : DARK;
            case HC_BLACK -> p.isInvertColors() ? HC_WHITE : HC_BLACK;
            case HC_WHITE -> p.isInvertColors() ? HC_BLACK : HC_WHITE;
            case HC_YELLOW_BLUE -> p.isInvertColors() ? HC_BLUE_YELLOW : HC_YELLOW_BLUE;
        };
        String text = p.getTextColor() != null ? p.getTextColor() : base.text;
        String bg = p.getBackgroundColor() != null ? p.getBackgroundColor() : base.bg;
        String surface = p.getBackgroundColor() != null ? p.getBackgroundColor() : base.surface;
        return new ThemePalette(bg, surface, base.surfaceAlt, text, p.getTextColor() != null ? text : base.textMuted,
                base.border, base.primary, base.onPrimary, base.primaryHover, base.sidebarBg, base.sidebarText,
                base.sidebarActive, base.focus, base.danger, base.success, base.warning, base.link);
    }

    public boolean isDarkBackground() {
        return luminance(bg) < 0.4;
    }

    /** Luminância relativa (WCAG). */
    public static double luminance(String hex) {
        int r = Integer.parseInt(hex.substring(1, 3), 16);
        int g = Integer.parseInt(hex.substring(3, 5), 16);
        int b = Integer.parseInt(hex.substring(5, 7), 16);
        return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b);
    }

    /** Razão de contraste WCAG entre duas cores. */
    public static double contrast(String a, String b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double channel(int c) {
        double s = c / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    static Theme[] themes() {
        return Theme.values();
    }
}
