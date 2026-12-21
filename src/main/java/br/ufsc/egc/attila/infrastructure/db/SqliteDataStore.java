package br.ufsc.egc.attila.infrastructure.db;

import br.ufsc.egc.attila.application.DataStore;
import br.ufsc.egc.attila.domain.exception.DomainException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.sqlite.SQLiteConfig;

/** Implementação de {@link DataStore} sobre o banco SQLite. */
public final class SqliteDataStore implements DataStore {

    private final Database db;

    public SqliteDataStore(Database db) {
        this.db = db;
    }

    @Override
    public Path file() {
        return db.file();
    }

    @Override
    public void copyTo(Path target) {
        db.copyTo(target);
    }

    @Override
    public void replaceWith(Path databaseFile) {
        db.replaceWith(databaseFile);
        Migrations.migrate(db);
    }

    @Override
    public int schemaVersion() {
        return Migrations.version(db);
    }

    @Override
    public int supportedSchemaVersion() {
        return Migrations.CURRENT_VERSION;
    }

    @Override
    public int inspect(Path databaseFile) {
        SQLiteConfig cfg = new SQLiteConfig();
        cfg.setReadOnly(true);
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.toAbsolutePath(), cfg.toProperties());
             Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("PRAGMA quick_check")) {
                if (!rs.next() || !"ok".equalsIgnoreCase(rs.getString(1))) {
                    throw new DomainException("error.restore.corrupted", "Banco do backup está corrompido");
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(version), 0) FROM schema_version")) {
                int v = rs.next() ? rs.getInt(1) : 0;
                if (v <= 0) {
                    throw new DomainException("error.restore.corrupted", "Backup sem versão de esquema");
                }
                return v;
            }
        } catch (SQLException e) {
            throw new DomainException("error.restore.corrupted", "Arquivo não é um banco válido: " + e.getMessage(), e);
        }
    }
}
