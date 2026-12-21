package br.ufsc.egc.attila.domain.model;

/** Condição visual declarada pelo participante do teste (Figuras 12 e 14 da tese). */
public enum VisionCondition {
    MILD("Deficiência visual leve (acuidade 20/30 a 20/60)"),
    MODERATE("Deficiência visual moderada"),
    SEVERE("Deficiência visual grave"),
    LOW_VISION("Baixa visão"),
    BLINDNESS("Cegueira"),
    MONOCULAR("Visão monocular"),
    COLOR_BLINDNESS("Daltonismo (qualquer tipo)"),
    OTHER("Outro"),
    NONE("Não possui");

    private final String label;

    VisionCondition(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
