package br.ufsc.egc.attila.domain.model;

import java.time.Instant;
import java.util.Objects;

/**
 * Avaliação de acessibilidade: aplicação do framework Attila a um Virtual World e,
 * opcionalmente, a uma ferramenta assistiva. É o registro principal do domínio.
 */
public record Evaluation(Long id, String uuid, String title, Long virtualWorldId, Long approachId,
                         String evaluator, EvaluationStatus status, String notes, String recommendations,
                         Instant createdAt, Instant updatedAt) {

    public Evaluation {
        Objects.requireNonNull(uuid, "uuid");
        title = Texts.clean(title);
        evaluator = Texts.clean(evaluator);
        notes = Texts.clean(notes);
        recommendations = Texts.clean(recommendations);
        status = status == null ? EvaluationStatus.DRAFT : status;
    }

    public Evaluation withId(Long newId) {
        return new Evaluation(newId, uuid, title, virtualWorldId, approachId, evaluator, status, notes,
                recommendations, createdAt, updatedAt);
    }

    public Evaluation withStatus(EvaluationStatus newStatus) {
        return new Evaluation(id, uuid, title, virtualWorldId, approachId, evaluator, newStatus, notes,
                recommendations, createdAt, updatedAt);
    }
}
