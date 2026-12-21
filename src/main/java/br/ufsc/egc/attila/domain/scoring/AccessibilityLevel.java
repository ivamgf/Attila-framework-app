package br.ufsc.egc.attila.domain.scoring;

/** Classificação do índice de acessibilidade. O patamar mínimo recomendado é 80% (tese). */
public enum AccessibilityLevel {
    CRITICAL("Crítico", 0),
    INSUFFICIENT("Insuficiente", 50),
    ADEQUATE("Adequado", 80);

    public static final double MINIMUM_RECOMMENDED = 80.0;

    private final String label;
    private final double lowerBound;

    AccessibilityLevel(String label, double lowerBound) {
        this.label = label;
        this.lowerBound = lowerBound;
    }

    public String label() {
        return label;
    }

    public double lowerBound() {
        return lowerBound;
    }

    public static AccessibilityLevel of(double percent) {
        if (percent >= ADEQUATE.lowerBound) {
            return ADEQUATE;
        }
        return percent >= INSUFFICIENT.lowerBound ? INSUFFICIENT : CRITICAL;
    }
}
