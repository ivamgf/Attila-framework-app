package br.ufsc.egc.attila.domain.scoring;

import br.ufsc.egc.attila.domain.model.Category;

/**
 * Resultado de uma categoria num checklist.
 *
 * @param total         soma das pontuações dos critérios (cada uma de 0,0 a 1,0)
 * @param criteriaCount número de critérios da categoria
 * @param answered      critérios respondidos
 * @param percent       nível de acessibilidade da categoria, em % (equação 1)
 */
public record CategoryResult(Category category, double total, int criteriaCount, int answered, double percent) {
}
