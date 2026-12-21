package br.ufsc.egc.attila.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** RF10/UC09: preferências mantidas ao reabrir o sistema. */
class PreferencesServiceTest {

    @TempDir
    Path dir;

    @Test
    void defaultsWhenFileIsMissing() {
        Preferences p = new PreferencesService(dir.resolve("prefs.json")).get();
        assertEquals(Preferences.Theme.LIGHT, p.getTheme());
        assertEquals("pt-BR", p.getLanguage());
        assertEquals(14, p.getFontSize());
    }

    @Test
    void updatePersistsAndNotifies() {
        Path file = dir.resolve("prefs.json");
        PreferencesService s = new PreferencesService(file);
        List<Preferences> seen = new ArrayList<>();
        s.addListener(seen::add);
        Preferences p = s.get();
        p.setTheme(Preferences.Theme.HC_YELLOW_BLUE);
        p.setFontFamily("OpenDyslexic");
        p.setZoom(1.5);
        p.setDefaultFolder(dir.toString());
        s.update(p);

        assertEquals(1, seen.size());
        assertTrue(Files.exists(file));
        Preferences reloaded = new PreferencesService(file).get();
        assertEquals(Preferences.Theme.HC_YELLOW_BLUE, reloaded.getTheme());
        assertEquals("OpenDyslexic", reloaded.getFontFamily());
        assertEquals(1.5, reloaded.getZoom());
        assertEquals(dir.toString(), reloaded.getDefaultFolder());
    }

    @Test
    void getReturnsDefensiveCopy() {
        PreferencesService s = new PreferencesService(dir.resolve("prefs.json"));
        Preferences a = s.get();
        a.setFontSize(30);
        assertNotSame(a, s.get());
        assertEquals(14, s.get().getFontSize());
    }

    @Test
    void corruptedFileFallsBackToDefaults() throws Exception {
        Path file = dir.resolve("prefs.json");
        Files.writeString(file, "{ isto não é json");
        assertEquals(Preferences.Theme.LIGHT, new PreferencesService(file).get().getTheme());
    }

    @Test
    void normalizeClampsValues() {
        Preferences p = new Preferences();
        p.setFontSize(99);
        p.setZoom(0.1);
        p.setLineSpacing(-3);
        p.setOutlineWidth(Double.NaN);
        p.setOutlineColor("vermelho");
        p.setTextColor("#12");
        p.setTheme(null);
        p.setLanguage(" ");
        p.normalize();
        assertEquals(32, p.getFontSize());
        assertEquals(0.75, p.getZoom());
        assertEquals(0, p.getLineSpacing());
        assertEquals(0, p.getOutlineWidth());
        assertEquals("#000000", p.getOutlineColor());
        assertNull(p.getTextColor());
        assertEquals(Preferences.Theme.LIGHT, p.getTheme());
        assertEquals("pt-BR", p.getLanguage());
        assertEquals(32 * 0.75, p.effectiveFontSize(), 1e-9);
    }

    @Test
    void resetKeepsTutorialFlagAndFolder() {
        PreferencesService s = new PreferencesService(dir.resolve("prefs.json"));
        Preferences p = s.get();
        p.setTutorialSeen(true);
        p.setDefaultFolder("C:/dados");
        p.setTheme(Preferences.Theme.DARK);
        s.update(p);
        s.reset();
        assertTrue(s.get().isTutorialSeen());
        assertEquals("C:/dados", s.get().getDefaultFolder());
        assertEquals(Preferences.Theme.LIGHT, s.get().getTheme());
    }

    @Test
    void colorValidation() {
        assertTrue(Preferences.isColor("#A1b2C3"));
        assertFalse(Preferences.isColor("A1B2C3"));
        assertFalse(Preferences.isColor(null));
    }
}
