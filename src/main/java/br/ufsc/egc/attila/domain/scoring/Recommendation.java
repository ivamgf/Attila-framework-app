package br.ufsc.egc.attila.domain.scoring;

import br.ufsc.egc.attila.domain.model.ChecklistType;
import br.ufsc.egc.attila.domain.model.Criterion;
import java.util.Set;

/**
 * Recomendação gerada para um critério pouco atendido.
 *
 * @param lowestAverage menor média Likert (0–5) entre as fases em que foi avaliado
 * @param phases        checklists em que o critério ficou abaixo do esperado
 */
public record Recommendation(Criterion criterion, double lowestAverage, Priority priority, Set<ChecklistType> phases) {

    public Recommendation {
        phases = Set.copyOf(phases);
    }

    public String text() {
        return criterion.recommendation();
    }

    /** Prioridade da recomendação conforme a menor média obtida. */
    public enum Priority {
        HIGH("Alta"), MEDIUM("Média"), LOW("Baixa");

        private final String label;

        Priority(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        static Priority of(double average) {
            if (average < 1.5) {
                return HIGH;
            }
            return average < 2.5 ? MEDIUM : LOW;
        }
    }
}
