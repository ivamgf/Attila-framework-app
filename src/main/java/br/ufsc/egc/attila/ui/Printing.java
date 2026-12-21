package br.ufsc.egc.attila.ui;

import javafx.print.PageLayout;
import javafx.print.PrinterJob;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.layout.Region;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;
import javafx.stage.Window;

/**
 * Impressão (RF07/UC07): o conteúdo é ajustado à largura da página e dividido em várias
 * páginas quando necessário.
 */
public final class Printing {

    private Printing() {
    }

    /**
     * Mostra o diálogo de impressão e imprime o nó.
     *
     * @return {@code true} se a impressão foi enviada; {@code false} se cancelada ou sem impressora
     */
    public static boolean print(Window owner, Region content, String jobName) {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            throw new IllegalStateException("noPrinter");
        }
        job.getJobSettings().setJobName(jobName);
        if (!job.showPrintDialog(owner)) {
            return false;
        }
        PageLayout layout = job.getJobSettings().getPageLayout();
        double pw = layout.getPrintableWidth();
        double ph = layout.getPrintableHeight();

        // conteúdo fora da tela, com largura fixa, para medir a altura real
        content.setPrefWidth(Math.max(pw, 560));
        Group root = new Group(content);
        Scene scene = new Scene(root);
        ThemeManager.apply(scene, new br.ufsc.egc.attila.application.Preferences().normalize());
        content.getStyleClass().add("print");
        content.applyCss();
        content.layout();
        double w = content.prefWidth(-1);
        double h = content.prefHeight(w);
        content.resize(w, h);
        double scale = Math.min(1.0, pw / w);
        double pageContentHeight = ph / scale;
        int pages = Math.max(1, (int) Math.ceil(h / pageContentHeight));
        Scale s = new Scale(scale, scale);
        boolean ok = true;
        for (int i = 0; i < pages && ok; i++) {
            Translate tr = new Translate(0, -i * pageContentHeight);
            content.getTransforms().setAll(s, tr);
            javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle(0, i * pageContentHeight, w, pageContentHeight);
            content.setClip(clip);
            ok = job.printPage(layout, content);
        }
        content.getTransforms().clear();
        content.setClip(null);
        return ok && job.endJob();
    }

}
