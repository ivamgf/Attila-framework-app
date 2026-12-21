package br.ufsc.egc.attila.application;

import br.ufsc.egc.attila.domain.exception.NotFoundException;
import br.ufsc.egc.attila.domain.exception.ReferencedRecordException;
import br.ufsc.egc.attila.domain.model.AssistiveApproach;
import br.ufsc.egc.attila.domain.repository.ApproachRepository;
import br.ufsc.egc.attila.domain.repository.EvaluationRepository;
import br.ufsc.egc.attila.domain.repository.TransactionRunner;
import br.ufsc.egc.attila.domain.validation.Validators;
import java.util.List;
import java.util.UUID;

/** Cadastro das ferramentas assistivas analisadas na fase 2. */
public class ApproachService {

    private final ApproachRepository approaches;
    private final EvaluationRepository evaluations;
    private final TransactionRunner tx;

    public ApproachService(ApproachRepository approaches, EvaluationRepository evaluations, TransactionRunner tx) {
        this.approaches = approaches;
        this.evaluations = evaluations;
        this.tx = tx;
    }

    public List<AssistiveApproach> list(String text) {
        return approaches.findAll(text);
    }

    public AssistiveApproach get(long id) {
        return approaches.findById(id).orElseThrow(() -> new NotFoundException("Ferramenta assistiva", id));
    }

    public static AssistiveApproach blank() {
        return new AssistiveApproach(null, UUID.randomUUID().toString(), null, null, null, null, null, null, null);
    }

    public AssistiveApproach save(AssistiveApproach approach) {
        Validators.validate(approach).throwIfInvalid();
        return tx.inTransaction(() -> approach.id() == null ? approaches.insert(approach) : approaches.update(approach));
    }

    /** RN03: exclusão bloqueada se a ferramenta for usada por avaliações. */
    public void delete(long id) {
        tx.run(() -> {
            long refs = evaluations.countByApproach(id);
            if (refs > 0) {
                throw new ReferencedRecordException("Ferramenta assistiva", refs);
            }
            approaches.delete(id);
        });
    }

    public long usage(long id) {
        return evaluations.countByApproach(id);
    }
}
