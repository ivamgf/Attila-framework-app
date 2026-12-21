package br.ufsc.egc.attila.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** RF11/UC10: detectar fechamento inesperado e recuperar edições não concluídas. */
class RecoveryServiceTest {

    @TempDir
    Path dir;

    private RecoveryService service() {
        return new RecoveryService(dir.resolve("session.lock"), dir.resolve("drafts"));
    }

    @Test
    void normalShutdownIsNotReportedAsUnclean() {
        RecoveryService first = service();
        assertFalse(first.startSession());
        first.endSession();
        assertFalse(Files.exists(dir.resolve("session.lock")));
        assertFalse(service().startSession());
    }

    @Test
    void missingEndSessionMeansUncleanShutdown() {
        service().startSession();
        RecoveryService next = service();
        assertTrue(next.startSession());
        assertTrue(next.wasUncleanShutdown());
    }

    @Test
    void draftsAreSavedListedAndDiscarded() {
        RecoveryService s = service();
        s.startSession();
        s.saveDraft("evaluation-12", "Sala Einstein", Map.of("title", "Sala Einstein", "notes", "parcial"));
        s.saveDraft("evaluation-new", "", Map.of());

        RecoveryService.Draft d = s.draft("evaluation-12").orElseThrow();
        assertEquals("Sala Einstein", d.title());
        assertEquals("parcial", d.fields().get("notes"));
        assertEquals(2, s.drafts().size());

        s.discardDraft("evaluation-12");
        assertTrue(s.draft("evaluation-12").isEmpty());
        assertEquals(1, s.drafts().size());
    }

    @Test
    void unsafeKeysAreSanitized() {
        RecoveryService s = service();
        s.saveDraft("../../fora", "x", Map.of());
        assertTrue(s.draft("../../fora").isPresent());
        assertTrue(Files.exists(dir.resolve("drafts")));
    }
}
