package br.ufsc.egc.attila.application;

import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufsc.egc.attila.domain.model.ChecklistType;
import br.ufsc.egc.attila.domain.model.Evaluation;
import br.ufsc.egc.attila.domain.model.Participant;
import br.ufsc.egc.attila.domain.model.VisionCondition;
import br.ufsc.egc.attila.domain.repository.EvaluationQuery;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** RF09: relatório final e lista de avaliações exportados em PDF. */
class PdfReportIntegrationTest extends IntegrationTestBase {

    private static boolean isPdf(Path file) throws Exception {
        byte[] head = new byte[5];
        try (var in = Files.newInputStream(file)) {
            in.read(head);
        }
        return new String(head).equals("%PDF-");
    }

    @Test
    void writesReportAndListPdf() throws Exception {
        Evaluation e = newEvaluation("Avaliação em PDF", newWorld("Mundo PDF"), firstApproach());
        ctx.evaluations().setAnswer(e.id(), ChecklistType.VIRTUAL_WORLD, "TXT-01", 2, "baixo contraste");
        ctx.evaluations().setAnswer(e.id(), ChecklistType.ASSISTIVE_APPROACH, "TXT-01", 5, null);
        Participant p = ctx.evaluations().addParticipant(e.id(), VisionCondition.BLINDNESS, null);
        ctx.evaluations().setParticipantAnswer(e.id(), p.id(), "TXT-01", 1, null);

        Path report = tempDir.resolve("relatorio.pdf");
        ctx.pdf().writeReport(ctx.evaluations().reportData(e.id()), report);
        assertTrue(Files.size(report) > 1000);
        assertTrue(isPdf(report));

        Path list = tempDir.resolve("lista.pdf");
        ctx.pdf().writeList(ctx.evaluations().search(EvaluationQuery.all()), list);
        assertTrue(isPdf(list));
    }
}
