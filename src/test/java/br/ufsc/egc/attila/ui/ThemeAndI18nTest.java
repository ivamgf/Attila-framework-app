package br.ufsc.egc.attila.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufsc.egc.attila.application.Preferences;
import br.ufsc.egc.attila.domain.exception.DomainException;
import br.ufsc.egc.attila.domain.validation.ValidationException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** RNF09 (temas e contraste) e RNF10 (textos externalizados). Não exige JavaFX em execução. */
class ThemeAndI18nTest {

    private static final Pattern KEY = Pattern.compile("\\bt\\(\"([A-Za-z0-9_.\\-]+)\"");

    @AfterEach
    void resetLanguage() {
        I18n.setLanguage("pt-BR");
    }

    private static Properties bundle(String name) throws IOException {
        Properties p = new Properties();
        try (InputStream in = ThemeAndI18nTest.class.getResourceAsStream("/br/ufsc/egc/attila/i18n/" + name)) {
            p.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
        }
        return p;
    }

    @Test
    void everyKeyUsedInTheCodeExistsInTheBundle() throws IOException {
        Properties pt = bundle("messages.properties");
        Set<String> missing = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = KEY.matcher(Files.readString(f));
                while (m.find()) {
                    String key = m.group(1);
                    // Chaves montadas em tempo de execução, ex.: t("likert." + n): basta existir o prefixo.
                    boolean ok = key.endsWith(".")
                            ? pt.stringPropertyNames().stream().anyMatch(k -> k.startsWith(key))
                            : pt.containsKey(key);
                    if (!ok) {
                        missing.add(key);
                    }
                }
            }
        }
        assertTrue(missing.isEmpty(), "Chaves sem tradução: " + missing);
    }

    @Test
    void dynamicKeyFamiliesAreComplete() throws IOException {
        Properties pt = bundle("messages.properties");
        Set<String> missing = new TreeSet<>();
        for (Preferences.Theme th : Preferences.Theme.values()) {
            check(pt, "theme." + th.name(), missing);
        }
        for (int i = 0; i <= 5; i++) {
            check(pt, "likert." + i, missing);
        }
        for (String lang : new String[] {"pt-BR", "en"}) {
            check(pt, "language." + lang, missing);
        }
        for (String step : new String[] {"welcome", "world", "approach", "evaluation", "checklist", "tests",
                "report", "data", "accessibility"}) {
            check(pt, "tutorial." + step + ".title", missing);
            check(pt, "tutorial." + step + ".text", missing);
        }
        assertTrue(missing.isEmpty(), "Chaves sem tradução: " + missing);
    }

    private static void check(Properties p, String key, Set<String> missing) {
        if (!p.containsKey(key)) {
            missing.add(key);
        }
    }

    /** O tutorial não fala de login nem cita ferramentas específicas; a interface usa "ferramentas assistivas". */
    @Test
    void tutorialAndTermsFollowTheProductDecisions() throws IOException {
        Properties pt = bundle("messages.properties");
        String[] toolNames = {"SeeingVR", "UI Accessibility Plugin", "UAP", "Attila Accessibility VR",
            "Universal Accessibility XR"};
        for (String key : pt.stringPropertyNames()) {
            String value = pt.getProperty(key);
            assertTrue(!value.toLowerCase().contains("abordage"), "termo antigo em " + key);
            if (key.startsWith("tutorial.")) {
                assertTrue(!value.toLowerCase().contains("login"), "login citado em " + key);
                for (String name : toolNames) {
                    assertTrue(!value.contains(name), name + " citado em " + key);
                }
            }
        }
        assertEquals("Ferramentas assistivas", pt.getProperty("nav.approaches"));
    }

    @Test
    void allPatternsAreValidMessageFormats() throws IOException {
        for (String file : new String[] {"messages.properties", "messages_en.properties"}) {
            for (Map.Entry<Object, Object> e : bundle(file).entrySet()) {
                String value = (String) e.getValue();
                if (value.contains("{0")) {
                    new MessageFormat(value); // lança exceção se o padrão for inválido
                }
            }
        }
    }

    @Test
    void englishFallsBackToPortugueseForMissingKeys() throws IOException {
        Properties en = bundle("messages_en.properties");
        Properties pt = bundle("messages.properties");
        assertTrue(pt.keySet().containsAll(en.keySet()), "Inglês tem chaves que não existem no padrão");
        I18n.setLanguage("en");
        assertEquals("en", I18n.locale().getLanguage());
        assertEquals("chave.inexistente", I18n.t("chave.inexistente"));
    }

    @Test
    void friendlyErrorMessages() {
        assertTrue(I18n.error(new ValidationException(Map.of("title", "validation.required")))
                .equals(I18n.t("error.validation")));
        String msg = I18n.error(new RuntimeException(new DomainException("error.duplicateParticipant", "P01")));
        assertTrue(msg.startsWith(I18n.t("error.duplicateParticipant")));
        assertTrue(I18n.error(new IllegalStateException()).contains("IllegalStateException"));
    }

    @ParameterizedTest
    @EnumSource(Preferences.Theme.class)
    void themesMeetWcagContrast(Preferences.Theme theme) {
        for (boolean invert : new boolean[] {false, true}) {
            Preferences p = new Preferences();
            p.setTheme(theme);
            p.setInvertColors(invert);
            ThemePalette c = ThemePalette.of(p);
            double min = theme.name().startsWith("HC_") ? 7.0 : 4.5;
            assertTrue(ThemePalette.contrast(c.text(), c.bg()) >= min, theme + " texto/fundo");
            assertTrue(ThemePalette.contrast(c.text(), c.surface()) >= min, theme + " texto/superfície");
        }
    }

    @Test
    void customColorsAndInversion() {
        Preferences p = new Preferences();
        p.setTextColor("#112233");
        p.setBackgroundColor("#FAFAFA");
        ThemePalette c = ThemePalette.of(p);
        assertEquals("#112233", c.text());
        assertEquals("#FAFAFA", c.bg());
        assertEquals(21.0, ThemePalette.contrast("#000000", "#FFFFFF"), 0.01);

        Preferences dark = new Preferences();
        dark.setTheme(Preferences.Theme.LIGHT);
        dark.setInvertColors(true);
        assertTrue(ThemePalette.of(dark).isDarkBackground());
    }

    @Test
    void cssReflectsPreferences() {
        Preferences p = new Preferences();
        p.setFontSize(20);
        p.setZoom(1.5);
        p.setOutlineWidth(2);
        String css = ThemeManager.css(p.normalize());
        assertTrue(css.contains(".root"));
        assertTrue(css.contains("30"), "tamanho efetivo 20 × 1,5 = 30");
    }
}
