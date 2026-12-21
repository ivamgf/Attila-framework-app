package br.ufsc.egc.attila.domain.repository;

import java.util.function.Supplier;

/** Executa um bloco numa transação única (RNF06): tudo é gravado ou nada é. */
public interface TransactionRunner {

    <T> T inTransaction(Supplier<T> work);

    default void run(Runnable work) {
        inTransaction(() -> {
            work.run();
            return null;
        });
    }
}
