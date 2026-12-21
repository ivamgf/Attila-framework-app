package br.ufsc.egc.attila.infrastructure.db;

import br.ufsc.egc.attila.domain.exception.DomainException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Migrações versionadas do esquema (RD03, RNF08). A versão fica na tabela
 * {@code schema_version}; versões pendentes são aplicadas em transação no startup
 * ou ao restaurar um backup antigo (RN06).
 */
public final class Migrations {

    private static final Logger LOG = LoggerFactory.getLogger(Migrations.class);
    private static final String BASE = "/br/ufsc/egc/attila/db/migration/";

    /** Lista ordenada de migrações. Adicione novas versões ao final. */
    static final List<String> SCRIPTS = List.of(
            "V1__init.sql",
            "V2__seed_approaches.sql",
            "V3__remove_seeded_tools.sql");

    public static final int CURRENT_VERSION = SCRIPTS.size();

    private Migrations() {
    }

    /** Aplica as migrações pendentes. Recusa bancos de versão mais nova que o app. */
    public static int migrate(Database db) {
        return db.inTransaction(() -> db.call(c -> {
            ensureVersionTable(c);
            int current = version(c);
            if (current > CURRENT_VERSION) {
                throw new SchemaVersionException(current, CURRENT_VERSION);
            }
            for (int v = current + 1; v <= CURRENT_VERSION; v++) {
                String script = SCRIPTS.get(v - 1);
                LOG.info("Aplicando migração {}", script);
                execute(c, read(script));
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO schema_version (version, script, installed_on) VALUES (?, ?, ?)")) {
                    ps.setInt(1, v);
                    ps.setString(2, script);
                    ps.setString(3, Instant.now().toString());
                    ps.executeUpdate();
                }
            }
            return CURRENT_VERSION;
        }));
    }

    public static int version(Database db) {
        return db.call(c -> {
            ensureVersionTable(c);
            return version(c);
        });
    }

    private static void ensureVersionTable(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS schema_version ("
                    + "version INTEGER PRIMARY KEY, script TEXT NOT NULL, installed_on TEXT NOT NULL)");
        }
    }

    private static int version(Connection c) throws SQLException {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(version), 0) FROM schema_version")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static String read(String script) {
        try (InputStream in = Migrations.class.getResourceAsStream(BASE + script)) {
            if (in == null) {
                throw new DomainException("error.database", "Migração ausente: " + script);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DomainException("error.database", "Falha ao ler migração " + script, e);
        }
    }

    static List<String> statements(String sql) {
        StringBuilder clean = new StringBuilder();
        for (String line : sql.split("\\R")) {
            String t = line.strip();
            if (!t.startsWith("--")) {
                clean.append(line).append('\n');
            }
        }
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inString = false;
        for (char ch : clean.toString().toCharArray()) {
            if (ch == '\'') {
                inString = !inString;
            }
            if (ch == ';' && !inString) {
                if (!current.toString().isBlank()) {
                    result.add(current.toString().strip());
                }
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        if (!current.toString().isBlank()) {
            result.add(current.toString().strip());
        }
        return result;
    }

    private static void execute(Connection c, String sql) throws SQLException {
        try (Statement st = c.createStatement()) {
            for (String s : statements(sql)) {
                st.execute(s);
            }
        }
    }
}
