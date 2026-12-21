package br.ufsc.egc.attila.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufsc.egc.attila.domain.exception.DomainException;
import br.ufsc.egc.attila.infrastructure.db.Migrations;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** RF07, RF08, RN05, RN06: backup, restauração e desfazer restauração. */
class BackupServiceIntegrationTest extends IntegrationTestBase {

    @Test
    void backupRestoreAndUndo() throws Exception {
        newEvaluation("Antes do backup", newWorld("Mundo A"), null);
        Path folder = Files.createDirectories(tempDir.resolve("backups"));
        Path backup = ctx.backup().backup(folder);
        assertTrue(backup.getFileName().toString().endsWith(BackupService.EXTENSION));

        BackupManifest manifest = ctx.backup().inspect(backup);
        assertEquals(Migrations.CURRENT_VERSION, manifest.schemaVersion());

        newEvaluation("Depois do backup", newWorld("Mundo B"), null);
        assertEquals(2, ctx.evaluations().count());

        Path safety = ctx.backup().restore(backup);
        assertTrue(Files.exists(safety));
        assertEquals(1, ctx.evaluations().count());
        assertEquals(safety, ctx.backup().lastSafetyCopy().orElseThrow());

        ctx.backup().undoLastRestore();
        assertEquals(2, ctx.evaluations().count());
        assertTrue(ctx.backup().safetyCopies().size() >= 1);
    }

    @Test
    void corruptedOrMissingFilesAreRejected() throws Exception {
        Path fake = Files.writeString(tempDir.resolve("falso.attila"), "não é um zip");
        DomainException ex = assertThrows(DomainException.class, () -> ctx.backup().restore(fake));
        assertTrue(ex.messageKey().startsWith("error.restore"));
        assertThrows(DomainException.class, () -> ctx.backup().inspect(tempDir.resolve("sumiu.attila")));
        assertThrows(DomainException.class, () -> ctx.backup().backupTo(tempDir.resolve("nao/existe/x.attila")));
        assertEquals(0, ctx.evaluations().count());
    }

    @Test
    void autoBackupKeepsOnlyTheNewest() {
        Path auto = composition.autoBackupDir();
        // Relógio controlado: cada backup recebe um carimbo de data e hora diferente.
        Instant[] now = {Instant.parse("2026-12-01T10:00:00Z")};
        Clock clock = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now[0];
            }
        };
        BackupService service = new BackupService(ctx.dataStore(), tempDir.resolve("safety"), "1.0.0", clock);
        Path last = null;
        for (int i = 0; i < 4; i++) {
            last = service.autoBackup(auto, 2);
            now[0] = now[0].plusSeconds(60);
        }
        assertEquals(2, service.autoBackups(auto).size());
        assertEquals(last, service.autoBackups(auto).get(0));
        assertThrows(IllegalArgumentException.class, () -> service.autoBackup(auto, 0));
    }
}
