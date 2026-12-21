package br.ufsc.egc.attila.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufsc.egc.attila.domain.exception.DomainException;
import br.ufsc.egc.attila.domain.exception.NotFoundException;
import br.ufsc.egc.attila.domain.exception.ReferencedRecordException;
import br.ufsc.egc.attila.domain.model.ChecklistType;
import br.ufsc.egc.attila.domain.model.Evaluation;
import br.ufsc.egc.attila.domain.model.EvaluationStatus;
import br.ufsc.egc.attila.domain.model.Participant;
import br.ufsc.egc.attila.domain.model.VirtualWorld;
import br.ufsc.egc.attila.domain.model.VisionCondition;
import br.ufsc.egc.attila.domain.repository.EvaluationQuery;
import br.ufsc.egc.attila.domain.repository.EvaluationRow;
import br.ufsc.egc.attila.domain.scoring.EvaluationReport;
import br.ufsc.egc.attila.domain.validation.ValidationException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** UC03–UC07: cadastro, checklists, testes com usuários e relatório, sobre SQLite real. */
class EvaluationServiceIntegrationTest extends IntegrationTestBase {

    @Test
    void savesAndSearchesEvaluations() {
        VirtualWorld w = newWorld("Laboratório Virtual");
        Evaluation e = newEvaluation("Avaliação do laboratório", w, firstApproach());
        assertNotNull(e.id());
        assertEquals(e, ctx.evaluations().get(e.id()));
        assertEquals(1, ctx.evaluations().count());

        List<EvaluationRow> rows = ctx.evaluations().search(
                new EvaluationQuery("laboratório", null, null, EvaluationQuery.SortField.TITLE, true));
        assertEquals(1, rows.size());
        assertEquals("Laboratório Virtual", rows.get(0).virtualWorldName());
        assertTrue(ctx.evaluations().search(
                new EvaluationQuery("inexistente", null, null, null, true)).isEmpty());
        assertTrue(ctx.evaluations().findByUuid(e.uuid()).isPresent());
    }

    @Test
    void rejectsInvalidOrDanglingData() {
        VirtualWorld w = newWorld("Mundo");
        assertThrows(ValidationException.class, () -> ctx.evaluations().save(
                new Evaluation(null, UUID.randomUUID().toString(), "x", w.id(), null, null,
                        EvaluationStatus.DRAFT, null, null, null, null)));
        assertThrows(NotFoundException.class, () -> ctx.evaluations().save(
                new Evaluation(null, UUID.randomUUID().toString(), "Título válido", 9999L, null, null,
                        EvaluationStatus.DRAFT, null, null, null, null)));
        assertThrows(NotFoundException.class, () -> ctx.evaluations().save(
                new Evaluation(null, UUID.randomUUID().toString(), "Título válido", w.id(), 9999L, null,
                        EvaluationStatus.DRAFT, null, null, null, null)));
        assertThrows(NotFoundException.class, () -> ctx.evaluations().get(12345));
    }

    @Test
    void answersAreSavedClearedAndMarkInProgress() {
        Evaluation e = newEvaluation("Checklist", newWorld("Mundo"), null);
        ctx.evaluations().setAnswer(e.id(), ChecklistType.VIRTUAL_WORLD, "TXT-01", 4, "bom contraste");
        ctx.evaluations().setAnswer(e.id(), ChecklistType.VIRTUAL_WORLD, "TXT-02", 1, null);
        assertEquals(4, ctx.evaluations().answers(e.id(), ChecklistType.VIRTUAL_WORLD).get("TXT-01"));
        assertEquals(EvaluationStatus.IN_PROGRESS, ctx.evaluations().get(e.id()).status());

        ctx.evaluations().setAnswer(e.id(), ChecklistType.VIRTUAL_WORLD, "TXT-01", null, null);
        assertEquals(1, ctx.evaluations().entries(e.id(), ChecklistType.VIRTUAL_WORLD).size());

        DomainException unknown = assertThrows(DomainException.class, () ->
                ctx.evaluations().setAnswer(e.id(), ChecklistType.VIRTUAL_WORLD, "XXX-99", 3, null));
        assertEquals("error.unknownCriterion", unknown.messageKey());
        assertThrows(IllegalArgumentException.class,
                () -> ctx.evaluations().answers(e.id(), ChecklistType.USER_TEST));
    }

    @Test
    void participantsGetAnonymousCodesAndScores() {
        Evaluation e = newEvaluation("Testes com usuários", newWorld("Mundo"), null);
        Participant p1 = ctx.evaluations().addParticipant(e.id(), VisionCondition.LOW_VISION, null);
        Participant p2 = ctx.evaluations().addParticipant(e.id(), VisionCondition.BLINDNESS, "leitor de tela");
        assertEquals("P01", p1.code());
        assertEquals("P02", p2.code());

        DomainException dup = assertThrows(DomainException.class, () -> ctx.evaluations()
                .saveParticipant(new Participant(null, e.id(), "p01", VisionCondition.NONE, null)));
        assertEquals("error.duplicateParticipant", dup.messageKey());

        ctx.evaluations().setParticipantAnswer(e.id(), p1.id(), "TXT-01", 5, null);
        ctx.evaluations().setParticipantAnswer(e.id(), p2.id(), "TXT-01", 1, null);
        assertEquals(5, ctx.evaluations().participantAnswers(p1.id()).get("TXT-01"));

        ctx.evaluations().deleteParticipant(e.id(), p1.id());
        assertEquals("P01", ctx.evaluations().nextParticipantCode(e.id()));
        ctx.evaluations().setParticipantAnswer(e.id(), p2.id(), "TXT-01", null, null);
        assertTrue(ctx.evaluations().participantEntries(p2.id()).isEmpty());
    }

    @Test
    void reportCombinesAllPhases() {
        Evaluation e = newEvaluation("Relatório", newWorld("Mundo"), firstApproach());
        ctx.evaluations().setAnswer(e.id(), ChecklistType.ASSISTIVE_APPROACH, "TXT-01", 5, null);
        ctx.evaluations().setAnswer(e.id(), ChecklistType.VIRTUAL_WORLD, "TXT-01", 0, null);
        Participant p = ctx.evaluations().addParticipant(e.id(), VisionCondition.MILD, null);
        ctx.evaluations().setParticipantAnswer(e.id(), p.id(), "TXT-01", 5, null);

        EvaluationReport report = ctx.evaluations().report(e.id());
        assertTrue(report.phase(ChecklistType.ASSISTIVE_APPROACH).orElseThrow().hasData());
        assertTrue(report.phase(ChecklistType.USER_TEST).orElseThrow().hasData());
        assertFalse(report.recommendations().isEmpty());

        ReportData data = ctx.evaluations().reportData(e.id());
        assertEquals("Mundo", data.world().name());
        assertEquals(1, data.participants().size());
    }

    @Test
    void deleteCascadesAndUnblocksWorld() {
        VirtualWorld w = newWorld("Mundo referenciado");
        Evaluation e = newEvaluation("Avaliação", w, null);
        ctx.evaluations().setAnswer(e.id(), ChecklistType.VIRTUAL_WORLD, "TXT-01", 3, null);
        assertEquals(1, ctx.worlds().usage(w.id()));
        assertThrows(ReferencedRecordException.class, () -> ctx.worlds().delete(w.id()));

        ctx.evaluations().delete(e.id());
        ctx.worlds().delete(w.id());
        assertThrows(NotFoundException.class, () -> ctx.worlds().get(w.id()));
    }
}
