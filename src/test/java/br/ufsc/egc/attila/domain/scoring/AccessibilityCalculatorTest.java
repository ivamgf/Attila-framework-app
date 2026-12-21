package br.ufsc.egc.attila.domain.scoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufsc.egc.attila.domain.model.Category;
import br.ufsc.egc.attila.domain.model.ChecklistType;
import br.ufsc.egc.attila.domain.model.CriteriaCatalog;
import br.ufsc.egc.attila.domain.model.Criterion;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Reproduz os índices da categoria Texto publicados no checklist da tese
 * ("Checklist - Análise de Acessibilidade no Metaverso - Texto").
 */
class AccessibilityCalculatorTest {

    private final CriteriaCatalog catalog = CriteriaCatalog.standard();
    private final AccessibilityCalculator calc = new AccessibilityCalculator(catalog);

    /** Respostas na ordem dos 13 critérios de Texto. */
    private Map<String, Integer> text(int... likert) {
        List<Criterion> criteria = catalog.criteria(Category.TEXT);
        assertEquals(criteria.size(), likert.length);
        Map<String, Integer> m = new HashMap<>();
        for (int i = 0; i < likert.length; i++) {
            m.put(criteria.get(i).code(), likert[i]);
        }
        return m;
    }

    @Test
    @DisplayName("Ferramentas assistivas: nenhum recurso de texto = 0,00%")
    void approachTextZero() {
        CategoryResult r = calc.category(Category.TEXT, text(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
        assertEquals(0.0, r.percent(), 0.001);
        assertEquals(13, r.answered());
    }

    @Test
    @DisplayName("Ambientes e artefatos: total 7,0 = 53,85%")
    void worldText() {
        CategoryResult r = calc.category(Category.TEXT, text(5, 0, 0, 1, 5, 2, 2, 5, 5, 5, 5, 0, 0));
        assertEquals(7.0, r.total(), 1e-9);
        assertEquals(53.85, r.percent(), 0.005);
    }

    @Test
    @DisplayName("Testes com usuários: total 5,4 = 41,54%")
    void usersText() {
        CategoryResult r = calc.category(Category.TEXT, text(1, 1, 1, 4, 5, 4, 1, 1, 1, 1, 5, 1, 1));
        assertEquals(5.4, r.total(), 1e-9);
        assertEquals(41.54, r.percent(), 0.005);
    }

    @Test
    @DisplayName("Testes 2 (novo contexto): total 10,8 = 83,08%")
    void usersText2() {
        CategoryResult r = calc.category(Category.TEXT, text(5, 5, 0, 5, 5, 5, 3, 5, 5, 5, 5, 3, 3));
        assertEquals(10.8, r.total(), 1e-9);
        assertEquals(83.08, r.percent(), 0.005);
    }

    @Test
    void unansweredCriteriaCountAsZero() {
        String first = catalog.criteria(Category.IMAGE).get(0).code();
        CategoryResult r = calc.category(Category.IMAGE, Map.of(first, 5));
        assertEquals(1, r.answered());
        assertEquals(100.0 / 3, r.percent(), 1e-9);
    }

    @Test
    void phaseIsMeanOfSevenCategories() {
        Map<String, Integer> all5 = new HashMap<>();
        catalog.criteria(Category.IMAGE).forEach(c -> all5.put(c.code(), 5));
        PhaseResult p = calc.phase(ChecklistType.VIRTUAL_WORLD, all5);
        assertTrue(p.hasData());
        assertEquals(7, p.categories().size());
        assertEquals(100.0 / 7, p.percent(), 1e-9);
        assertEquals(100.0, p.category(Category.IMAGE).orElseThrow().percent(), 1e-9);
    }

    @Test
    void emptyPhaseHasNoData() {
        PhaseResult p = calc.phase(ChecklistType.ASSISTIVE_APPROACH, Map.of());
        assertFalse(p.hasData());
        assertEquals(0, p.respondents());
        assertEquals(0.0, p.percent());
    }

    @Test
    void userTestsAverageParticipantsAndIgnoreEmptyOnes() {
        String code = catalog.criteria(Category.COLOR).get(0).code();
        PhaseResult p = calc.userTests(List.of(Map.of(code, 5), Map.of(code, 1), Map.of()));
        assertEquals(2, p.respondents());
        // cores tem 2 critérios: (100% + 20%) / 2 / 2 = 30%
        assertEquals(30.0, p.category(Category.COLOR).orElseThrow().percent(), 1e-9);
    }

    @Test
    void generalIsMeanOfPhasesWithData() {
        Map<String, Integer> approach = new HashMap<>();
        Map<String, Integer> world = new HashMap<>();
        catalog.all().forEach(c -> {
            approach.put(c.code(), 5);
            world.put(c.code(), 0);
        });
        EvaluationReport r = calc.report(approach, world, List.of());
        assertEquals(50.0, r.generalPercent(), 1e-9);
        assertFalse(r.isComplete());
        assertFalse(r.meetsMinimum());
        assertEquals(AccessibilityLevel.INSUFFICIENT, r.level());
    }

    @Test
    void completeReportMeetsMinimum() {
        Map<String, Integer> all = new HashMap<>();
        catalog.all().forEach(c -> all.put(c.code(), 5));
        EvaluationReport r = calc.report(all, all, List.of(all));
        assertTrue(r.isComplete());
        assertTrue(r.meetsMinimum());
        assertEquals(100.0, r.generalPercent(), 1e-9);
        assertTrue(r.recommendations().isEmpty());
    }

    @Test
    void recommendationsAreSortedByLowestAverage() {
        List<Criterion> img = catalog.criteria(Category.IMAGE);
        Map<String, Integer> world = new HashMap<>();
        catalog.all().forEach(c -> world.put(c.code(), 5));
        world.put(img.get(0).code(), 3);
        world.put(img.get(1).code(), 0);
        EvaluationReport r = calc.report(Map.of(), world, List.of());
        assertEquals(2, r.recommendations().size());
        Recommendation first = r.recommendations().get(0);
        assertEquals(img.get(1).code(), first.criterion().code());
        assertEquals(Recommendation.Priority.HIGH, first.priority());
        assertEquals(Recommendation.Priority.LOW, r.recommendations().get(1).priority());
        assertTrue(first.phases().contains(ChecklistType.VIRTUAL_WORLD));
    }

    @ParameterizedTest
    @CsvSource({"0,CRITICAL", "49.99,CRITICAL", "50,INSUFFICIENT", "79.99,INSUFFICIENT", "80,ADEQUATE", "100,ADEQUATE"})
    void levels(double percent, AccessibilityLevel expected) {
        assertEquals(expected, AccessibilityLevel.of(percent));
    }

    @Test
    void meanOfEmptyIsZero() {
        assertEquals(0.0, AccessibilityCalculator.mean(new double[0]));
    }
}
