package br.ufsc.egc.attila.domain.scoring;

import br.ufsc.egc.attila.domain.model.Category;
import br.ufsc.egc.attila.domain.model.ChecklistType;
import java.util.List;
import java.util.Optional;

/**
 * Resultado de uma fase analítica (checklist).
 *
 * @param percent     média das categorias, em % (equações 2 e 3)
 * @param hasData     {@code false} se nenhum critério foi respondido
 * @param respondents número de questionários considerados (participantes, na fase de testes)
 */
public record PhaseResult(ChecklistType type, List<CategoryResult> categories, double percent,
                          boolean hasData, int respondents) {

    public PhaseResult {
        categories = List.copyOf(categories);
    }

    public Optional<CategoryResult> category(Category c) {
        return categories.stream().filter(r -> r.category() == c).findFirst();
    }

    public AccessibilityLevel level() {
        return AccessibilityLevel.of(percent);
    }
}
