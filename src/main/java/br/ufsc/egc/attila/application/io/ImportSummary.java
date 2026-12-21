package br.ufsc.egc.attila.application.io;

import java.util.List;

/** Resumo da importação: incluídos, atualizados e ignorados (UC05). */
public record ImportSummary(int inserted, int updated, int ignored, List<ImportItem> invalid) {

    public ImportSummary {
        invalid = List.copyOf(invalid);
    }
}
