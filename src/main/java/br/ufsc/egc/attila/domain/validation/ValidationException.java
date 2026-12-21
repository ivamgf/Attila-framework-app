package br.ufsc.egc.attila.domain.validation;

import br.ufsc.egc.attila.domain.exception.DomainException;
import java.util.Map;

/** Lançada quando um registro não pode ser salvo por campos inválidos (RN01). */
public class ValidationException extends DomainException {

    private final transient Map<String, String> errors;

    public ValidationException(Map<String, String> errors) {
        super("error.validation", "Campos inválidos: " + errors.keySet());
        this.errors = Map.copyOf(errors);
    }

    public Map<String, String> errors() {
        return errors;
    }
}
