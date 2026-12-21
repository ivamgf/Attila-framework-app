package br.ufsc.egc.attila.application;

import br.ufsc.egc.attila.domain.exception.DomainException;
import br.ufsc.egc.attila.domain.exception.NotFoundException;
import br.ufsc.egc.attila.domain.model.AssistiveApproach;
import br.ufsc.egc.attila.domain.model.ChecklistType;
import br.ufsc.egc.attila.domain.model.CriteriaCatalog;
import br.ufsc.egc.attila.domain.model.Evaluation;
import br.ufsc.egc.attila.domain.model.EvaluationStatus;
import br.ufsc.egc.attila.domain.model.Participant;
import br.ufsc.egc.attila.domain.model.ScoreEntry;
import br.ufsc.egc.attila.domain.model.VirtualWorld;
import br.ufsc.egc.attila.domain.model.VisionCondition;
import br.ufsc.egc.attila.domain.repository.ApproachRepository;
import br.ufsc.egc.attila.domain.repository.EvaluationQuery;
import br.ufsc.egc.attila.domain.repository.EvaluationRepository;
import br.ufsc.egc.attila.domain.repository.EvaluationRow;
import br.ufsc.egc.attila.domain.repository.TransactionRunner;
import br.ufsc.egc.attila.domain.repository.VirtualWorldRepository;
import br.ufsc.egc.attila.domain.scoring.AccessibilityCalculator;
import br.ufsc.egc.attila.domain.scoring.EvaluationReport;
import br.ufsc.egc.attila.domain.validation.Validators;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Casos de uso das avaliações (registro principal): cadastro (RF02/RF03), pesquisa (RF04),
 * checklists das fases 2 e 3, testes com usuários (fase 4) e relatório final (fase 5).
 */
public class EvaluationService {

    private final EvaluationRepository evaluations;
    private final VirtualWorldRepository worlds;
    private final ApproachRepository approaches;
    private final TransactionRunner tx;
    private final CriteriaCatalog catalog;
    private final AccessibilityCalculator calculator;

    public EvaluationService(EvaluationRepository evaluations, VirtualWorldRepository worlds,
                             ApproachRepository approaches, TransactionRunner tx, CriteriaCatalog catalog) {
        this.evaluations = evaluations;
        this.worlds = worlds;
        this.approaches = approaches;
        this.tx = tx;
        this.catalog = catalog;
        this.calculator = new AccessibilityCalculator(catalog);
    }

    public CriteriaCatalog catalog() {
        return catalog;
    }

    // ------------------------------------------------------------------ cadastro

    public static Evaluation blank() {
        return new Evaluation(null, UUID.randomUUID().toString(), null, null, null, null,
                EvaluationStatus.DRAFT, null, null, null, null);
    }

    public List<EvaluationRow> search(EvaluationQuery query) {
        return evaluations.search(query);
    }

    public long count() {
        return evaluations.count();
    }

    public Evaluation get(long id) {
        return evaluations.findById(id).orElseThrow(() -> new NotFoundException("Avaliação", id));
    }

    public Optional<Evaluation> findByUuid(String uuid) {
        return evaluations.findByUuid(uuid);
    }

    /** RN01: só salva se todos os campos obrigatórios forem válidos. */
    public Evaluation save(Evaluation e) {
        Validators.validate(e).throwIfInvalid();
        return tx.inTransaction(() -> {
            if (worlds.findById(e.virtualWorldId()).isEmpty()) {
                throw new NotFoundException("Virtual world", e.virtualWorldId());
            }
            if (e.approachId() != null && approaches.findById(e.approachId()).isEmpty()) {
                throw new NotFoundException("Ferramenta assistiva", e.approachId());
            }
            return e.id() == null ? evaluations.insert(e) : evaluations.update(e);
        });
    }

    /** Exclui a avaliação e, em cascata, suas respostas e participantes (confirmação na UI, RN03). */
    public void delete(long id) {
        tx.run(() -> evaluations.delete(id));
    }

    // ------------------------------------------------------------------ checklists (fases 2 e 3)

    public Map<String, Integer> answers(long evaluationId, ChecklistType type) {
        if (type == ChecklistType.USER_TEST) {
            throw new IllegalArgumentException("Use participantAnswers para testes com usuários");
        }
        return toMap(evaluations.scores(evaluationId, type));
    }

    public List<ScoreEntry> entries(long evaluationId, ChecklistType type) {
        return evaluations.scores(evaluationId, type);
    }

