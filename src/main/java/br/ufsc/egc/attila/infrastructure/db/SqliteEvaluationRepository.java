package br.ufsc.egc.attila.infrastructure.db;

import br.ufsc.egc.attila.domain.model.ChecklistType;
import br.ufsc.egc.attila.domain.model.Evaluation;
import br.ufsc.egc.attila.domain.model.EvaluationStatus;
import br.ufsc.egc.attila.domain.model.Participant;
import br.ufsc.egc.attila.domain.model.ScoreEntry;
import br.ufsc.egc.attila.domain.model.VisionCondition;
import br.ufsc.egc.attila.domain.repository.EvaluationQuery;
import br.ufsc.egc.attila.domain.repository.EvaluationRepository;
import br.ufsc.egc.attila.domain.repository.EvaluationRow;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Repositório SQLite de avaliações, respostas e participantes. */
public final class SqliteEvaluationRepository implements EvaluationRepository {

    private static final String COLS = "id, uuid, title, virtual_world_id, approach_id, evaluator, status, notes,"
            + " recommendations, created_at, updated_at";
    private final Database db;

    public SqliteEvaluationRepository(Database db) {
        this.db = db;
    }

    @Override
    public Evaluation insert(Evaluation e) {
        return db.call(c -> {
            Instant now = Instant.now();
            Instant created = e.createdAt() != null ? e.createdAt() : now;
            Instant updated = e.updatedAt() != null ? e.updatedAt() : now;
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO evaluations (uuid, title, virtual_world_id, approach_id, evaluator, status, notes,"
                            + " recommendations, created_at, updated_at) VALUES (?,?,?,?,?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, e.uuid());
                ps.setString(2, e.title());
                ps.setLong(3, e.virtualWorldId());
                Jdbc.setLong(ps, 4, e.approachId());
                Jdbc.setString(ps, 5, e.evaluator());
                ps.setString(6, e.status().name());
                Jdbc.setString(ps, 7, e.notes());
                Jdbc.setString(ps, 8, e.recommendations());
                ps.setString(9, created.toString());
                ps.setString(10, updated.toString());
                ps.executeUpdate();
                return new Evaluation(Jdbc.generatedId(ps), e.uuid(), e.title(), e.virtualWorldId(), e.approachId(),
                        e.evaluator(), e.status(), e.notes(), e.recommendations(), created, updated);
            }
        });
    }

