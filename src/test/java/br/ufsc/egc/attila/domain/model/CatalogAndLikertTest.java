package br.ufsc.egc.attila.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CatalogAndLikertTest {

    private final CriteriaCatalog catalog = CriteriaCatalog.standard();

    @ParameterizedTest
    @CsvSource({"TEXT,13", "VIDEO,7", "IMAGE,3", "COLOR,2", "ARTIFACT_3D,20", "SCENE,20"})
    void criteriaPerCategoryMatchTheThesis(Category category, int expected) {
        assertEquals(expected, catalog.criteria(category).size());
    }

    @Test
    void everyCategoryHasCriteriaAndCodesAreUnique() {
        Set<String> codes = new HashSet<>();
        for (Category c : Category.values()) {
            assertFalse(catalog.criteria(c).isEmpty(), c.name());
            catalog.criteria(c).forEach(cr -> {
                assertEquals(c, cr.category());
                assertTrue(cr.code().startsWith(c.prefix() + "-"), cr.code());
                assertTrue(codes.add(cr.code()), "duplicado: " + cr.code());
            });
        }
        assertEquals(catalog.size(), codes.size());
        assertEquals(catalog.size(), catalog.all().size());
    }

    @Test
    void findByCode() {
        Criterion first = catalog.criteria(Category.TEXT).get(0);
        assertEquals(first, catalog.find(first.code()).orElseThrow());
        assertTrue(catalog.find("XXX-99").isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"0,0.0", "1,0.2", "2,0.4", "3,0.6", "4,0.8", "5,1.0"})
    void likertScore(int value, double score) {
        assertEquals(score, Likert.score(value), 1e-9);
        assertFalse(Likert.description(value).isBlank());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 6, 100})
    void likertRejectsOutOfRange(int value) {
        assertThrows(IllegalArgumentException.class, () -> Likert.score(value));
    }

    @Test
    void phasesFollowTheFrameworkOrder() {
        FrameworkPhase[] p = FrameworkPhase.values();
        assertEquals(5, p.length);
        for (int i = 0; i < p.length; i++) {
            assertEquals(i + 1, p[i].number());
        }
        assertEquals(FrameworkPhase.APPROACH_ANALYSIS, ChecklistType.ASSISTIVE_APPROACH.phase());
    }

    @Test
    void textsHelpers() {
        assertTrue(Texts.isBlank("  "));
        assertTrue(Texts.isBlank(null));
        assertEquals("", Texts.orEmpty(null));
        assertEquals("a b", Texts.clean("  a b  "));
    }
}
