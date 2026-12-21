package br.ufsc.egc.attila.domain.model;

/** Situação de uma avaliação de acessibilidade. */
public enum EvaluationStatus {
    DRAFT("Rascunho"),
    IN_PROGRESS("Em andamento"),
    COMPLETED("Concluída");

    private final String label;

    EvaluationStatus(String label) {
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
