package br.ufsc.egc.attila.infrastructure.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import java.sql.ResultSet;
import java.sql.Statement;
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
    void startsWithoutPreRegisteredToolsAndProtectsReferencedOnes() {
        try (Composition comp = Composition.create(new AppPaths(dir))) {
            AppContext ctx = comp.context();
            assertTrue(ctx.approaches().list("").isEmpty(), "nenhuma ferramenta assistiva pré-cadastrada");
            assertEquals(Migrations.CURRENT_VERSION, ctx.dataStore().schemaVersion());

            AssistiveApproach a = ctx.approaches().save(new AssistiveApproach(null, UUID.randomUUID().toString(),
                    "Ferramenta de teste", "Fornecedor", "Áudio", null, null, null, null));
            VirtualWorld w = ctx.worlds().save(new VirtualWorld(null, UUID.randomUUID().toString(), "Mundo",
                    "Plataforma", null, null, null, null, null));
            ctx.evaluations().save(new Evaluation(null, UUID.randomUUID().toString(), "Avaliação", w.id(), a.id(),
                    null, EvaluationStatus.DRAFT, null, null, null, null));
            assertEquals(1, ctx.approaches().usage(a.id()));
            assertThrows(ReferencedRecordException.class, () -> ctx.approaches().delete(a.id()));
            assertEquals(1, ctx.approaches().list("teste").size());
        }
    }

    /** V3: bancos de versões antigas perdem as ferramentas pré-cadastradas que não estão em uso. */
    @Test
    void removesFormerlySeededToolsUnlessUsed() {
        Path file = dir.resolve("antigo.db");
        try (Database db = new Database(file)) {
            Migrations.migrate(db);
            db.call(c -> {
                try (Statement st = c.createStatement()) {
                    // simula um banco na versão 2 antiga, com as 4 ferramentas pré-cadastradas
                    st.execute("DELETE FROM schema_version WHERE version = 3");
                    for (int i = 1; i <= 4; i++) {
                        st.execute("INSERT INTO assistive_approaches (uuid, name, created_at, updated_at) VALUES "
                                + "('7b3c3f8e-1d2a-4e55-9a0f-0a1b2c3d4e0" + i + "', 'Antiga " + i + "', 'x', 'x')");
                    }
                    st.execute("INSERT INTO virtual_worlds (uuid, name, platform, created_at, updated_at) "
                            + "VALUES ('w-1', 'Mundo', 'Plataforma', 'x', 'x')");
                    st.execute("INSERT INTO evaluations (uuid, title, virtual_world_id, approach_id, status, created_at, updated_at) "
                            + "SELECT 'e-1', 'Avaliação', w.id, a.id, 'DRAFT', 'x', 'x' FROM virtual_worlds w, assistive_approaches a "
                            + "WHERE a.uuid = '7b3c3f8e-1d2a-4e55-9a0f-0a1b2c3d4e02'");
                }
                return null;
            });
            assertEquals(3, Migrations.migrate(db));
            int remaining = db.call(c -> {
                try (Statement st = c.createStatement();
                     ResultSet rs = st.executeQuery("SELECT name FROM assistive_approaches")) {
                    rs.next();
                    assertEquals("Antiga 2", rs.getString(1), "a ferramenta usada em avaliação é mantida");
                    return rs.next() ? 2 : 1;
                }
            });
            assertEquals(1, remaining);
        }
    }
}
