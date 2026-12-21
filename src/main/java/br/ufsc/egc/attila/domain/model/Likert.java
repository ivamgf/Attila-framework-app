package br.ufsc.egc.attila.domain.model;

import java.util.List;

/**
 * Escala Likert de 0 a 5 usada para verificar o atendimento a cada critério.
 * A pontuação de um critério é {@code valor / 5} (0,0 a 1,0).
 */
public final class Likert {

    public static final int MIN = 0;
    public static final int MAX = 5;

    private static final List<String> DESCRIPTIONS = List.of(
            "A abordagem não possui a ferramenta/recurso correspondente ao critério.",
            "Possui a ferramenta, mas ela atende de forma muito limitada ao critério.",
            "Possui a ferramenta, mas atende ao critério de maneira parcial ou com várias limitações.",
            "Possui a ferramenta, e ela atende razoavelmente ao critério, com pequenas limitações.",
            "Possui a ferramenta, e ela atende bem ao critério, de forma eficaz na maioria dos casos.",
            "Possui a ferramenta, e ela atende plenamente ao critério, sem restrições relevantes.");

    private Likert() {
    }

    public static void requireValid(int value) {
        if (value < MIN || value > MAX) {
            throw new IllegalArgumentException("Valor Likert deve estar entre 0 e 5: " + value);
        }
    }

    /** Pontuação normalizada do critério (0,0 a 1,0). */
    public static double score(int value) {
        requireValid(value);
        return value / (double) MAX;
    }

    public static String description(int value) {
        requireValid(value);
        return DESCRIPTIONS.get(value);
    }
}
