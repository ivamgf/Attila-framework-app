package br.ufsc.egc.attila.domain.model;

import java.util.Objects;

/** Resposta Likert a um critério de um checklist. */
public record ScoreEntry(String criterionCode, int likert, String note) {

    public ScoreEntry {
        Objects.requireNonNull(criterionCode, "criterionCode");
        Likert.requireValid(likert);
        note = Texts.clean(note);
    }
}
