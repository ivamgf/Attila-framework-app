package br.ufsc.egc.attila.domain.scoring;

import br.ufsc.egc.attila.domain.model.Category;
import br.ufsc.egc.attila.domain.model.ChecklistType;
import br.ufsc.egc.attila.domain.model.CriteriaCatalog;
import br.ufsc.egc.attila.domain.model.Criterion;
import br.ufsc.egc.attila.domain.model.Likert;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Cálculo do nível de acessibilidade segundo o framework Attila.
 *
 * <ul>
 *   <li>(1) pontuação do critério = Likert / 5;</li>
 *   <li>(2) acessibilidade da categoria = Σ pontuações / nº de critérios × 100;</li>
 *   <li>(3) acessibilidade da fase = média das 7 categorias
 *       (na fase de testes, primeiro calcula-se a média dos participantes);</li>
 *   <li>(4) acessibilidade geral = média das fases (ferramentas, virtual world e testes).</li>
 * </ul>
 * Critérios não respondidos contam como 0 (recurso inexistente).
 */
public final class AccessibilityCalculator {

    /** Critérios com média Likert até este valor geram recomendação. */
    public static final double RECOMMENDATION_THRESHOLD = 3.0;

    private final CriteriaCatalog catalog;

    public AccessibilityCalculator(CriteriaCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog);
    }

    public CategoryResult category(Category category, Map<String, Integer> answers) {
        List<Criterion> criteria = catalog.criteria(category);
        double total = 0;
        int answered = 0;
        for (Criterion c : criteria) {
            Integer v = answers.get(c.code());
            if (v != null) {
                total += Likert.score(v);
                answered++;
            }
        }
        double percent = criteria.isEmpty() ? 0 : total / criteria.size() * 100.0;
        return new CategoryResult(category, total, criteria.size(), answered, percent);
    }

    /** Fase com um único questionário (ferramentas assistivas ou virtual world). */
    public PhaseResult phase(ChecklistType type, Map<String, Integer> answers) {
        List<CategoryResult> results = new ArrayList<>();
        for (Category c : Category.values()) {
            results.add(category(c, answers));
        }
        boolean hasData = !answers.isEmpty();
        return new PhaseResult(type, results, mean(results.stream().mapToDouble(CategoryResult::percent).toArray()),
                hasData, hasData ? 1 : 0);
    }

    /** Fase de testes: média dos participantes por categoria e, depois, média das categorias. */
    public PhaseResult userTests(List<Map<String, Integer>> participants) {
        List<Map<String, Integer>> answered = participants.stream().filter(m -> !m.isEmpty()).toList();
        List<CategoryResult> results = new ArrayList<>();
        for (Category c : Category.values()) {
            if (answered.isEmpty()) {
                results.add(category(c, Map.of()));
                continue;
            }
            double totalSum = 0;
            double percentSum = 0;
            int answeredMax = 0;
            for (Map<String, Integer> p : answered) {
                CategoryResult r = category(c, p);
                totalSum += r.total();
                percentSum += r.percent();
                answeredMax = Math.max(answeredMax, r.answered());
            }
            int n = answered.size();
            results.add(new CategoryResult(c, totalSum / n, catalog.criteria(c).size(), answeredMax, percentSum / n));
        }
        return new PhaseResult(ChecklistType.USER_TEST, results,
                mean(results.stream().mapToDouble(CategoryResult::percent).toArray()),
                !answered.isEmpty(), answered.size());
    }

    /** Índice geral (equação 4): média das fases com dados. */
    public double general(List<PhaseResult> phases) {
        return mean(phases.stream().filter(PhaseResult::hasData).mapToDouble(PhaseResult::percent).toArray());
    }

    /**
     * Gera o relatório consolidado.
     *
     * @param approach     respostas do checklist de ferramentas assistivas
     * @param world        respostas do checklist do virtual world
     * @param participants respostas de cada participante dos testes
     */
    public EvaluationReport report(Map<String, Integer> approach, Map<String, Integer> world,
                                   List<Map<String, Integer>> participants) {
        Map<ChecklistType, PhaseResult> phases = new EnumMap<>(ChecklistType.class);
        phases.put(ChecklistType.ASSISTIVE_APPROACH, phase(ChecklistType.ASSISTIVE_APPROACH, approach));
        phases.put(ChecklistType.VIRTUAL_WORLD, phase(ChecklistType.VIRTUAL_WORLD, world));
        phases.put(ChecklistType.USER_TEST, userTests(participants));
        double general = general(List.copyOf(phases.values()));
        return new EvaluationReport(phases, general, recommendations(approach, world, participants));
    }

    List<Recommendation> recommendations(Map<String, Integer> approach, Map<String, Integer> world,
                                         List<Map<String, Integer>> participants) {
        Map<ChecklistType, Map<String, Double>> averages = new EnumMap<>(ChecklistType.class);
        if (!approach.isEmpty()) {
            averages.put(ChecklistType.ASSISTIVE_APPROACH, toDouble(approach));
        }
        if (!world.isEmpty()) {
            averages.put(ChecklistType.VIRTUAL_WORLD, toDouble(world));
        }
        List<Map<String, Integer>> answered = participants.stream().filter(m -> !m.isEmpty()).toList();
        if (!answered.isEmpty()) {
            Map<String, Double> avg = new HashMap<>();
            for (Criterion c : catalog.all()) {
                avg.put(c.code(), answered.stream().mapToInt(p -> p.getOrDefault(c.code(), 0)).average().orElse(0));
            }
            averages.put(ChecklistType.USER_TEST, avg);
        }
        List<Recommendation> list = new ArrayList<>();
        for (Criterion c : catalog.all()) {
            double lowest = Double.MAX_VALUE;
            Set<ChecklistType> phases = EnumSet.noneOf(ChecklistType.class);
            for (var e : averages.entrySet()) {
                double v = e.getValue().getOrDefault(c.code(), 0.0);
                if (v <= RECOMMENDATION_THRESHOLD) {
                    phases.add(e.getKey());
                    lowest = Math.min(lowest, v);
                }
            }
            if (!phases.isEmpty()) {
                list.add(new Recommendation(c, lowest, Recommendation.Priority.of(lowest), phases));
            }
        }
        list.sort(Comparator.comparingDouble(Recommendation::lowestAverage)
                .thenComparing(r -> r.criterion().code()));
        return list;
    }

    private Map<String, Double> toDouble(Map<String, Integer> answers) {
        Map<String, Double> m = new HashMap<>();
        for (Criterion c : catalog.all()) {
            m.put(c.code(), (double) answers.getOrDefault(c.code(), 0));
        }
        return m;
    }

    static double mean(double[] values) {
        if (values.length == 0) {
            return 0;
        }
        double sum = 0;
        for (double v : values) {
            sum += v;
        }
        return sum / values.length;
    }
}
