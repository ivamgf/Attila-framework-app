package br.ufsc.egc.attila.infrastructure.db;

import br.ufsc.egc.attila.domain.model.Asset;
import br.ufsc.egc.attila.domain.model.AssetType;
import br.ufsc.egc.attila.domain.model.VirtualWorld;
import br.ufsc.egc.attila.domain.repository.VirtualWorldRepository;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Repositório SQLite de virtual worlds e assets. */
public final class SqliteVirtualWorldRepository implements VirtualWorldRepository {

    private static final String COLS =
            "id, uuid, name, platform, url, learning_context, description, created_at, updated_at";
    private final Database db;

    public SqliteVirtualWorldRepository(Database db) {
        this.db = db;
    }

    @Override
    public VirtualWorld insert(VirtualWorld w) {
        return db.call(c -> {
            Instant now = Instant.now();
            Instant created = w.createdAt() != null ? w.createdAt() : now;
            Instant updated = w.updatedAt() != null ? w.updatedAt() : now;
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO virtual_worlds (uuid, name, platform, url, learning_context, description, created_at, updated_at)"
                            + " VALUES (?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, w.uuid());
                ps.setString(2, w.name());
                ps.setString(3, w.platform());
                Jdbc.setString(ps, 4, w.url());
                Jdbc.setString(ps, 5, w.learningContext());
                Jdbc.setString(ps, 6, w.description());
                ps.setString(7, created.toString());
                ps.setString(8, updated.toString());
                ps.executeUpdate();
                return w.withId(Jdbc.generatedId(ps)).withTimestamps(created, updated);
            }
        });
    }

    @Override
    public VirtualWorld update(VirtualWorld w) {
        return db.call(c -> {
            Instant now = Instant.now();
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE virtual_worlds SET name=?, platform=?, url=?, learning_context=?, description=?, updated_at=? WHERE id=?")) {
                ps.setString(1, w.name());
                ps.setString(2, w.platform());
                Jdbc.setString(ps, 3, w.url());
                Jdbc.setString(ps, 4, w.learningContext());
                Jdbc.setString(ps, 5, w.description());
                ps.setString(6, now.toString());
                ps.setLong(7, w.id());
                ps.executeUpdate();
            }
            return w.withTimestamps(w.createdAt(), now);
        });
    }

    @Override
    public void delete(long id) {
        db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM virtual_worlds WHERE id=?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public Optional<VirtualWorld> findById(long id) {
        return one("SELECT " + COLS + " FROM virtual_worlds WHERE id=?", id);
    }

    @Override
    public Optional<VirtualWorld> findByUuid(String uuid) {
        return one("SELECT " + COLS + " FROM virtual_worlds WHERE uuid=?", uuid);
    }

    @Override
    public Optional<VirtualWorld> findByName(String name) {
        return one("SELECT " + COLS + " FROM virtual_worlds WHERE lower(name)=lower(?)", name);
    }

    @Override
    public List<VirtualWorld> findAll(String text) {
        return db.call(c -> {
            boolean filter = text != null && !text.isBlank();
            String sql = "SELECT " + COLS + " FROM virtual_worlds"
                    + (filter ? " WHERE lower(name) LIKE ? ESCAPE '\\' OR lower(platform) LIKE ? ESCAPE '\\'"
                    + " OR lower(COALESCE(learning_context,'')) LIKE ? ESCAPE '\\'" : "")
                    + " ORDER BY name COLLATE NOCASE";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                if (filter) {
                    for (int i = 1; i <= 3; i++) {
                        ps.setString(i, Jdbc.like(text));
                    }
                }
                List<VirtualWorld> list = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(map(rs));
                    }
                }
                return list;
            }
        });
    }

    @Override
    public Asset insertAsset(Asset a) {
        return db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO assets (virtual_world_id, name, type, alt_text, color, level_of_detail, dimensions, scale, description)"
                            + " VALUES (?,?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
                bindAsset(ps, a);
                ps.executeUpdate();
                return a.withId(Jdbc.generatedId(ps));
            }
        });
    }

    @Override
    public Asset updateAsset(Asset a) {
        return db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE assets SET virtual_world_id=?, name=?, type=?, alt_text=?, color=?, level_of_detail=?,"
                            + " dimensions=?, scale=?, description=? WHERE id=?")) {
                bindAsset(ps, a);
                ps.setLong(10, a.id());
                ps.executeUpdate();
                return a;
            }
        });
    }

    private static void bindAsset(PreparedStatement ps, Asset a) throws SQLException {
        ps.setLong(1, a.virtualWorldId());
        ps.setString(2, a.name());
        ps.setString(3, a.type().name());
        Jdbc.setString(ps, 4, a.altText());
        Jdbc.setString(ps, 5, a.color());
        Jdbc.setString(ps, 6, a.levelOfDetail());
        Jdbc.setString(ps, 7, a.dimensions());
        Jdbc.setString(ps, 8, a.scale());
        Jdbc.setString(ps, 9, a.description());
    }

    @Override
    public void deleteAsset(long assetId) {
        db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM assets WHERE id=?")) {
                ps.setLong(1, assetId);
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public List<Asset> assets(long virtualWorldId) {
        return db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT * FROM assets WHERE virtual_world_id=? ORDER BY type, name COLLATE NOCASE")) {
                ps.setLong(1, virtualWorldId);
                List<Asset> list = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new Asset(rs.getLong("id"), rs.getLong("virtual_world_id"), rs.getString("name"),
                                AssetType.valueOf(rs.getString("type")), rs.getString("alt_text"), rs.getString("color"),
                                rs.getString("level_of_detail"), rs.getString("dimensions"), rs.getString("scale"),
                                rs.getString("description")));
                    }
                }
                return list;
            }
        });
    }

    private Optional<VirtualWorld> one(String sql, Object param) {
        return db.call(c -> {
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setObject(1, param);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(map(rs)) : Optional.empty();
                }
            }
        });
    }

    private static VirtualWorld map(ResultSet rs) throws SQLException {
        return new VirtualWorld(rs.getLong("id"), rs.getString("uuid"), rs.getString("name"), rs.getString("platform"),
                rs.getString("url"), rs.getString("learning_context"), rs.getString("description"),
                Jdbc.instant(rs, "created_at"), Jdbc.instant(rs, "updated_at"));
    }
}
