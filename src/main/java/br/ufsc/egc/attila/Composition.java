package br.ufsc.egc.attila;

import br.ufsc.egc.attila.application.ApproachService;
import br.ufsc.egc.attila.application.BackupService;
import br.ufsc.egc.attila.application.EvaluationService;
import br.ufsc.egc.attila.application.ImportExportService;
import br.ufsc.egc.attila.application.PreferencesService;
import br.ufsc.egc.attila.application.RecoveryService;
import br.ufsc.egc.attila.application.UndoManager;
import br.ufsc.egc.attila.application.VirtualWorldService;
import br.ufsc.egc.attila.domain.model.CriteriaCatalog;
import br.ufsc.egc.attila.infrastructure.config.AppInfo;
import br.ufsc.egc.attila.infrastructure.config.AppPaths;
import br.ufsc.egc.attila.infrastructure.db.Database;
import br.ufsc.egc.attila.infrastructure.db.Migrations;
import br.ufsc.egc.attila.infrastructure.db.SqliteApproachRepository;
import br.ufsc.egc.attila.infrastructure.db.SqliteDataStore;
import br.ufsc.egc.attila.infrastructure.db.SqliteEvaluationRepository;
import br.ufsc.egc.attila.infrastructure.db.SqliteVirtualWorldRepository;
import br.ufsc.egc.attila.infrastructure.io.PdfReportWriter;
import br.ufsc.egc.attila.ui.AppContext;
import java.time.Clock;

/**
 * Ponto de composição (composition root): monta banco, repositórios e serviços a partir das
 * pastas de dados. Não depende de JavaFX, o que permite testá-lo.
 */
public final class Composition implements AutoCloseable {

    /** Quantidade de backups automáticos mantidos. */
    public static final int AUTO_BACKUPS_KEPT = 5;
    /** Limite de ações que podem ser desfeitas na sessão (RF12). */
    public static final int UNDO_LIMIT = 50;

    private final Database database;
    private final AppContext context;

    private Composition(Database database, AppContext context) {
        this.database = database;
        this.context = context;
    }

    /**
     * Abre o banco, aplica as migrações pendentes (RD03/RNF08) e monta as dependências.
     *
     * @throws br.ufsc.egc.attila.infrastructure.db.SchemaVersionException se o banco for de versão
     *         mais nova que o sistema
     */
    public static Composition create(AppPaths paths) {
        Database db = new Database(paths.databaseFile());
        try {
            Migrations.migrate(db);
        } catch (RuntimeException e) {
            db.close();
            throw e;
        }
        var evaluationRepo = new SqliteEvaluationRepository(db);
        var worldRepo = new SqliteVirtualWorldRepository(db);
        var approachRepo = new SqliteApproachRepository(db);
        var dataStore = new SqliteDataStore(db);
        CriteriaCatalog catalog = CriteriaCatalog.standard();

        EvaluationService evaluations = new EvaluationService(evaluationRepo, worldRepo, approachRepo, db, catalog);
        VirtualWorldService worlds = new VirtualWorldService(worldRepo, evaluationRepo, db);
        ApproachService approaches = new ApproachService(approachRepo, evaluationRepo, db);
        ImportExportService importExport = new ImportExportService(evaluationRepo, worldRepo, approachRepo,
                evaluations, db, catalog, dataStore::schemaVersion);
        BackupService backup = new BackupService(dataStore, paths.backupsDir(), AppInfo.VERSION, Clock.systemDefaultZone());
        PreferencesService preferences = new PreferencesService(paths.preferencesFile());
        RecoveryService recovery = new RecoveryService(paths.sessionLockFile(), paths.draftsDir());

        AppContext ctx = new AppContext(paths, dataStore, evaluations, worlds, approaches, importExport, backup,
                preferences, recovery, new UndoManager(UNDO_LIMIT), new PdfReportWriter());
        return new Composition(db, ctx);
    }

    public AppContext context() {
        return context;
    }

    /** Pasta dos backups automáticos. */
    public java.nio.file.Path autoBackupDir() {
        return context.paths().backupsDir().resolve("auto");
    }

    @Override
    public void close() {
        database.close();
    }
}
