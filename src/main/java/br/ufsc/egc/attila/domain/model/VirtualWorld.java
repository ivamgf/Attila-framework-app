package br.ufsc.egc.attila.domain.model;

import java.time.Instant;
import java.util.Objects;

/**
 * Virtual World (ambiente imersivo) avaliado. Corresponde à Especificação do Virtual World
 * produzida na fase 1 (Mapeamento).
 */
public record VirtualWorld(Long id, String uuid, String name, String platform, String url,
                           String learningContext, String description,
                           Instant createdAt, Instant updatedAt) {

    public VirtualWorld {
        Objects.requireNonNull(uuid, "uuid");
        name = Texts.clean(name);
        platform = Texts.clean(platform);
        url = Texts.clean(url);
        learningContext = Texts.clean(learningContext);
        description = Texts.clean(description);
    }

    public VirtualWorld withId(Long newId) {
        return new VirtualWorld(newId, uuid, name, platform, url, learningContext, description, createdAt, updatedAt);
    }

    public VirtualWorld withTimestamps(Instant created, Instant updated) {
        return new VirtualWorld(id, uuid, name, platform, url, learningContext, description, created, updated);
    }

    @Override
    public String toString() {
        return name;
    }
}
