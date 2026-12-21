package br.ufsc.egc.attila.infrastructure.db;

import br.ufsc.egc.attila.domain.exception.DomainException;

/** RN06: dados de versão mais nova que o sistema são recusados com aviso para atualizar. */
public class SchemaVersionException extends DomainException {

    private final int found;
    private final int supported;

    public SchemaVersionException(int found, int supported) {
        super("error.newerVersion", "Dados na versão " + found + "; este sistema suporta até a versão " + supported);
        this.found = found;
        this.supported = supported;
    }

    public int found() {
        return found;
    }

    public int supported() {
        return supported;
    }
}
