package br.ufsc.egc.attila;

import static br.ufsc.egc.attila.ui.I18n.t;

import br.ufsc.egc.attila.application.Preferences;
import br.ufsc.egc.attila.application.RecoveryService;
import br.ufsc.egc.attila.infrastructure.config.AppInfo;
import br.ufsc.egc.attila.infrastructure.config.AppPaths;
import br.ufsc.egc.attila.ui.AppContext;
import br.ufsc.egc.attila.ui.Async;
import br.ufsc.egc.attila.ui.I18n;
import br.ufsc.egc.attila.ui.MainWindow;
import br.ufsc.egc.attila.ui.Navigator;
import br.ufsc.egc.attila.ui.ThemeManager;
import br.ufsc.egc.attila.ui.component.Dialogs;
import br.ufsc.egc.attila.ui.view.TutorialDialog;
import java.util.List;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.stage.Screen;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Aplicação JavaFX: abre direto na tela principal, sem cadastro nem login (RF01/UC01),
 * restaura a janela, avisa sobre fechamento inesperado (UC10) e, ao sair, grava as
 * preferências, faz o backup automático (se ativado) e fecha o banco.
 */
public final class App extends Application {

    private static final Logger LOG = LoggerFactory.getLogger(App.class);

    /** Definido pelo {@link Launcher}; se ausente, detectado no {@link #init()}. */
    static AppPaths paths;

    private Composition composition;
    private Throwable startupError;
    private Stage stage;

    @Override
    public void init() {
        try {
            if (paths == null) {
                paths = AppPaths.detect();
            }
            composition = Composition.create(paths);
            I18n.setLanguage(composition.context().preferences().get().getLanguage());
            LOG.info("{} {} iniciado", AppInfo.NAME, AppInfo.VERSION);
        } catch (Throwable e) {
            LOG.error("Falha ao iniciar", e);
            startupError = e;
        }
    }

    @Override
    public void start(Stage primaryStage) {
        this.stage = primaryStage;
        setIcons(primaryStage);
        if (startupError != null) {
            Dialogs.error(null, t("startup.error.title"), I18n.error(startupError));
            Platform.exit();
            return;
        }
        AppContext ctx = composition.context();
        boolean unclean = ctx.recovery().startSession();
        ThemeManager.loadFonts();
        MainWindow window = new MainWindow(ctx, primaryStage);
        restoreGeometry(primaryStage, ctx.preferences().get());
        primaryStage.setOnCloseRequest(e -> saveGeometry());
        window.show(Navigator.Section.HOME);
        primaryStage.show();

        Platform.runLater(() -> {
            if (unclean) {
                offerRecovery(ctx, window);
            } else if (!ctx.preferences().get().isTutorialSeen()) {
                TutorialDialog.show(primaryStage, ctx);
            }
        });
    }

    /** Ícone da janela e da barra de tarefas, em vários tamanhos. */
    private static void setIcons(Stage stage) {
        for (int size : new int[] {16, 32, 48, 64, 128, 256}) {
            var url = App.class.getResource("/br/ufsc/egc/attila/icons/attila-" + size + ".png");
            if (url != null) {
                stage.getIcons().add(new Image(url.toExternalForm()));
            }
        }
    }

    /** UC10: os dados confirmados estão íntegros; edições não concluídas podem ser retomadas. */
    private void offerRecovery(AppContext ctx, Navigator nav) {
        List<RecoveryService.Draft> drafts = ctx.recovery().drafts();
        if (drafts.isEmpty()) {
            Dialogs.info(stage, t("startup.recovery.title"), t("startup.recovery.clean"));
            return;
        }
        RecoveryService.Draft d = drafts.get(0);
        int choice = Dialogs.choose(stage, t("startup.recovery.title"),
                t("startup.recovery.drafts", drafts.size()),
                t("startup.recovery.open"), t("recovery.discard"), t("recovery.later"));
        if (choice == 0) {
            String key = d.key();
            Long id = key.endsWith("-new") ? null : Long.valueOf(key.substring(key.lastIndexOf('-') + 1));
            nav.openEvaluation(id);
        } else if (choice == 1) {
            drafts.forEach(x -> ctx.recovery().discardDraft(x.key()));
        }
    }

    private static void restoreGeometry(Stage s, Preferences p) {
        s.setWidth(p.getWindowWidth());
        s.setHeight(p.getWindowHeight());
        if (!Double.isNaN(p.getWindowX()) && !Double.isNaN(p.getWindowY())
                && !Screen.getScreensForRectangle(new Rectangle2D(p.getWindowX(), p.getWindowY(), 100, 100)).isEmpty()) {
            s.setX(p.getWindowX());
            s.setY(p.getWindowY());
        } else {
            s.centerOnScreen();
        }
        s.setMaximized(p.isWindowMaximized());
        s.setMinWidth(800);
        s.setMinHeight(560);
    }

    private void saveGeometry() {
        if (composition == null || stage == null) {
            return;
        }
        Preferences p = composition.context().preferences().get();
        p.setWindowMaximized(stage.isMaximized());
        if (!stage.isMaximized()) {
            p.setWindowX(stage.getX());
            p.setWindowY(stage.getY());
            p.setWindowWidth(stage.getWidth());
            p.setWindowHeight(stage.getHeight());
        }
        composition.context().preferences().update(p);
    }

    @Override
    public void stop() {
        Async.shutdown();
        if (composition == null) {
            return;
        }
        AppContext ctx = composition.context();
        if (ctx.preferences().get().isAutoBackupOnExit()) {
            try {
                ctx.backup().autoBackup(composition.autoBackupDir(), Composition.AUTO_BACKUPS_KEPT);
            } catch (RuntimeException e) {
                LOG.warn("Backup automático falhou: {}", e.getMessage());
            }
        }
        if (startupError == null) {
            ctx.recovery().endSession();
        }
        composition.close();
        LOG.info("Encerrado normalmente");
    }
}
