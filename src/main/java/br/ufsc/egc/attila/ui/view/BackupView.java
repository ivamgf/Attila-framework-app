package br.ufsc.egc.attila.ui.view;

import static br.ufsc.egc.attila.ui.I18n.t;

import br.ufsc.egc.attila.application.BackupManifest;
import br.ufsc.egc.attila.application.BackupService;
import br.ufsc.egc.attila.application.Preferences;
import br.ufsc.egc.attila.ui.AppContext;
import br.ufsc.egc.attila.ui.Async;
import br.ufsc.egc.attila.ui.I18n;
import br.ufsc.egc.attila.ui.Navigator;
import br.ufsc.egc.attila.ui.Ui;
import br.ufsc.egc.attila.ui.View;
import br.ufsc.egc.attila.ui.component.Dialogs;
import br.ufsc.egc.attila.ui.component.Toast;
import java.nio.file.Path;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

/**
 * Backup e restauração manuais (RF09, UC09, RN05, RN06): a restauração pede confirmação,
 * gera uma cópia de segurança dos dados atuais e pode ser desfeita.
 */
public final class BackupView implements View {

    private final AppContext ctx;
    private final Navigator nav;
    private final Button undoRestore;
    private final ListView<Path> safety = new ListView<>();
    private final CheckBox autoBackup = new CheckBox(t("backup.auto"));
    private final Label lastInfo = Ui.muted("");
    private final Node node;

    public BackupView(AppContext ctx, Navigator nav) {
        this.ctx = ctx;
        this.nav = nav;
        Button backup = Ui.primary(t("backup.create"), e -> backup());
        Button restore = Ui.button(t("backup.restore"), "danger", e -> restore());
        undoRestore = Ui.button(t("backup.undo"), null, e -> undoRestore());
        autoBackup.setOnAction(e -> {
            Preferences p = ctx.preferences().get();
            p.setAutoBackupOnExit(autoBackup.isSelected());
            ctx.preferences().update(p);
        });
        autoBackup.setTooltip(new javafx.scene.control.Tooltip(t("backup.auto.help", ctx.paths().backupsDir())));
        safety.setPrefHeight(160);
        safety.setAccessibleText(t("backup.safety"));
        safety.setPlaceholder(Ui.muted(t("backup.safety.none")));
        safety.setCellFactory(lv -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(Path p, boolean empty) {
                super.updateItem(p, empty);
                setText(empty || p == null ? null : p.getFileName().toString());
            }
        });

        VBox create = Ui.card(Ui.heading(t("backup.create.title"), "h2"), Ui.muted(t("backup.create.text")),
                Ui.toolbar(backup), autoBackup, lastInfo);
        VBox rest = Ui.card(Ui.heading(t("backup.restore.title"), "h2"), Ui.muted(t("backup.restore.text")),
                Ui.toolbar(restore, undoRestore), Ui.heading(t("backup.safety"), "h4"), safety,
                Ui.muted(t("backup.safety.location", ctx.paths().backupsDir())));
        node = Ui.scroll(Ui.page(t("nav.backup"), t("backup.subtitle"), create, rest));
    }

    private void backup() {
        Path dir = Ui.chooseDir(nav.window(), ctx.preferences().get(), t("backup.chooseFolder"));
        if (dir == null) {
            return;
        }
        Async.run(() -> ctx.backup().backup(dir), f -> {
            lastInfo.setText(t("backup.done", f));
            nav.toast(t("backup.done", f.getFileName()), Toast.Kind.SUCCESS);
        }, e -> Dialogs.error(nav.window(), t("backup.create.title"), I18n.error(e)));
    }

    private void restore() {
        Path f = Ui.openFile(nav.window(), ctx.preferences().get(), t("backup.chooseFile"),
                new FileChooser.ExtensionFilter(t("backup.filter"), "*" + BackupService.EXTENSION));
        if (f == null) {
            return;
        }
        BackupManifest m;
        try {
            m = ctx.backup().inspect(f);
        } catch (RuntimeException e) {
            Dialogs.error(nav.window(), t("backup.restore.title"), I18n.error(e));
            return;
        }
        if (!Dialogs.confirm(nav.window(), t("backup.restore.confirm.title"),
                t("backup.restore.confirm.text", f.getFileName(), m.createdAt(), m.appVersion()),
                t("backup.restore"))) {
            return;
        }
        Async.run(() -> ctx.backup().restore(f), s -> {
            ctx.undo().clear();
            refresh();
            nav.refreshStatus();
            nav.toast(t("backup.restored", s.getFileName()), Toast.Kind.SUCCESS);
        }, e -> Dialogs.error(nav.window(), t("backup.restore.title"), I18n.error(e)));
    }

    private void undoRestore() {
        if (!Dialogs.confirm(nav.window(), t("backup.undo"), t("backup.undo.text"), t("backup.undo"))) {
            return;
        }
        Async.run(() -> {
            ctx.backup().undoLastRestore();
            return true;
        }, ok -> {
            ctx.undo().clear();
            refresh();
            nav.refreshStatus();
            nav.toast(t("backup.undone"), Toast.Kind.SUCCESS);
        }, e -> Dialogs.error(nav.window(), t("backup.undo"), I18n.error(e)));
    }

    private void refresh() {
        List<Path> copies = ctx.backup().safetyCopies();
        safety.getItems().setAll(copies);
        undoRestore.setDisable(ctx.backup().lastSafetyCopy().isEmpty());
        autoBackup.setSelected(ctx.preferences().get().isAutoBackupOnExit());
    }

    @Override
    public Node node() {
        return node;
    }

    @Override
    public String title() {
        return t("nav.backup");
    }

    @Override
    public void onShow() {
        refresh();
    }
}
