package br.ufsc.egc.attila.application;

import br.ufsc.egc.attila.Composition;
import br.ufsc.egc.attila.domain.model.AssistiveApproach;
import br.ufsc.egc.attila.domain.model.Evaluation;
import br.ufsc.egc.attila.domain.model.EvaluationStatus;
import br.ufsc.egc.attila.domain.model.VirtualWorld;
import br.ufsc.egc.attila.infrastructure.config.AppPaths;
import br.ufsc.egc.attila.ui.AppContext;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

/**
 * Base dos testes de integração: monta o sistema completo sobre um banco SQLite temporário,
 * igual ao usado em produção (sem mocks).
 */
abstract class IntegrationTestBase {

    @TempDir
    Path tempDir;

    Composition composition;
    AppContext ctx;

    @BeforeEach
    void openDatabase() {
        composition = Composition.create(new AppPaths(tempDir.resolve("data")));
        ctx = composition.context();
    }

    @AfterEach
    void closeDatabase() {
        // Fecha a conexão para o Windows liberar os arquivos da pasta temporária.
        composition.close();
    }

    VirtualWorld newWorld(String name) {
        return ctx.worlds().save(new VirtualWorld(null, UUID.randomUUID().toString(), name, "OpenSimulator",
                "https://exemplo.org/" + name.replace(' ', '-'), "Ensino de física", "Mundo de teste", null, null));
    }

    /** Ferramenta assistiva cadastrada pelo próprio teste (o sistema não pré-cadastra nenhuma). */
    AssistiveApproach firstApproach() {
        return ctx.approaches().list("").stream().findFirst().orElseGet(() -> ctx.approaches().save(
                new AssistiveApproach(null, UUID.randomUUID().toString(), "Ferramenta de teste", "Fornecedor",
                        "Plugin", null, null, null, null)));
    }

    Evaluation newEvaluation(String title, VirtualWorld world, AssistiveApproach approach) {
        return ctx.evaluations().save(new Evaluation(null, UUID.randomUUID().toString(), title, world.id(),
                approach == null ? null : approach.id(), "Avaliador", EvaluationStatus.DRAFT,
                "notas", null, null, null));
    }
}
