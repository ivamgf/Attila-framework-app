package br.ufsc.egc.attila.application;

import java.nio.file.Path;

/** Porta para operações sobre o arquivo de dados (backup e restauração). */
public interface DataStore {

    /** Arquivo de dados em uso. */
    Path file();

    /** Gera uma cópia consistente do banco em {@code target}. */
    void copyTo(Path target);

    /** Substitui os dados atuais pelo arquivo indicado e aplica as migrações pendentes (RN06). */
    void replaceWith(Path databaseFile);

    /** Versão do esquema em uso. */
    int schemaVersion();

    /** Maior versão de esquema suportada por este sistema. */
    int supportedSchemaVersion();

    /**
     * Inspeciona um arquivo de banco: devolve a versão do esquema ou lança exceção se estiver
     * corrompido ou não for um banco válido.
     */
    int inspect(Path databaseFile);
}
