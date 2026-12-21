package br.ufsc.egc.attila.domain.exception;

/** Registro não encontrado. */
public class NotFoundException extends DomainException {

    public NotFoundException(String entity, Object id) {
        super("error.notFound", entity + " não encontrado(a): " + id);
    }
}
