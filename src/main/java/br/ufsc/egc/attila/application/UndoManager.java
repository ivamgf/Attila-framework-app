package br.ufsc.egc.attila.application;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

/** Desfazer e refazer as últimas ações de edição da sessão (RF12). */
public class UndoManager {

    /** Ação reversível. */
    public interface Command {
        String description();

        void execute();

        void undo();
    }

    private final int limit;
    private final Deque<Command> undo = new ArrayDeque<>();
    private final Deque<Command> redo = new ArrayDeque<>();
    private Runnable onChange = () -> { };

    public UndoManager(int limit) {
        this.limit = limit;
    }

    public void setOnChange(Runnable onChange) {
        this.onChange = onChange == null ? () -> { } : onChange;
    }

    /** Executa a ação e a registra no histórico. */
    public void perform(Command command) {
        command.execute();
        undo.push(command);
        while (undo.size() > limit) {
            undo.removeLast();
        }
        redo.clear();
        onChange.run();
    }

    public Optional<String> undo() {
        if (undo.isEmpty()) {
            return Optional.empty();
        }
        Command c = undo.pop();
        c.undo();
        redo.push(c);
        onChange.run();
        return Optional.of(c.description());
    }

    public Optional<String> redo() {
        if (redo.isEmpty()) {
            return Optional.empty();
        }
        Command c = redo.pop();
        c.execute();
        undo.push(c);
        onChange.run();
        return Optional.of(c.description());
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    public void clear() {
        undo.clear();
        redo.clear();
        onChange.run();
    }
}
