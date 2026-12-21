package br.ufsc.egc.attila.domain.exception;

/** RN03: a exclusão não é permitida quando o registro é referenciado por outros. */
public class ReferencedRecordException extends DomainException {

    private final long references;

    public ReferencedRecordException(String entity, long references) {
        super("error.referenced", entity + " é usado(a) por " + references + " avaliação(ões).");
        this.references = references;
    }

    public long references() {
        return references;
    }
}
