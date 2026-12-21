package br.ufsc.egc.attila.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** RF12: desfazer e refazer as últimas ações de edição da sessão. */
class UndoManagerTest {

    /** Comando que soma/subtrai um valor de um contador. */
    private static UndoManager.Command add(AtomicInteger counter, int n) {
        return new UndoManager.Command() {
            @Override
            public String description() {
                return "+" + n;
            }

            @Override
            public void execute() {
                counter.addAndGet(n);
            }

            @Override
            public void undo() {
                counter.addAndGet(-n);
            }
        };
    }

    @Test
    void undoAndRedo() {
        AtomicInteger c = new AtomicInteger();
        AtomicInteger changes = new AtomicInteger();
        UndoManager m = new UndoManager(10);
        m.setOnChange(changes::incrementAndGet);
        m.perform(add(c, 2));
        m.perform(add(c, 3));
        assertEquals(5, c.get());
        assertEquals(Optional.of("+3"), m.undo());
        assertEquals(2, c.get());
        assertTrue(m.canRedo());
        assertEquals(Optional.of("+3"), m.redo());
        assertEquals(5, c.get());
        assertEquals(4, changes.get());
    }

    @Test
    void newActionClearsRedo() {
        AtomicInteger c = new AtomicInteger();
        UndoManager m = new UndoManager(10);
        m.perform(add(c, 1));
        m.undo();
        m.perform(add(c, 7));
        assertFalse(m.canRedo());
        assertEquals(Optional.empty(), m.redo());
    }

    @Test
    void respectsLimit() {
        AtomicInteger c = new AtomicInteger();
        UndoManager m = new UndoManager(2);
        m.perform(add(c, 1));
        m.perform(add(c, 1));
        m.perform(add(c, 1));
        m.undo();
        m.undo();
        assertFalse(m.canUndo());
        assertEquals(1, c.get());
        assertEquals(Optional.empty(), m.undo());
    }

    @Test
    void clearRemovesHistory() {
        UndoManager m = new UndoManager(5);
        m.setOnChange(null);
        m.perform(add(new AtomicInteger(), 1));
        m.clear();
        assertFalse(m.canUndo());
        assertFalse(m.canRedo());
    }
}
