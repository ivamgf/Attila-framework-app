package br.ufsc.egc.attila.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Recuperação após fechamento inesperado (RF11/UC10).
 *
 * <p>Na abertura cria um arquivo de sessão, removido no fechamento normal. Se ele existir na
 * próxima abertura, houve fechamento inesperado. Formulários em edição gravam rascunhos
 * (não confirmados) que podem ser recuperados.</p>
 */
public class RecoveryService {

    private static final Logger LOG = LoggerFactory.getLogger(RecoveryService.class);

    private final Path lockFile;
    private final Path draftsDir;
    private final ObjectMapper json = new ObjectMapper();
    private boolean uncleanShutdown;

    public RecoveryService(Path lockFile, Path draftsDir) {
        this.lockFile = lockFile;
        this.draftsDir = draftsDir;
    }

    /** Inicia a sessão. Devolve {@code true} se a sessão anterior terminou de forma inesperada. */
    public boolean startSession() {
        uncleanShutdown = Files.exists(lockFile);
        try {
            Files.createDirectories(draftsDir);
            Files.writeString(lockFile, Instant.now().toString());
        } catch (IOException e) {
            LOG.warn("Não foi possível criar o arquivo de sessão: {}", e.getMessage());
        }
        if (uncleanShutdown) {
            LOG.warn("Fechamento inesperado detectado na sessão anterior");
        }
        return uncleanShutdown;
    }

    public boolean wasUncleanShutdown() {
        return uncleanShutdown;
    }

    /** Fechamento normal. */
    public void endSession() {
        try {
            Files.deleteIfExists(lockFile);
        } catch (IOException e) {
            LOG.warn("Não foi possível remover o arquivo de sessão: {}", e.getMessage());
        }
    }

    /** Rascunho de um formulário em edição. */
    public record Draft(String key, String title, String savedAt, Map<String, String> fields) {
    }

    public void saveDraft(String key, String title, Map<String, String> fields) {
        try {
            // A pasta pode não existir se o rascunho for gravado antes de startSession().
            Files.createDirectories(draftsDir);
            Path tmp = draftFile(key).resolveSibling(safe(key) + ".tmp");
            json.writeValue(tmp.toFile(), new Draft(key, title, Instant.now().toString(), fields));
            Files.move(tmp, draftFile(key), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOG.warn("Falha ao gravar rascunho: {}", e.getMessage());
        }
    }

    public void discardDraft(String key) {
        try {
            Files.deleteIfExists(draftFile(key));
        } catch (IOException e) {
            LOG.warn("Falha ao remover rascunho: {}", e.getMessage());
        }
    }

    public Optional<Draft> draft(String key) {
        Path f = draftFile(key);
        if (!Files.exists(f)) {
            return Optional.empty();
        }
        try {
            return Optional.of(json.readValue(f.toFile(), new TypeReference<Draft>() { }));
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    public List<Draft> drafts() {
        List<Draft> list = new ArrayList<>();
        if (!Files.isDirectory(draftsDir)) {
            return list;
        }
        try (Stream<Path> s = Files.list(draftsDir)) {
            s.filter(p -> p.toString().endsWith(".json")).forEach(p -> {
                try {
                    list.add(json.readValue(p.toFile(), Draft.class));
                } catch (IOException e) {
                    LOG.warn("Rascunho ilegível ignorado");
                }
            });
        } catch (IOException e) {
            LOG.warn("Falha ao listar rascunhos: {}", e.getMessage());
        }
        return list;
    }

    private Path draftFile(String key) {
        return draftsDir.resolve(safe(key) + ".json");
    }

    private static String safe(String key) {
        return key.replaceAll("[^A-Za-z0-9_-]", "_");
    }
}