    /** Grava a resposta imediatamente (RF11). {@code likert == null} limpa a resposta. */
    public void setAnswer(long evaluationId, ChecklistType type, String criterionCode, Integer likert, String note) {
        requireCriterion(criterionCode);
        tx.run(() -> {
            if (likert == null) {
                evaluations.removeScore(evaluationId, type, criterionCode);
            } else {
                evaluations.saveScore(evaluationId, type, new ScoreEntry(criterionCode, likert, note));
            }
            touch(evaluationId);
        });
    }

    // ------------------------------------------------------------------ testes com usuários (fase 4)

    public List<Participant> participants(long evaluationId) {
        return evaluations.participants(evaluationId);
    }

    /** Próximo código anônimo livre (P01, P02...). */
    public String nextParticipantCode(long evaluationId) {
        Set<String> used = new HashSet<>();
        evaluations.participants(evaluationId).forEach(p -> used.add(p.code().toUpperCase()));
        int n = 1;
        while (used.contains("P%02d".formatted(n))) {
            n++;
        }
        return "P%02d".formatted(n);
    }

    public Participant addParticipant(long evaluationId, VisionCondition condition, String notes) {
        Participant p = new Participant(null, evaluationId, nextParticipantCode(evaluationId), condition, notes);
        return saveParticipant(p);
    }

    public Participant saveParticipant(Participant p) {
        Validators.validate(p).throwIfInvalid();
        return tx.inTransaction(() -> {
            boolean duplicate = evaluations.participants(p.evaluationId()).stream()
                    .anyMatch(o -> o.code().equalsIgnoreCase(p.code()) && !o.id().equals(p.id()));
            if (duplicate) {
                throw new DomainException("error.duplicateParticipant", "Código de participante já usado: " + p.code());
            }
            Participant saved = p.id() == null ? evaluations.insertParticipant(p) : evaluations.updateParticipant(p);
            touch(p.evaluationId());
            return saved;
        });
    }

    public void deleteParticipant(long evaluationId, long participantId) {
        tx.run(() -> {
            evaluations.deleteParticipant(participantId);
            touch(evaluationId);
        });
    }

    public Map<String, Integer> participantAnswers(long participantId) {
        return toMap(evaluations.participantScores(participantId));
    }

    public List<ScoreEntry> participantEntries(long participantId) {
        return evaluations.participantScores(participantId);
    }

    public void setParticipantAnswer(long evaluationId, long participantId, String criterionCode, Integer likert,
                                     String note) {
        requireCriterion(criterionCode);
        tx.run(() -> {
            if (likert == null) {
                evaluations.removeParticipantScore(participantId, criterionCode);
            } else {
                evaluations.saveParticipantScore(participantId, new ScoreEntry(criterionCode, likert, note));
            }
            touch(evaluationId);
        });
    }

    // ------------------------------------------------------------------ relatório (fase 5)

    public EvaluationReport report(long evaluationId) {
        List<Map<String, Integer>> users = new ArrayList<>();
        for (Participant p : evaluations.participants(evaluationId)) {
            users.add(participantAnswers(p.id()));
        }
        return calculator.report(answers(evaluationId, ChecklistType.ASSISTIVE_APPROACH),
                answers(evaluationId, ChecklistType.VIRTUAL_WORLD), users);
    }

    /** Dados completos para o relatório final (tela, PDF e impressão). */
    public ReportData reportData(long evaluationId) {
        Evaluation e = get(evaluationId);
        VirtualWorld w = worlds.findById(e.virtualWorldId()).orElse(null);
        AssistiveApproach a = e.approachId() == null ? null : approaches.findById(e.approachId()).orElse(null);
        return new ReportData(e, w, a, w == null ? List.of() : worlds.assets(w.id()),
                evaluations.participants(evaluationId), report(evaluationId));
    }

    // ------------------------------------------------------------------ auxiliares

    private void requireCriterion(String code) {
        if (catalog.find(code).isEmpty()) {
            throw new DomainException("error.unknownCriterion", "Critério desconhecido: " + code);
        }
    }

    /** Marca a avaliação como em andamento e atualiza a data de alteração. */
    private void touch(long evaluationId) {
        evaluations.findById(evaluationId).ifPresent(e -> evaluations.update(
                e.status() == EvaluationStatus.DRAFT ? e.withStatus(EvaluationStatus.IN_PROGRESS) : e));
    }

    private static Map<String, Integer> toMap(List<ScoreEntry> entries) {
        Map<String, Integer> m = new LinkedHashMap<>();
        entries.forEach(s -> m.put(s.criterionCode(), s.likert()));
        return m;
    }
}
