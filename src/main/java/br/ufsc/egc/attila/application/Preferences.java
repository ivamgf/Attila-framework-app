package br.ufsc.egc.attila.application;

/**
 * Preferências locais do usuário (RF10) e da ferramenta de acessibilidade (RNF09).
 * Classe mutável simples, serializada em JSON.
 */
public class Preferences {

    /** Temas: claro, escuro e combinações de alto contraste do checklist. */
    public enum Theme { LIGHT, DARK, HC_BLACK, HC_YELLOW_BLUE, HC_WHITE }

    private Theme theme = Theme.LIGHT;
    private boolean invertColors;
    private String language = "pt-BR";
    private String fontFamily = "Roboto";
    private double fontSize = 14;
    private double zoom = 1.0;
    private double lineSpacing = 0;
    private double outlineWidth = 0;
    private String outlineColor = "#000000";
    private String textColor;
    private String backgroundColor;
    private double focusWidth = 2;
    private boolean reduceMotion;
    private boolean underlineLinks = true;
    private String defaultFolder;
    private boolean tutorialSeen;
    private boolean autoBackupOnExit;
    private boolean sidebarRight;
    private boolean compact;
    private double windowX = Double.NaN;
    private double windowY = Double.NaN;
    private double windowWidth = 1280;
    private double windowHeight = 800;
    private boolean windowMaximized;

    public Preferences copy() {
        Preferences p = new Preferences();
        p.theme = theme;
        p.invertColors = invertColors;
        p.language = language;
        p.fontFamily = fontFamily;
        p.fontSize = fontSize;
        p.zoom = zoom;
        p.lineSpacing = lineSpacing;
        p.outlineWidth = outlineWidth;
        p.outlineColor = outlineColor;
        p.textColor = textColor;
        p.backgroundColor = backgroundColor;
        p.focusWidth = focusWidth;
        p.reduceMotion = reduceMotion;
        p.underlineLinks = underlineLinks;
        p.defaultFolder = defaultFolder;
        p.tutorialSeen = tutorialSeen;
        p.autoBackupOnExit = autoBackupOnExit;
        p.sidebarRight = sidebarRight;
        p.compact = compact;
        p.windowX = windowX;
        p.windowY = windowY;
        p.windowWidth = windowWidth;
        p.windowHeight = windowHeight;
        p.windowMaximized = windowMaximized;
        return p;
    }

    /** Corrige valores fora das faixas aceitas. */
    public Preferences normalize() {
        fontSize = clamp(fontSize, 10, 32);
        zoom = clamp(zoom, 0.75, 3.0);
        lineSpacing = clamp(lineSpacing, 0, 20);
        outlineWidth = clamp(outlineWidth, 0, 3);
        focusWidth = clamp(focusWidth, 1, 6);
        if (theme == null) {
            theme = Theme.LIGHT;
        }
        if (language == null || language.isBlank()) {
            language = "pt-BR";
        }
        if (fontFamily == null || fontFamily.isBlank()) {
            fontFamily = "Roboto";
        }
        if (outlineColor == null || !isColor(outlineColor)) {
            outlineColor = "#000000";
        }
        if (textColor != null && !isColor(textColor)) {
            textColor = null;
        }
        if (backgroundColor != null && !isColor(backgroundColor)) {
            backgroundColor = null;
        }
        return this;
    }

    public static boolean isColor(String s) {
        return s != null && s.matches("#[0-9a-fA-F]{6}");
    }

    private static double clamp(double v, double min, double max) {
        if (Double.isNaN(v)) {
            return min;
        }
        return Math.max(min, Math.min(max, v));
    }

    /** Tamanho efetivo da fonte base (tamanho × zoom). */
    public double effectiveFontSize() {
        return fontSize * zoom;
    }

    public Theme getTheme() { return theme; }
    public void setTheme(Theme theme) { this.theme = theme; }
    public boolean isInvertColors() { return invertColors; }
    public void setInvertColors(boolean invertColors) { this.invertColors = invertColors; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getFontFamily() { return fontFamily; }
    public void setFontFamily(String fontFamily) { this.fontFamily = fontFamily; }
    public double getFontSize() { return fontSize; }
    public void setFontSize(double fontSize) { this.fontSize = fontSize; }
    public double getZoom() { return zoom; }
    public void setZoom(double zoom) { this.zoom = zoom; }
    public double getLineSpacing() { return lineSpacing; }
    public void setLineSpacing(double lineSpacing) { this.lineSpacing = lineSpacing; }
    public double getOutlineWidth() { return outlineWidth; }
    public void setOutlineWidth(double outlineWidth) { this.outlineWidth = outlineWidth; }
    public String getOutlineColor() { return outlineColor; }
    public void setOutlineColor(String outlineColor) { this.outlineColor = outlineColor; }
    public String getTextColor() { return textColor; }
    public void setTextColor(String textColor) { this.textColor = textColor; }
    public String getBackgroundColor() { return backgroundColor; }
    public void setBackgroundColor(String backgroundColor) { this.backgroundColor = backgroundColor; }
    public double getFocusWidth() { return focusWidth; }
    public void setFocusWidth(double focusWidth) { this.focusWidth = focusWidth; }
    public boolean isReduceMotion() { return reduceMotion; }
    public void setReduceMotion(boolean reduceMotion) { this.reduceMotion = reduceMotion; }
    public boolean isUnderlineLinks() { return underlineLinks; }
    public void setUnderlineLinks(boolean underlineLinks) { this.underlineLinks = underlineLinks; }
    public String getDefaultFolder() { return defaultFolder; }
    public void setDefaultFolder(String defaultFolder) { this.defaultFolder = defaultFolder; }
    public boolean isTutorialSeen() { return tutorialSeen; }
    public void setTutorialSeen(boolean tutorialSeen) { this.tutorialSeen = tutorialSeen; }
    public boolean isAutoBackupOnExit() { return autoBackupOnExit; }
    public void setAutoBackupOnExit(boolean autoBackupOnExit) { this.autoBackupOnExit = autoBackupOnExit; }
    public boolean isSidebarRight() { return sidebarRight; }
    public void setSidebarRight(boolean sidebarRight) { this.sidebarRight = sidebarRight; }
    public boolean isCompact() { return compact; }
    public void setCompact(boolean compact) { this.compact = compact; }
    public double getWindowX() { return windowX; }
    public void setWindowX(double windowX) { this.windowX = windowX; }
    public double getWindowY() { return windowY; }
    public void setWindowY(double windowY) { this.windowY = windowY; }
    public double getWindowWidth() { return windowWidth; }
    public void setWindowWidth(double windowWidth) { this.windowWidth = windowWidth; }
    public double getWindowHeight() { return windowHeight; }
    public void setWindowHeight(double windowHeight) { this.windowHeight = windowHeight; }
    public boolean isWindowMaximized() { return windowMaximized; }
    public void setWindowMaximized(boolean windowMaximized) { this.windowMaximized = windowMaximized; }
}
