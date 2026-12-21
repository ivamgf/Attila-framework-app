package br.ufsc.egc.attila.domain.model;

/** Tipos de asset do inventário do Virtual World (taxonomia Attila Assets Metaverse). */
public enum AssetType {
    TEXT("Texto", Category.TEXT),
    AUDIO("Áudio", Category.AUDIO),
    VIDEO("Vídeo", Category.VIDEO),
    IMAGE("Imagem", Category.IMAGE),
    MODEL_3D("Artefato 3D", Category.ARTIFACT_3D),
    SCENE("Cena", Category.SCENE);

    private final String label;
    private final Category category;

    AssetType(String label, Category category) {
        this.label = label;
        this.category = category;
    }

    public String label() {
        return label;
    }

    public Category category() {
        return category;
    }

    @Override
    public String toString() {
        return label;
    }
}
