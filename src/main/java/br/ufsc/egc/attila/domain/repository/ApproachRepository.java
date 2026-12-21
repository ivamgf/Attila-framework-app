package br.ufsc.egc.attila.domain.repository;

import br.ufsc.egc.attila.domain.model.AssistiveApproach;
import java.util.List;
import java.util.Optional;

/** Persistência das ferramentas assistivas. */
public interface ApproachRepository {

    AssistiveApproach insert(AssistiveApproach approach);

    AssistiveApproach update(AssistiveApproach approach);

    void delete(long id);

    Optional<AssistiveApproach> findById(long id);

    Optional<AssistiveApproach> findByUuid(String uuid);

    Optional<AssistiveApproach> findByName(String name);

    List<AssistiveApproach> findAll(String text);
}
