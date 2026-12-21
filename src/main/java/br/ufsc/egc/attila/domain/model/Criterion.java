package br.ufsc.egc.attila.domain.model;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Critério (subcategoria) de uma heurística de acessibilidade.
 *
 * @param code          código estável (ex.: TXT-01), usado como chave na persistência
 * @param category      categoria da heurística
 * @param name          nome da subcategoria
 * @param description   critério de atendimento
 * @param complementary {@code true} para subcategorias complementares
 * @param questions     pergunta específica por tipo de checklist (opcional)
 */
public record Criterion(String code, Category category, String name, String description,
                        boolean complementary, Map<ChecklistType, String> questions) {

    public Criterion {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(description, "description");
        questions = questions == null || questions.isEmpty()
                ? Map.of() : Map.copyOf(new EnumMap<>(questions));
    }

    /** Pergunta a exibir no checklist; se não houver uma específica, deriva da descrição. */
    public String questionFor(ChecklistType type) {
        String q = questions.get(type);
        if (q != null) {
            return q;
        }
        return switch (type) {
            case ASSISTIVE_APPROACH -> "A ferramenta assistiva atende ao critério: " + lowerFirst(description);
            case VIRTUAL_WORLD -> "O ambiente ou artefato atende ao critério: " + lowerFirst(description);
            case USER_TEST -> "Na sua experiência, o ambiente atende ao critério: " + lowerFirst(description);
        };
    }

    /** Recomendação textual quando o critério não é bem atendido. */
    public String recommendation() {
        return "Implementar ou aprimorar \"" + name + "\": " + description;
    }

    private static String lowerFirst(String s) {
        return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }
}
