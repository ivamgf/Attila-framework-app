package br.ufsc.egc.attila.domain.model;

/**
 * As cinco etapas do framework Attila (Quadro 5 da tese): cada uma tem atividades
 * analíticas e produz artefatos.
 */
public enum FrameworkPhase {
    MAPPING(1, "Mapeamento do Virtual World", "Especificação do Virtual World"),
    APPROACH_ANALYSIS(2, "Análise das Ferramentas Assistivas", "Checklist. Relatório parcial"),
    WORLD_ANALYSIS(3, "Análise do Virtual World", "Checklist. Relatório parcial"),
    USER_TESTS(4, "Testes", "Questionário. Relatório parcial"),
    FINAL_REPORT(5, "Relatório Final", "Relatório final");

    private final int number;
    private final String label;
    private final String artifact;

    FrameworkPhase(int number, String label, String artifact) {
        this.number = number;
        this.label = label;
        this.artifact = artifact;
    }

    public int number() {
        return number;
    }

    public String label() {
        return label;
    }

    public String artifact() {
        return artifact;
    }
}
