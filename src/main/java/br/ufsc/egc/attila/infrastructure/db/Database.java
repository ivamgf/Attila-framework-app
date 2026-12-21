package br.ufsc.egc.attila.infrastructure.db;

import br.ufsc.egc.attila.domain.exception.DomainException;
import br.ufsc.egc.attila.domain.repository.TransactionRunner;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.sqlite.SQLiteConfig;

/**
 * Banco SQLite embutido. Aplicação monousuário: uma conexão protegida por um lock
 * reentrante, para que tarefas em segundo plano não misturem transações.
 *
 * <p>RNF06: WAL + synchronous FULL + transações explícitas garantem que uma queda de
 * energia não corrompa o banco.</p>
 */
public final class Database implements TransactionRunner, AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(Database.class);

    private final Path file;
    private final ReentrantLock lock = new ReentrantLock();
    private Connection connection;
    private int txDepth;

    public Database(Path file) {
        this.file = file.toAbsolutePath();
        open();
    }

    public Path file() {
        return file;
    }

    private void open() {
        try {
            Files.createDirectories(file.getParent());
            SQLiteConfig config = new SQLiteConfig();
            config.enforceForeignKeys(true);
            config.setJournalMode(SQLiteConfig.JournalMode.WAL);
            config.setSynchronous(SQLiteConfig.SynchronousMode.FULL);
            config.setBusyTimeout(5000);
            connection = config.createConnection("jdbc:sqlite:" + file);
            LOG.info("Banco aberto");
        } catch (Exception e) {
            throw new DomainException("error.database", "Não foi possível abrir o banco de dados", e);
        }
    }

    /** Executa uma operação com a conexão, de forma exclusiva. */
    public <T> T call(SqlFunction<T> fn) {
        lock.lock();
        try {
            return fn.apply(connection);
        } catch (SQLException | java.io.IOException e) {
            throw new DomainException("error.database", "Erro de banco de dados: " + e.getMessage(), e);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public <T> T inTransaction(Supplier<T> work) {
        lock.lock();
        try {
            boolean outer = txDepth == 0;
            if (outer) {
                connection.setAutoCommit(false);
            }
            txDepth++;
            try {
                T result = work.get();
                txDepth--;
                if (outer) {
                    connection.commit();
                }
                return result;
            } catch (RuntimeException e) {
                txDepth--;
                if (outer) {
                    connection.rollback();
                }
                throw e;
            } finally {
                if (outer) {
                    connection.setAutoCommit(true);
                }
            }
        } catch (SQLException e) {
            throw new DomainException("error.database", "Erro de transação: " + e.getMessage(), e);
        } finally {
            lock.unlock();
        }
    }

    /** Cópia consistente do banco, mesmo com o app aberto (VACUUM INTO). */
    public void copyTo(Path target) {
        call(c -> {
            Files.deleteIfExists(target);
            try (Statement st = c.createStatement()) {
                st.execute("VACUUM INTO '" + target.toAbsolutePath().toString().replace("'", "''") + "'");
            }
            return null;
        });
    }

    /**
     * Substitui o arquivo do banco por outro (restauração). A conexão é fechada,
     * o arquivo é trocado e reaberto.
     */
    public void replaceWith(Path source) {
        lock.lock();
        try {
            closeQuietly();
            Path tmp = file.resolveSibling(file.getFileName() + ".restore");
            Files.copy(source, tmp, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            Files.deleteIfExists(Path.of(file + "-wal"));
            Files.deleteIfExists(Path.of(file + "-shm"));
            Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            open();
        } catch (java.io.IOException e) {
            open();
            throw new DomainException("error.restore", "Falha ao substituir o banco: " + e.getMessage(), e);
        } finally {
            lock.unlock();
        }
    }

    private void closeQuietly() {
        try {
            if (connection != null && !connection.isClosed()) {
                try (Statement st = connection.createStatement()) {
                    st.execute("PRAGMA wal_checkpoint(TRUNCATE)");
                }
                connection.close();
            }
        } catch (SQLException e) {
            LOG.warn("Falha ao fechar o banco: {}", e.getMessage());
        }
    }

    @Override
    public void close() {
        lock.lock();
        try {
            closeQuietly();
        } finally {
            lock.unlock();
        }
    }

    /** Função que usa a conexão e pode lançar SQLException. */
    @FunctionalInterface
    public interface SqlFunction<T> {
        T apply(Connection c) throws SQLException, java.io.IOException;
    }
}