    @Override
    public Evaluation update(Evaluation e) {
        return db.call(c -> {
            Instant now = Instant.now();
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE evaluations SET title=?, virtual_world_id=?, approach_id=?, evaluator=?, status=?, notes=?,"
                            + " recommendations=?, updated_at=? WHERE id=?")) {
                ps.setString(1, e.title());
                ps.setLong(2, e.virtualWorldId());
                Jdbc.setLong(ps, 3, e.approachId());
                Jdbc.setString(ps, 4, e.evaluator());
                ps.setString(5, e.status().name());
                Jdbc.setString(ps, 6, e.notes());
                Jdbc.setString(ps, 7, e.recommendations());
                ps.setString(8, now.toString());
                ps.setLong(9, e.id());
                ps.executeUpdate();
            }
            return new Evaluation(e.id(), e.uuid(), e.title(), e.virtualWorldId(), e.approachId(), e.evaluator(),
                    e.status(), e.notes(), e.recommendations(), e.createdAt(), now);
        });
    }

    @Override
    public void delete(long id) {
        exec("DELETE FROM evaluations WHERE id=?", id);
    }

    @Override
    public Optional<Evaluation> findById(long id) {
        return one("SELECT " + COLS + " FROM evaluations WHERE id=?", id);
    }

    @Override
    public Optional<Evaluation> findByUuid(String uuid) {
        return one("SELECT " + COLS + " FROM evaluations WHERE uuid=?", uuid);
    }

    @Override
    public List<EvaluationRow> search(EvaluationQuery q) {
        return db.call(c -> {
            StringBuilder sql = new StringBuilder(
                    "SELECT e.id, e.uuid, e.title, w.name AS world, a.name AS approach, e.evaluator, e.status,"
                            + " e.created_at, e.updated_at FROM evaluations e"
                            + " JOIN virtual_worlds w ON w.id = e.virtual_world_id"
                            + " LEFT JOIN assistive_approaches a ON a.id = e.approach_id WHERE 1=1");
            List<Object> params = new ArrayList<>();
            if (q.text() != null && !q.text().isBlank()) {
                sql.append(" AND (lower(e.title) LIKE ? ESCAPE '\\' OR lower(COALESCE(e.evaluator,'')) LIKE ? ESCAPE '\\'"
                        + " OR lower(w.name) LIKE ? ESCAPE '\\' OR lower(COALESCE(a.name,'')) LIKE ? ESCAPE '\\')");
                String like = Jdbc.like(q.text());
                for (int i = 0; i < 4; i++) {
                    params.add(like);
                }
            }
            if (q.status() != null) {
                sql.append(" AND e.status = ?");
                params.add(q.status().name());
            }
            if (q.virtualWorldId() != null) {
                sql.append(" AND e.virtual_world_id = ?");
                params.add(q.virtualWorldId());
            }
            String column = switch (q.sortField()) {
                case TITLE -> "e.title COLLATE NOCASE";
                case STATUS -> "e.status";
                case EVALUATOR -> "e.evaluator COLLATE NOCASE";
                case CREATED_AT -> "e.created_at";
                case UPDATED_AT -> "e.updated_at";
            };
            sql.append(" ORDER BY ").append(column).append(q.ascending() ? " ASC" : " DESC").append(", e.id DESC");
            try (PreparedStatement ps = c.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                List<EvaluationRow> rows = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        rows.add(new EvaluationRow(rs.getLong("id"), rs.getString("uuid"), rs.getString("title"),
                                rs.getString("world"), rs.getString("approach"), rs.getString("evaluator"),
                                EvaluationStatus.valueOf(rs.getString("status")), Jdbc.instant(rs, "created_at"),
                                Jdbc.instant(rs, "updated_at")));
                    }
                }
                return rows;
            }
        });
    }

    @Override
    public long count() {
        return scalar("SELECT COUNT(*) FROM evaluations", null);
    }

    @Override
    public long countByVirtualWorld(long virtualWorldId) {
        return scalar("SELECT COUNT(*) FROM evaluations WHERE virtual_world_id=?", virtualWorldId);
    }

    @Override
    public long countByApproach(long approachId) {
        return scalar("SELECT COUNT(*) FROM evaluations WHERE approach_id=?", approachId);
    }

    // ------------------------------------------------------------------ respostas

    @Override
    public void saveScore(long evaluationId, ChecklistType type, ScoreEntry entry) {
        db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO checklist_scores (evaluation_id, checklist_type, criterion_code, likert, note, updated_at)"
                            + " VALUES (?,?,?,?,?,?) ON CONFLICT (evaluation_id, checklist_type, criterion_code)"
                            + " DO UPDATE SET likert=excluded.likert, note=excluded.note, updated_at=excluded.updated_at")) {
                ps.setLong(1, evaluationId);
                ps.setString(2, type.name());
                ps.setString(3, entry.criterionCode());
                ps.setInt(4, entry.likert());
                Jdbc.setString(ps, 5, entry.note());
                ps.setString(6, Instant.now().toString());
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public void removeScore(long evaluationId, ChecklistType type, String criterionCode) {
        db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM checklist_scores WHERE evaluation_id=? AND checklist_type=? AND criterion_code=?")) {
                ps.setLong(1, evaluationId);
                ps.setString(2, type.name());
                ps.setString(3, criterionCode);
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public List<ScoreEntry> scores(long evaluationId, ChecklistType type) {
        return db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT criterion_code, likert, note FROM checklist_scores WHERE evaluation_id=? AND checklist_type=?"
                            + " ORDER BY criterion_code")) {
                ps.setLong(1, evaluationId);
                ps.setString(2, type.name());
                return readScores(ps);
            }
        });
    }

    // ------------------------------------------------------------------ participantes

    @Override
    public Participant insertParticipant(Participant p) {
        return db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO participants (evaluation_id, code, vision_condition, notes) VALUES (?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setLong(1, p.evaluationId());
                ps.setString(2, p.code());
                ps.setString(3, p.condition().name());
                Jdbc.setString(ps, 4, p.notes());
                ps.executeUpdate();
                return p.withId(Jdbc.generatedId(ps));
            }
        });
    }

    @Override
    public Participant updateParticipant(Participant p) {
        return db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE participants SET code=?, vision_condition=?, notes=? WHERE id=?")) {
                ps.setString(1, p.code());
                ps.setString(2, p.condition().name());
                Jdbc.setString(ps, 3, p.notes());
                ps.setLong(4, p.id());
                ps.executeUpdate();
                return p;
            }
        });
    }

    @Override
    public void deleteParticipant(long participantId) {
        exec("DELETE FROM participants WHERE id=?", participantId);
    }

    @Override
    public List<Participant> participants(long evaluationId) {
        return db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id, evaluation_id, code, vision_condition, notes FROM participants WHERE evaluation_id=? ORDER BY code")) {
                ps.setLong(1, evaluationId);
                List<Participant> list = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new Participant(rs.getLong("id"), rs.getLong("evaluation_id"), rs.getString("code"),
                                VisionCondition.valueOf(rs.getString("vision_condition")), rs.getString("notes")));
                    }
                }
                return list;
            }
        });
    }

    @Override
    public void saveParticipantScore(long participantId, ScoreEntry entry) {
        db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO participant_scores (participant_id, criterion_code, likert, note, updated_at)"
                            + " VALUES (?,?,?,?,?) ON CONFLICT (participant_id, criterion_code)"
                            + " DO UPDATE SET likert=excluded.likert, note=excluded.note, updated_at=excluded.updated_at")) {
                ps.setLong(1, participantId);
                ps.setString(2, entry.criterionCode());
                ps.setInt(3, entry.likert());
                Jdbc.setString(ps, 4, entry.note());
                ps.setString(5, Instant.now().toString());
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public void removeParticipantScore(long participantId, String criterionCode) {
        db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM participant_scores WHERE participant_id=? AND criterion_code=?")) {
                ps.setLong(1, participantId);
                ps.setString(2, criterionCode);
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public List<ScoreEntry> participantScores(long participantId) {
        return db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT criterion_code, likert, note FROM participant_scores WHERE participant_id=? ORDER BY criterion_code")) {
                ps.setLong(1, participantId);
                return readScores(ps);
            }
        });
    }

    // ------------------------------------------------------------------ auxiliares

    private static List<ScoreEntry> readScores(PreparedStatement ps) throws SQLException {
        List<ScoreEntry> list = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new ScoreEntry(rs.getString(1), rs.getInt(2), rs.getString(3)));
            }
        }
        return list;
    }

    private void exec(String sql, long id) {
        db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
            return null;
        });
    }

    private long scalar(String sql, Long param) {
        return db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                if (param != null) {
                    ps.setLong(1, param);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getLong(1) : 0L;
                }
            }
        });
    }

    private Optional<Evaluation> one(String sql, Object param) {
        return db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setObject(1, param);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(new Evaluation(rs.getLong("id"), rs.getString("uuid"), rs.getString("title"),
                            rs.getLong("virtual_world_id"), Jdbc.getLong(rs, "approach_id"), rs.getString("evaluator"),
                            EvaluationStatus.valueOf(rs.getString("status")), rs.getString("notes"),
                            rs.getString("recommendations"), Jdbc.instant(rs, "created_at"),
                            Jdbc.instant(rs, "updated_at")));
                }
            }
        });
    }
}
