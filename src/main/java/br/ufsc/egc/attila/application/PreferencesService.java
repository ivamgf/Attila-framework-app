package br.ufsc.egc.attila.application;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Carrega e grava as preferências locais (RF10); avisa os interessados a cada mudança (UC09). */
public class PreferencesService {

    private static final Logger LOG = LoggerFactory.getLogger(PreferencesService.class);

    private final Path file;
    private final ObjectMapper json = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    private final List<Consumer<Preferences>> listeners = new ArrayList<>();
    private Preferences current;

    public PreferencesService(Path file) {
        this.file = file;
        this.current = load();
    }

    private Preferences load() {
        if (Files.exists(file)) {
            try {
                return json.readValue(file.toFile(), Preferences.class).normalize();
            } catch (IOException e) {
                LOG.warn("Preferências inválidas; usando os padrões");
            }
        }
        return new Preferences().normalize();
    }

    /** Cópia das preferências atuais. */
    public Preferences get() {
        return current.copy();
    }

    /** Aplica, grava imediatamente e notifica os ouvintes. */
    public void update(Preferences prefs) {
        current = prefs.copy().normalize();
        save();
        listeners.forEach(l -> l.accept(get()));
    }

    /** Volta aos padrões, mantendo a geometria da janela. */
    public void reset() {
        Preferences d = new Preferences().normalize();
        d.setTutorialSeen(current.isTutorialSeen());
        d.setDefaultFolder(current.getDefaultFolder());
        update(d);
    }

    public void save() {
        try {
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            json.writeValue(tmp.toFile(), current);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            LOG.error("Falha ao gravar preferências: {}", e.getMessage());
        }
    }

    public void addListener(Consumer<Preferences> listener) {
        listeners.add(listener);
    }
}
