package br.ufsc.egc.attila.ui;

import br.ufsc.egc.attila.application.ApproachService;
import br.ufsc.egc.attila.application.BackupService;
import br.ufsc.egc.attila.application.DataStore;
import br.ufsc.egc.attila.application.EvaluationService;
import br.ufsc.egc.attila.application.ImportExportService;
import br.ufsc.egc.attila.application.PreferencesService;
import br.ufsc.egc.attila.application.RecoveryService;
import br.ufsc.egc.attila.application.UndoManager;
import br.ufsc.egc.attila.application.VirtualWorldService;
import br.ufsc.egc.attila.infrastructure.config.AppPaths;
import br.ufsc.egc.attila.infrastructure.io.PdfReportWriter;

/**
 * Dependências compartilhadas pelas telas, montadas no ponto de composição ({@code App}).
 */
public record AppContext(AppPaths paths, DataStore dataStore, EvaluationService evaluations,
                         VirtualWorldService worlds, ApproachService approaches, ImportExportService importExport,
                         BackupService backup, PreferencesService preferences, RecoveryService recovery,
                         UndoManager undo, PdfReportWriter pdf) {
}
