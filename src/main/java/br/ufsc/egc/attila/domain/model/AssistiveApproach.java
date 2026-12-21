package br.ufsc.egc.attila.domain.model;

import java.time.Instant;
import java.util.Objects;

/** Ferramenta assistiva (framework, plugin ou aplicativo) analisada na fase 2. */
public record AssistiveApproach(Long id, String uuid, String name, String vendor, String technology,
                                String reference, String description, Instant createdAt, Instant updatedAt) {

    public AssistiveApproach {
        Objects.requireNonNull(uuid, "uuid");
        name = Texts.clean(name);
        vendor = Texts.clean(vendor);
        technology = Texts.clean(technology);
        reference = Texts.clean(reference);
        description = Texts.clean(description);
    }

    public AssistiveApproach withId(Long newId) {
        return new AssistiveApproach(newId, uuid, name, vendor, technology, reference, description, createdAt, updatedAt);
    }

    @Override
    public String toString() {
        return name;
    }
}
