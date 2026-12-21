package br.ufsc.egc.attila.infrastructure.db;

import br.ufsc.egc.attila.domain.model.AssistiveApproach;
import br.ufsc.egc.attila.domain.repository.ApproachRepository;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Repositório SQLite de ferramentas assistivas. */
public final class SqliteApproachRepository implements ApproachRepository {

    private static final String COLS = "id, uuid, name, vendor, technology, reference, description, created_at, updated_at";
    private final Database db;

    public SqliteApproachRepository(Database db) {
        this.db = db;
    }

    @Override
    public AssistiveApproach insert(AssistiveApproach a) {
        return db.call(c -> {
            Instant now = Instant.now();
            Instant created = a.createdAt() != null ? a.createdAt() : now;
            Instant updated = a.updatedAt() != null ? a.updatedAt() : now;
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO assistive_approaches (uuid, name, vendor, technology, reference, description, created_at, updated_at)"
                            + " VALUES (?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, a.uuid());
                ps.setString(2, a.name());
                Jdbc.setString(ps, 3, a.vendor());
                Jdbc.setString(ps, 4, a.technology());
                Jdbc.setString(ps, 5, a.reference());
                Jdbc.setString(ps, 6, a.description());
                ps.setString(7, created.toString());
                ps.setString(8, updated.toString());
                ps.executeUpdate();
                return new AssistiveApproach(Jdbc.generatedId(ps), a.uuid(), a.name(), a.vendor(), a.technology(),
                        a.reference(), a.description(), created, updated);
            }
        });
    }

    @Override
    public AssistiveApproach update(AssistiveApproach a) {
        return db.call(c -> {
            Instant now = Instant.now();
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE assistive_approaches SET name=?, vendor=?, technology=?, reference=?, description=?, updated_at=? WHERE id=?")) {
                ps.setString(1, a.name());
                Jdbc.setString(ps, 2, a.vendor());
                Jdbc.setString(ps, 3, a.technology());
                Jdbc.setString(ps, 4, a.reference());
                Jdbc.setString(ps, 5, a.description());
                ps.setString(6, now.toString());
                ps.setLong(7, a.id());
                ps.executeUpdate();
            }
            return new AssistiveApproach(a.id(), a.uuid(), a.name(), a.vendor(), a.technology(), a.reference(),
                    a.description(), a.createdAt(), now);
        });
    }

    @Override
    public void delete(long id) {
        db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM assistive_approaches WHERE id=?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public Optional<AssistiveApproach> findById(long id) {
        return one("SELECT " + COLS + " FROM assistive_approaches WHERE id=?", id);
    }

    @Override
    public Optional<AssistiveApproach> findByUuid(String uuid) {
        return one("SELECT " + COLS + " FROM assistive_approaches WHERE uuid=?", uuid);
    }

    @Override
    public Optional<AssistiveApproach> findByName(String name) {
        return one("SELECT " + COLS + " FROM assistive_approaches WHERE lower(name)=lower(?)", name);
    }

    @Override
    public List<AssistiveApproach> findAll(String text) {
        return db.call(c -> {
            boolean filter = text != null && !text.isBlank();
            String sql = "SELECT " + COLS + " FROM assistive_approaches"
                    + (filter ? " WHERE lower(name) LIKE ? ESCAPE '\\' OR lower(COALESCE(vendor,'')) LIKE ? ESCAPE '\\'" : "")
                    + " ORDER BY name COLLATE NOCASE";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                if (filter) {
                    ps.setString(1, Jdbc.like(text));
                    ps.setString(2, Jdbc.like(text));
                }
                List<AssistiveApproach> list = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(map(rs));
                    }
                }
                return list;
            }
        });
    }

    private Optional<AssistiveApproach> one(String sql, Object param) {
        return db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setObject(1, param);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        });
    }

    private static AssistiveApproach map(ResultSet rs) throws SQLException {
        return new AssistiveApproach(rs.getLong("id"), rs.getString("uuid"), rs.getString("name"),
                rs.getString("vendor"), rs.getString("technology"), rs.getString("reference"),
                rs.getString("description"), Jdbc.instant(rs, "created_at"), Jdbc.instant(rs, "updated_at"));
    }
}
