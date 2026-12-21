package br.ufsc.egc.attila.domain.repository;

import br.ufsc.egc.attila.domain.model.EvaluationStatus;

/**
 * Critérios de pesquisa, filtro e ordenação de avaliações (RF04).
 *
 * @param text           termo buscado no título, avaliador ou nome do virtual world
 * @param status         filtro por situação (ou {@code null})
 * @param virtualWorldId filtro por virtual world (ou {@code null})
 */
public record EvaluationQuery(String text, EvaluationStatus status, Long virtualWorldId,
                              SortField sortField, boolean ascending) {

    public EvaluationQuery {
        sortField = sortField == null ? SortField.UPDATED_AT : sortField;
    }

    public static EvaluationQuery all() {
        return new EvaluationQuery(null, null, null, SortField.UPDATED_AT, false);
    }

    /** Campos de ordenação. */
    public enum SortField { TITLE, STATUS, EVALUATOR, CREATED_AT, UPDATED_AT }
}
