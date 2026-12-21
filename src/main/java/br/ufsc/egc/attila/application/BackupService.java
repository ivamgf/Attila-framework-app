package br.ufsc.egc.attila.application;

import br.ufsc.egc.attila.domain.exception.DomainException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Backup (RF08/UC07) e restauração (RF09/UC08).
 *
 * <p>O backup é um único arquivo {@code .attila} (zip) com o banco e um manifesto com a versão
 * do esquema. Antes de restaurar, uma cópia dos dados atuais é gerada automaticamente (RN05),
 * permitindo desfazer a restauração. Backups de versão anterior são migrados; os de versão mais
 * nova são recusados (RN06). Em caso de falha, os dados atuais não são alterados.</p>
 */
public class BackupService {

    public static final String EXTENSION = ".attila";
    static final String DB_ENTRY = "attila.db";
    static final String MANIFEST_ENTRY = "manifest.json";
    static final String AUTO_PREFIX = "attila-auto-";
    private static final Logger LOG = LoggerFactory.getLogger(BackupService.class);
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final DataStore store;
    private final Path safetyDir;
    private final String appVersion;
    private final Clock clock;
    private final ObjectMapper json = new ObjectMapper().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    private Path lastSafetyCopy;

    public BackupService(DataStore store, Path safetyDir, String appVersion, Clock clock) {
        this.store = store;
        this.safetyDir = safetyDir;
        this.appVersion = appVersion;
        this.clock = clock;
    }

    /** Gera o backup na pasta escolhida; o nome leva data e hora (UC07). */
    public Path backup(Path folder) {
        String name = "attila-backup-" + LocalDateTime.now(clock).format(STAMP) + EXTENSION;
        return backupTo(folder.resolve(name));
    }

