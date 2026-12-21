package br.ufsc.egc.attila.domain.scoring;

import br.ufsc.egc.attila.domain.model.ChecklistType;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Relatório consolidado (fase 5): resultados das três fases analíticas, índice geral
 * (equação 4) e recomendações.
 */
public record EvaluationReport(Map<ChecklistType, PhaseResult> phases, double generalPercent,
                               List<Recommendation> recommendations) {

    public EvaluationReport {
        phases = Map.copyOf(phases);
        recommendations = List.copyOf(recommendations);
    }

    public Optional<PhaseResult> phase(ChecklistType type) {
        return Optional.ofNullable(phases.get(type));
    }

    public AccessibilityLevel level() {
        return AccessibilityLevel.of(generalPercent);
    }

    /** {@code true} quando as três fases têm dados. */
    public boolean isComplete() {
        return phases.values().stream().filter(PhaseResult::hasData).count() == ChecklistType.values().length;
    }

    public boolean meetsMinimum() {
        return generalPercent >= AccessibilityLevel.MINIMUM_RECOMMENDED;
    }
}
