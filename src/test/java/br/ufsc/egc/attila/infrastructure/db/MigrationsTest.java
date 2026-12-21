package br.ufsc.egc.attila.infrastructure.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.ufsc.egc.attila.Composition;
import br.ufsc.egc.attila.domain.exception.ReferencedRecordException;
import br.ufsc.egc.attila.domain.model.AssistiveApproach;
import br.ufsc.egc.attila.domain.model.Evaluation;
import br.ufsc.egc.attila.domain.model.EvaluationStatus;
import br.ufsc.egc.attila.domain.model.VirtualWorld;
import br.ufsc.egc.attila.infrastructure.config.AppPaths;
import br.ufsc.egc.attila.ui.AppContext;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** RD03 / RNF08: o esquema é criado e atualizado automaticamente na abertura. */
class MigrationsTest {

    @TempDir
    Path dir;

    @Test
    void createsSchemaAndIsIdempotent() {
        Path file = dir.resolve("attila.db");
        try (Database db = new Database(file)) {
            assertEquals(Migrations.CURRENT_VERSION, Migrations.migrate(db));
            assertEquals(Migrations.CURRENT_VERSION, Migrations.migrate(db));
            assertEquals(Migrations.CURRENT_VERSION, Migrations.version(db));
        }
    }

    @Test
    void rejectsDatabaseFromNewerVersion() {
        Path file = dir.resolve("attila.db");
        try (Database db = new Database(file)) {
            Migrations.migrate(db);
            db.call(c -> {
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO schema_version (version, script, installed_on) VALUES (99, 'futuro', 'x')")) {
                    return ps.executeUpdate();
                }
            });
        }
        try (Database db = new Database(file)) {
            SchemaVersionException ex = assertThrows(SchemaVersionException.class, () -> Migrations.migrate(db));
            assertEquals(99, ex.found());
        }
    }

    @Test
    void seedsApproachesAndProtectsReferencedOnes() {
        try (Composition comp = Composition.create(new AppPaths(dir))) {
            AppContext ctx = comp.context();
            assertFalse(ctx.approaches().list("").isEmpty(), "abordagens iniciais (V2)");
            assertEquals(Migrations.CURRENT_VERSION, ctx.dataStore().schemaVersion());

            AssistiveApproach a = ctx.approaches().save(new AssistiveApproach(null, UUID.randomUUID().toString(),
                    "Leitor de tela de teste", "Fornecedor", "Áudio", null, null, null, null));
            VirtualWorld w = ctx.worlds().save(new VirtualWorld(null, UUID.randomUUID().toString(), "Mundo",
                    "Plataforma", null, null, null, null, null));
            ctx.evaluations().save(new Evaluation(null, UUID.randomUUID().toString(), "Avaliação", w.id(), a.id(),
                    null, EvaluationStatus.DRAFT, null, null, null, null));
            assertEquals(1, ctx.approaches().usage(a.id()));
            assertThrows(ReferencedRecordException.class, () -> ctx.approaches().delete(a.id()));
            assertEquals(1, ctx.approaches().list("teste").size());
        }
    }
}
