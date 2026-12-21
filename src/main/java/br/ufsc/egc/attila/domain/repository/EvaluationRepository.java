package br.ufsc.egc.attila.domain.repository;

import br.ufsc.egc.attila.domain.model.ChecklistType;
import br.ufsc.egc.attila.domain.model.Evaluation;
import br.ufsc.egc.attila.domain.model.Participant;
import br.ufsc.egc.attila.domain.model.ScoreEntry;
import java.util.List;
import java.util.Optional;

/** Persistência das avaliações, respostas dos checklists e participantes. */
public interface EvaluationRepository {

    Evaluation insert(Evaluation evaluation);

    Evaluation update(Evaluation evaluation);

    void delete(long id);

    Optional<Evaluation> findById(long id);

    Optional<Evaluation> findByUuid(String uuid);

    List<EvaluationRow> search(EvaluationQuery query);

    long count();

    long countByVirtualWorld(long virtualWorldId);

    long countByApproach(long approachId);

    // respostas de checklists (fases 2 e 3)
    void saveScore(long evaluationId, ChecklistType type, ScoreEntry entry);

    void removeScore(long evaluationId, ChecklistType type, String criterionCode);

    List<ScoreEntry> scores(long evaluationId, ChecklistType type);

    // participantes e questionários (fase 4)
    Participant insertParticipant(Participant participant);

    Participant updateParticipant(Participant participant);

    void deleteParticipant(long participantId);

    List<Participant> participants(long evaluationId);

    void saveParticipantScore(long participantId, ScoreEntry entry);

    void removeParticipantScore(long participantId, String criterionCode);

    List<ScoreEntry> participantScores(long participantId);
}
