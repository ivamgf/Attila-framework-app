package br.ufsc.egc.attila.domain.model;

/**
 * As sete categorias (classes de problemas) das Heurísticas de Acessibilidade
 * para o Metaverso do framework Attila.
 */
public enum Category {
    TEXT("TXT", "Texto"),
    AUDIO("AUD", "Áudio"),
    VIDEO("VID", "Vídeo"),
    IMAGE("IMG", "Imagens"),
    COLOR("COR", "Cores"),
    ARTIFACT_3D("A3D", "Artefatos em 3D"),
    SCENE("CEN", "Cena");

    private final String prefix;
    private final String label;

    Category(String prefix, String label) {
        this.prefix = prefix;
        this.label = label;
    }

    public String prefix() {
        return prefix;
    }

    public String label() {
        return label;
    }
}
