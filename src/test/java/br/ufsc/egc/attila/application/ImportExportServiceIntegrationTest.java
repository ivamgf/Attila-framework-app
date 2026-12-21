package br.ufsc.egc.attila.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufsc.egc.attila.Composition;
import br.ufsc.egc.attila.application.io.ImportItem;
import br.ufsc.egc.attila.application.io.ImportSummary;
import br.ufsc.egc.attila.domain.exception.DomainException;
import br.ufsc.egc.attila.domain.model.ChecklistType;
import br.ufsc.egc.attila.domain.model.Evaluation;
import br.ufsc.egc.attila.domain.model.Participant;
import br.ufsc.egc.attila.domain.model.VisionCondition;
import br.ufsc.egc.attila.domain.repository.EvaluationQuery;
import br.ufsc.egc.attila.infrastructure.config.AppPaths;
import br.ufsc.egc.attila.ui.AppContext;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** UC08 / RF05, RF06, RN04: exportação e importação de avaliações. */
class ImportExportServiceIntegrationTest extends IntegrationTestBase {

    private Evaluation sample() {
        Evaluation e = newEvaluation("Avaliação exportada", newWorld("Mundo exportado"), firstApproach());
        ctx.evaluations().setAnswer(e.id(), ChecklistType.VIRTUAL_WORLD, "TXT-01", 4, "nota");
        ctx.evaluations().setAnswer(e.id(), ChecklistType.ASSISTIVE_APPROACH, "IMG-01", 2, null);
        Participant p = ctx.evaluations().addParticipant(e.id(), VisionCondition.LOW_VISION, null);
        ctx.evaluations().setParticipantAnswer(e.id(), p.id(), "TXT-01", 3, null);
        return e;
    }

    @Test
    void jsonRoundTripIntoAnotherDatabase() throws Exception {
        Evaluation e = sample();
        Path file = tempDir.resolve("export.json");
        assertEquals(1, ctx.importExport().exportJson(List.of(e.id()), file, "1.0.0"));

        try (Composition other = Composition.create(new AppPaths(tempDir.resolve("other")))) {
            AppContext o = other.context();
            List<ImportItem> preview = o.importExport().preview(file);
            assertEquals(1, preview.size());
            assertEquals(ImportItem.Action.NEW, preview.get(0).action());

            ImportSummary summary = o.importExport().apply(preview, false);
            assertEquals(1, summary.inserted());
            Evaluation imported = o.evaluations().findByUuid(e.uuid()).orElseThrow();
            assertEquals("Avaliação exportada", imported.title());
            assertEquals(4, o.evaluations().answers(imported.id(), ChecklistType.VIRTUAL_WORLD).get("TXT-01"));
            assertEquals(1, o.evaluations().participants(imported.id()).size());
            assertEquals(1, o.worlds().list("Mundo exportado").size());

            // RN04: reimportar sem substituir ignora; com substituição atualiza.
            List<ImportItem> again = o.importExport().preview(file);
            assertEquals(ImportItem.Action.EXISTING, again.get(0).action());
            assertEquals(1, o.importExport().apply(again, false).ignored());
            assertEquals(1, o.importExport().apply(again, true).updated());
            assertEquals(1, o.evaluations().participants(imported.id()).size());
            assertEquals(1, o.evaluations().count());
        }
    }

    @Test
    void csvExportAndImport() throws Exception {
        sample();
        Path file = tempDir.resolve("resumo.csv");
        assertEquals(1, ctx.importExport().exportCsv(ctx.evaluations().search(EvaluationQuery.all()), file));
        String text = Files.readString(file);
        assertTrue(text.contains("Avaliação exportada"));

        try (Composition other = Composition.create(new AppPaths(tempDir.resolve("csv")))) {
            List<ImportItem> items = other.context().importExport().preview(file);
            assertEquals(1, other.context().importExport().apply(items, false).inserted());
        }
    }

    @Test
    void invalidRowsAreListedWithReason() {
        String csv = "title;virtual_world;status;uuid\n"
                + "Avaliação boa;Mundo novo;DRAFT;\n"
                + "x;Mundo novo;DRAFT;\n"
                + "Outra avaliação;Mundo novo;QUALQUER;nao-e-uuid\n";
        List<ImportItem> items = ctx.importExport().previewCsv(csv);
        assertEquals(3, items.size());
        assertTrue(items.get(0).valid());
        assertEquals(ImportItem.Action.INVALID, items.get(1).action());
        assertTrue(items.get(2).issues().stream().anyMatch(i -> i.messageKey().equals("import.issue.uuid")));
        assertTrue(items.get(2).issues().stream().anyMatch(i -> i.messageKey().equals("import.issue.status")));

        ImportSummary summary = ctx.importExport().apply(items, false);
        assertEquals(1, summary.inserted());
        assertEquals(2, summary.invalid().size());
    }

    @Test
    void rejectsBadFiles() {
        DomainException header = assertThrows(DomainException.class,
                () -> ctx.importExport().previewCsv("nome;mundo\na;b\n"));
        assertEquals("error.import.header", header.messageKey());
        assertThrows(DomainException.class, () -> ctx.importExport().previewJson("{ quebrado"));
        assertThrows(DomainException.class, () -> ctx.importExport().preview(tempDir.resolve("nao-existe.json")));
    }
}
