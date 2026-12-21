package br.ufsc.egc.attila.domain.exception;

/** Exceção base do domínio. Carrega a chave da mensagem amigável (i18n). */
public class DomainException extends RuntimeException {

    private final String messageKey;

    public DomainException(String messageKey, String message) {
        super(message);
        this.messageKey = messageKey;
    }

    public DomainException(String messageKey, String message, Throwable cause) {
        super(message, cause);
        this.messageKey = messageKey;
    }

    public String messageKey() {
        return messageKey;
    }
}
