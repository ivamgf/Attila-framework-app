package br.ufsc.egc.attila.application;

import br.ufsc.egc.attila.domain.model.Asset;
import br.ufsc.egc.attila.domain.model.AssistiveApproach;
import br.ufsc.egc.attila.domain.model.Evaluation;
import br.ufsc.egc.attila.domain.model.Participant;
import br.ufsc.egc.attila.domain.model.VirtualWorld;
import br.ufsc.egc.attila.domain.scoring.EvaluationReport;
import java.util.List;

/** Conteúdo do relatório final de uma avaliação. */
public record ReportData(Evaluation evaluation, VirtualWorld world, AssistiveApproach approach,
                         List<Asset> assets, List<Participant> participants, EvaluationReport report) {

    public ReportData {
        assets = List.copyOf(assets);
        participants = List.copyOf(participants);
    }
}
