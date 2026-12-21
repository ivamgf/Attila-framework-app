package br.ufsc.egc.attila.domain.validation;

import br.ufsc.egc.attila.domain.model.Asset;
import br.ufsc.egc.attila.domain.model.AssistiveApproach;
import br.ufsc.egc.attila.domain.model.Evaluation;
import br.ufsc.egc.attila.domain.model.Participant;
import br.ufsc.egc.attila.domain.model.VirtualWorld;
import java.net.URI;
import java.util.regex.Pattern;

/** Regras de validação dos registros do domínio (RN01). */
public final class Validators {

    private static final Pattern PARTICIPANT_CODE = Pattern.compile("[A-Za-z0-9_-]{1,20}");

    private Validators() {
    }

    public static ValidationResult validate(Evaluation e) {
        return new ValidationResult()
                .required("title", e.title())
                .length("title", e.title(), 3, 120)
                .required("virtualWorld", e.virtualWorldId())
                .length("evaluator", e.evaluator(), 0, 120)
                .length("notes", e.notes(), 0, 4000)
                .length("recommendations", e.recommendations(), 0, 8000);
    }

    public static ValidationResult validate(VirtualWorld w) {
        ValidationResult r = new ValidationResult()
                .required("name", w.name())
                .length("name", w.name(), 2, 120)
                .required("platform", w.platform())
                .length("platform", w.platform(), 2, 80)
                .length("learningContext", w.learningContext(), 0, 120)
                .length("description", w.description(), 0, 4000);
        if (w.url() != null && !isValidUrl(w.url())) {
            r.reject("url", "validation.url");
        }
        return r;
    }

    public static ValidationResult validate(AssistiveApproach a) {
        return new ValidationResult()
                .required("name", a.name())
                .length("name", a.name(), 2, 120)
                .length("vendor", a.vendor(), 0, 120)
                .length("technology", a.technology(), 0, 120)
                .length("reference", a.reference(), 0, 500)
                .length("description", a.description(), 0, 4000);
    }

    public static ValidationResult validate(Asset a) {
        return new ValidationResult()
                .required("name", a.name())
                .length("name", a.name(), 1, 120)
                .required("type", a.type())
                .length("altText", a.altText(), 0, 1000);
    }

    public static ValidationResult validate(Participant p) {
        ValidationResult r = new ValidationResult().required("code", p.code());
        if (p.code() != null && !PARTICIPANT_CODE.matcher(p.code()).matches()) {
            r.reject("code", "validation.participantCode");
        }
        return r.length("notes", p.notes(), 0, 1000);
    }

    static boolean isValidUrl(String url) {
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            return scheme != null && (scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                    && uri.getHost() != null;
        } catch (Exception ex) {
            return false;
        }
    }
}
