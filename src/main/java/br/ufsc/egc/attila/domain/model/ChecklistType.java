package br.ufsc.egc.attila.domain.model;

/**
 * Tipos de checklist do framework Attila. Cada um corresponde a uma fase analítica:
 * fase 2 (ferramentas assistivas), fase 3 (virtual world: ambientes e artefatos)
 * e fase 4 (testes com usuários).
 */
public enum ChecklistType {
    ASSISTIVE_APPROACH("Checklist para Ferramentas Assistivas", FrameworkPhase.APPROACH_ANALYSIS),
    VIRTUAL_WORLD("Checklist para Ambientes e Artefatos no Metaverso", FrameworkPhase.WORLD_ANALYSIS),
    USER_TEST("Checklist para Testes com Usuários", FrameworkPhase.USER_TESTS);

    private final String label;
    private final FrameworkPhase phase;

    ChecklistType(String label, FrameworkPhase phase) {
        this.label = label;
        this.phase = phase;
    }

    public String label() {
        return label;
    }

    public FrameworkPhase phase() {
        return phase;
    }
}
