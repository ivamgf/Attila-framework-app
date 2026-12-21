package br.ufsc.egc.attila.domain.repository;

import br.ufsc.egc.attila.domain.model.EvaluationStatus;
import java.time.Instant;

/** Linha da listagem de avaliações (projeção para leitura rápida). */
public record EvaluationRow(long id, String uuid, String title, String virtualWorldName, String approachName,
                            String evaluator, EvaluationStatus status, Instant createdAt, Instant updatedAt) {
}
