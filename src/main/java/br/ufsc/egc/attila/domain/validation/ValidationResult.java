package br.ufsc.egc.attila.domain.validation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Resultado de validação (RN01): mapa campo → chave da mensagem de erro (externalizada
 * nos arquivos de idioma). A interface mostra cada erro junto do próprio campo.
 */
public final class ValidationResult {

    private final Map<String, String> errors = new LinkedHashMap<>();

    public ValidationResult reject(String field, String messageKey) {
        errors.putIfAbsent(field, messageKey);
        return this;
    }

    public ValidationResult required(String field, String value) {
        if (value == null || value.isBlank()) {
            reject(field, "validation.required");
        }
        return this;
    }

    public ValidationResult required(String field, Object value) {
        if (value == null) {
            reject(field, "validation.required");
        }
        return this;
    }

    public ValidationResult length(String field, String value, int min, int max) {
        if (value != null && !value.isBlank()) {
            int len = value.strip().length();
            if (len < min) {
                reject(field, "validation.tooShort");
            } else if (len > max) {
                reject(field, "validation.tooLong");
            }
        }
        return this;
    }

    public boolean isValid() {
        return errors.isEmpty();
    }

    public Map<String, String> errors() {
        return Collections.unmodifiableMap(errors);
    }

    /** Lança {@link ValidationException} se houver erros. */
    public void throwIfInvalid() {
        if (!isValid()) {
            throw new ValidationException(errors());
        }
    }
}
