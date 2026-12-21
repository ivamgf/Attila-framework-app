package br.ufsc.egc.attila.domain.model;

/**
 * Elemento do inventário do Virtual World (fase 1). Propriedades seguem a taxonomia
 * Attila Assets Metaverse (cor, nível de detalhe, dimensões físicas e escala).
 */
public record Asset(Long id, long virtualWorldId, String name, AssetType type, String altText,
                    String color, String levelOfDetail, String dimensions, String scale, String description) {

    public Asset {
        name = Texts.clean(name);
        altText = Texts.clean(altText);
        color = Texts.clean(color);
        levelOfDetail = Texts.clean(levelOfDetail);
        dimensions = Texts.clean(dimensions);
        scale = Texts.clean(scale);
        description = Texts.clean(description);
    }

    public Asset withId(Long newId) {
        return new Asset(newId, virtualWorldId, name, type, altText, color, levelOfDetail, dimensions, scale, description);
    }
}
