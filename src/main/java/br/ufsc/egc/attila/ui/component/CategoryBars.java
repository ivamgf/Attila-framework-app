package br.ufsc.egc.attila.ui.component;

import br.ufsc.egc.attila.domain.scoring.AccessibilityLevel;
import br.ufsc.egc.attila.domain.scoring.CategoryResult;
import br.ufsc.egc.attila.domain.scoring.PhaseResult;
import br.ufsc.egc.attila.infrastructure.io.PdfReportWriter;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

/**
 * Barras horizontais com o nível de acessibilidade por categoria. A cor reforça a
 * classificação, mas o valor também aparece em texto (não depende só de cor).
 */
public final class CategoryBars extends GridPane {

    public CategoryBars(PhaseResult phase) {
        setHgap(12);
        setVgap(6);
        ColumnConstraints c0 = new ColumnConstraints();
        c0.setMinWidth(Region.USE_PREF_SIZE);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setHgrow(Priority.ALWAYS);
        c1.setMinWidth(120);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setMinWidth(Region.USE_PREF_SIZE);
        getColumnConstraints().addAll(c0, c1, c2);
        int row = 0;
        for (CategoryResult r : phase.categories()) {
            Label name = new Label(r.category().label());
            Label value = new Label(PdfReportWriter.pct(r.percent()));
            value.getStyleClass().add("label-strong");
            add(name, 0, row);
            add(bar(r.percent(), r.category().label() + ": " + value.getText()), 1, row);
            add(value, 2, row);
            row++;
        }
    }

    public static StackPane bar(double percent, String accessibleText) {
        StackPane track = new StackPane();
        track.getStyleClass().add("category-bar-track");
        track.setMinHeight(16);
        track.setPrefHeight(18);
        track.setAlignment(Pos.CENTER_LEFT);
        Region fill = new Region();
        fill.getStyleClass().addAll("category-bar-fill", AccessibilityLevel.of(percent).name().toLowerCase());
        fill.maxWidthProperty().bind(track.widthProperty().multiply(Math.max(0, Math.min(100, percent)) / 100.0));
        fill.setMinWidth(0);
        Region threshold = new Region();
        threshold.getStyleClass().add("threshold-line");
        threshold.setMaxWidth(2);
        threshold.setMinWidth(2);
        threshold.translateXProperty().bind(track.widthProperty().multiply(AccessibilityLevel.MINIMUM_RECOMMENDED / 100.0));
        Pane overlay = new Pane(threshold);
        threshold.prefHeightProperty().bind(track.heightProperty());
        overlay.setMouseTransparent(true);
        track.getChildren().addAll(fill, overlay);
        track.setAccessibleText(accessibleText);
        return track;
    }
}