    /**
     * Backup automático (ex.: ao fechar o sistema): grava em {@code folder} e mantém só os
     * {@code keep} arquivos automáticos mais recentes.
     */
    public Path autoBackup(Path folder, int keep) {
        if (keep < 1) {
            throw new IllegalArgumentException("keep deve ser >= 1");
        }
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            throw new DomainException("error.backup.folder", "Não foi possível criar " + folder, e);
        }
        String name = AUTO_PREFIX + LocalDateTime.now(clock).format(STAMP) + EXTENSION;
        Path created = backupTo(folder.resolve(name));
        List<Path> autos = autoBackups(folder);
        for (int i = keep; i < autos.size(); i++) {
            deleteQuietly(autos.get(i));
        }
        return created;
    }

    /** Backups automáticos da pasta, do mais recente para o mais antigo. */
    public List<Path> autoBackups(Path folder) {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> s = Files.list(folder)) {
            return s.filter(p -> {
                String n = p.getFileName().toString();
                return n.startsWith(AUTO_PREFIX) && n.endsWith(EXTENSION);
            }).sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed()).toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    public Path backupTo(Path target) {
        Path tmpDb = null;
        Path tmpZip = null;
        try {
            Path folder = target.toAbsolutePath().getParent();
            if (folder == null || !Files.isDirectory(folder)) {
                throw new DomainException("error.backup.folder", "Pasta de destino inexistente");
            }
            if (!Files.isWritable(folder)) {
                throw new DomainException("error.backup.permission", "Sem permissão de escrita em " + folder);
            }
            tmpDb = Files.createTempFile("attila-backup-", ".db");
            Files.delete(tmpDb);
            store.copyTo(tmpDb);
            long needed = Files.size(tmpDb) + 64 * 1024;
            if (Files.getFileStore(folder).getUsableSpace() < needed) {
                throw new DomainException("error.backup.space", "Espaço insuficiente em " + folder);
            }
            tmpZip = folder.resolve(target.getFileName() + ".part");
            try (OutputStream out = Files.newOutputStream(tmpZip); ZipOutputStream zip = new ZipOutputStream(out)) {
                zip.putNextEntry(new ZipEntry(MANIFEST_ENTRY));
                zip.write(json.writeValueAsBytes(new BackupManifest("Attila Framework App", appVersion,
                        store.schemaVersion(), Instant.now(clock).toString())));
                zip.closeEntry();
                zip.putNextEntry(new ZipEntry(DB_ENTRY));
                Files.copy(tmpDb, zip);
                zip.closeEntry();
            }
            Files.move(tmpZip, target, StandardCopyOption.REPLACE_EXISTING);
            LOG.info("Backup gerado");
            return target;
        } catch (AccessDeniedException e) {
            throw new DomainException("error.backup.permission", "Sem permissão de escrita: " + e.getFile(), e);
        } catch (FileSystemException e) {
            throw new DomainException("error.backup.io", "Falha ao gravar o backup: " + e.getReason(), e);
        } catch (IOException e) {
            throw new DomainException("error.backup.io", "Falha ao gravar o backup: " + e.getMessage(), e);
        } finally {
            deleteQuietly(tmpDb);
            deleteQuietly(tmpZip);
        }
    }

    /** Lê o manifesto e valida o backup sem alterar nada. */
    public BackupManifest inspect(Path backupFile) {
        Path tmp = null;
        try {
            Extracted x = extract(backupFile);
            tmp = x.db;
            int version = store.inspect(x.db);
            if (version > store.supportedSchemaVersion() || x.manifest.schemaVersion() > store.supportedSchemaVersion()) {
                throw new DomainException("error.newerVersion",
                        "Backup da versão " + version + "; atualize o sistema para restaurá-lo.");
            }
            return x.manifest;
        } finally {
            deleteQuietly(tmp);
        }
    }

    /**
     * Restaura o backup. Gera antes a cópia de segurança dos dados atuais (RN05).
     *
     * @return caminho da cópia de segurança, usada para desfazer
     */
    public Path restore(Path backupFile) {
        Path tmp = null;
        try {
            Extracted x = extract(backupFile);
            tmp = x.db;
            int version = store.inspect(x.db);
            if (version > store.supportedSchemaVersion() || x.manifest.schemaVersion() > store.supportedSchemaVersion()) {
                throw new DomainException("error.newerVersion",
                        "Backup da versão " + version + "; atualize o sistema para restaurá-lo.");
            }
            Files.createDirectories(safetyDir);
            Path safety = backupTo(safetyDir.resolve("pre-restore-" + LocalDateTime.now(clock).format(STAMP)
                    + "-" + System.nanoTime() % 100000 + EXTENSION));
            store.replaceWith(x.db);
            lastSafetyCopy = safety;
            LOG.info("Backup restaurado; cópia de segurança gerada");
            return safety;
        } catch (IOException e) {
            throw new DomainException("error.restore", "Falha na restauração: " + e.getMessage(), e);
        } finally {
            deleteQuietly(tmp);
        }
    }

    /** Desfaz a última restauração voltando à cópia de segurança. */
    public void undoLastRestore() {
        Path safety = lastSafetyCopy().orElseThrow(
                () -> new DomainException("error.restore.noUndo", "Não há restauração para desfazer"));
        restore(safety);
        lastSafetyCopy = null;
    }

    /** Cópia de segurança mais recente (da sessão ou, se não houver, da pasta). */
    public Optional<Path> lastSafetyCopy() {
        if (lastSafetyCopy != null && Files.exists(lastSafetyCopy)) {
            return Optional.of(lastSafetyCopy);
        }
        return safetyCopies().stream().findFirst();
    }

    public List<Path> safetyCopies() {
        if (!Files.isDirectory(safetyDir)) {
            return List.of();
        }
        try (Stream<Path> s = Files.list(safetyDir)) {
            return s.filter(p -> p.getFileName().toString().startsWith("pre-restore-"))
                    .sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed())
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private Extracted extract(Path backupFile) {
        if (!Files.isRegularFile(backupFile)) {
            throw new DomainException("error.restore.missing", "Arquivo de backup não encontrado");
        }
        BackupManifest manifest = null;
        Path db = null;
        try (InputStream in = Files.newInputStream(backupFile); ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (MANIFEST_ENTRY.equals(entry.getName())) {
                    manifest = json.readValue(zip.readAllBytes(), BackupManifest.class);
                } else if (DB_ENTRY.equals(entry.getName())) {
                    db = Files.createTempFile("attila-restore-", ".db");
                    Files.copy(zip, db, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } catch (ZipException e) {
            deleteQuietly(db);
            throw new DomainException("error.restore.corrupted", "Arquivo de backup corrompido", e);
        } catch (IOException e) {
            deleteQuietly(db);
            throw new DomainException("error.restore.corrupted", "Arquivo de backup corrompido: " + e.getMessage(), e);
        }
        if (manifest == null || db == null) {
            deleteQuietly(db);
            throw new DomainException("error.restore.corrupted", "Arquivo de backup incompleto ou inválido");
        }
        return new Extracted(manifest, db);
    }

    private static void deleteQuietly(Path p) {
        if (p != null) {
            try {
                Files.deleteIfExists(p);
            } catch (IOException ignored) {
                // arquivo temporário: será removido pelo sistema operacional
            }
        }
    }

    private record Extracted(BackupManifest manifest, Path db) {
    }
}
