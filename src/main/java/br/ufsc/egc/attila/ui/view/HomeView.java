package br.ufsc.egc.attila.ui.view;

import static br.ufsc.egc.attila.ui.I18n.t;

import br.ufsc.egc.attila.domain.model.FrameworkPhase;
import br.ufsc.egc.attila.domain.repository.EvaluationQuery;
import br.ufsc.egc.attila.domain.repository.EvaluationRow;
import br.ufsc.egc.attila.ui.AppContext;
import br.ufsc.egc.attila.ui.Async;
import br.ufsc.egc.attila.ui.I18n;
import br.ufsc.egc.attila.ui.Navigator;
import br.ufsc.egc.attila.ui.Ui;
import br.ufsc.egc.attila.ui.View;
import br.ufsc.egc.attila.ui.component.EmptyState;
import br.ufsc.egc.attila.ui.component.Toast;
import java.util.List;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Tela inicial: visão geral do framework, indicadores e avaliações recentes (UC10). */
public final class HomeView implements View {

    private final AppContext ctx;
    private final Navigator nav;
    private final VBox dynamic = new VBox(16);
    private final Node node;

    public HomeView(AppContext ctx, Navigator nav) {
        this.ctx = ctx;
        this.nav = nav;
        FlowPane phases = new FlowPane(12, 12);
        for (FrameworkPhase p : FrameworkPhase.values()) {
            Label n = new Label(String.valueOf(p.number()));
            n.getStyleClass().add("phase-number");
            Label name = Ui.heading(p.label(), "h4");
            Label art = Ui.muted(t("home.phase.artifact", p.artifact()));
            VBox card = Ui.card(n, name, art);
            card.getStyleClass().add("phase-card");
            card.setFocusTraversable(true);
            card.setAccessibleText(t("home.phase.a11y", p.number(), p.label(), p.artifact()));
            phases.getChildren().add(card);
        }
        VBox intro = Ui.card(Ui.heading(t("home.framework.title"), "h2"), Ui.muted(t("home.framework.text")), phases);
        intro.getStyleClass().add("card-accent");
        node = Ui.scroll(Ui.page(t("nav.home"), t("home.subtitle"), dynamic, intro));
    }

    @Override
    public Node node() {
        return node;
    }

    @Override
    public String title() {
        return t("nav.home");
    }

    @Override
    public void onShow() {
        Async.run(() -> new Object[] {
            ctx.evaluations().count(),
            ctx.worlds().list(null).size(),
            ctx.approaches().list(null).size(),
            ctx.evaluations().search(new EvaluationQuery(null, null, null, EvaluationQuery.SortField.UPDATED_AT, false))
        }, this::render, e -> nav.toast(I18n.error(e), Toast.Kind.ERROR));
    }

    @SuppressWarnings("unchecked")
    private void render(Object[] data) {
        long evaluations = (Long) data[0];
        int worlds = (Integer) data[1];
        int approaches = (Integer) data[2];
        List<EvaluationRow> recent = (List<EvaluationRow>) data[3];
        dynamic.getChildren().clear();
        if (evaluations == 0) {
            Button start = Ui.primary(t("home.start"), e -> nav.openEvaluation(null));
            Button world = Ui.button(t("home.addWorld"), null, e -> nav.show(Navigator.Section.WORLDS));
            Button tutorial = Ui.button(t("help.tutorial"), "link", e -> TutorialDialog.show(nav.window(), ctx));
            dynamic.getChildren().add(new EmptyState(t("home.empty.title"), t("home.empty.text"),
                    new HBox(8, start, world, tutorial)));
        }
        HBox counters = new HBox(12,
                counter(evaluations, t("home.count.evaluations"), Navigator.Section.EVALUATIONS),
                counter(worlds, t("home.count.worlds"), Navigator.Section.WORLDS),
                counter(approaches, t("home.count.approaches"), Navigator.Section.APPROACHES));
        dynamic.getChildren().add(counters);
        if (!recent.isEmpty()) {
            VBox list = new VBox(4);
            for (EvaluationRow r : recent.subList(0, Math.min(5, recent.size()))) {
                Hyperlink link = new Hyperlink(r.title() + " — " + r.virtualWorldName());
                link.setOnAction(e -> nav.openEvaluation(r.id()));
                HBox row = new HBox(8, link, Ui.statusBadge(r.status()), Ui.muted(Ui.format(r.updatedAt())));
                row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
                list.getChildren().add(row);
            }
            Button newEval = Ui.primary(t("evaluation.new"), e -> nav.openEvaluation(null));
            dynamic.getChildren().add(Ui.card(new HBox(Ui.heading(t("home.recent"), "h3"), Ui.grow(), newEval), list));
        }
    }

    /** Cartão de contagem (estilo "card" do design system), com rótulo, número e atalho. */
    private VBox counter(long value, String label, Navigator.Section target) {
        Label caption = new Label(label);
        caption.getStyleClass().add("stat-label");
        Label n = new Label(String.valueOf(value));
        n.getStyleClass().add("big-number");
        Hyperlink l = new Hyperlink(t("home.open") + " →");
        l.setOnAction(e -> nav.show(target));
        l.setAccessibleText(t("home.open") + " " + label);
        VBox v = Ui.card(caption, n, l);
        v.getStyleClass().add("stat-card");
        v.setAccessibleText(value + " " + label);
        v.setMinWidth(180);
        v.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(v, javafx.scene.layout.Priority.ALWAYS);
        return v;
    }

    @Override
    public void createNew() {
        nav.openEvaluation(null);
    }
}
