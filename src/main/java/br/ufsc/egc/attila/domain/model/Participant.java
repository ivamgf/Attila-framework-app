package br.ufsc.egc.attila.domain.model;

/**
 * Participante de teste de usuário (fase 4). Para respeitar a LGPD, guarda só um código
 * anônimo (ex.: P01) e a condição visual declarada; nenhum dado pessoal.
 */
public record Participant(Long id, long evaluationId, String code, VisionCondition condition, String notes) {

    public Participant {
        code = Texts.clean(code);
        notes = Texts.clean(notes);
        condition = condition == null ? VisionCondition.NONE : condition;
    }

    public Participant withId(Long newId) {
        return new Participant(newId, evaluationId, code, condition, notes);
    }

    @Override
    public String toString() {
        return code + " — " + condition.label();
    }
}
