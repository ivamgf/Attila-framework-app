package br.ufsc.egc.attila.application.io;

import java.util.List;

/**
 * Linha/registro analisado na prévia da importação (RF05, RN04).
 *
 * @param position número da linha (CSV) ou posição (JSON), começando em 1
 * @param data     dados válidos (ou {@code null} se inválido)
 * @param issues   motivos de invalidez (chaves de mensagem + detalhe)
 */
public record ImportItem(int position, String uuid, String title, ExportBundle.EvaluationDto data,
                         Action action, List<Issue> issues) {

    public ImportItem {
        issues = List.copyOf(issues);
    }

    public boolean valid() {
        return action != Action.INVALID;
    }

    /** O que será feito com o registro. */
    public enum Action { NEW, EXISTING, INVALID }

    /** Motivo de invalidez. */
    public record Issue(String messageKey, String detail) {
    }
}
