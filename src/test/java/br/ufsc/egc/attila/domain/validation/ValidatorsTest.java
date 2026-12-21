package br.ufsc.egc.attila.domain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ufsc.egc.attila.domain.model.Asset;
import br.ufsc.egc.attila.domain.model.AssetType;
import br.ufsc.egc.attila.domain.model.AssistiveApproach;
import br.ufsc.egc.attila.domain.model.Evaluation;
import br.ufsc.egc.attila.domain.model.EvaluationStatus;
import br.ufsc.egc.attila.domain.model.Participant;
import br.ufsc.egc.attila.domain.model.VirtualWorld;
import br.ufsc.egc.attila.domain.model.VisionCondition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** RN01: um registro só é salvo se os campos obrigatórios estiverem preenchidos e válidos. */
class ValidatorsTest {

    private static Evaluation evaluation(String title, Long worldId) {
        return new Evaluation(null, "u-1", title, worldId, null, null, EvaluationStatus.DRAFT, null, null, null, null);
    }

    private static VirtualWorld world(String name, String platform, String url) {
        return new VirtualWorld(null, "w-1", name, platform, url, null, null, null, null);
    }

    @Test
    void validEvaluation() {
        assertTrue(Validators.validate(evaluation("Sala de Geometria", 1L)).isValid());
    }

    @Test
    void evaluationRequiresTitleAndWorld() {
        ValidationResult r = Validators.validate(evaluation(null, null));
        assertFalse(r.isValid());
        assertEquals("validation.required", r.errors().get("title"));
        assertEquals("validation.required", r.errors().get("virtualWorld"));
    }

    @Test
    void evaluationTitleLength() {
        assertEquals("validation.tooShort", Validators.validate(evaluation("ab", 1L)).errors().get("title"));
        assertEquals("validation.tooLong", Validators.validate(evaluation("x".repeat(121), 1L)).errors().get("title"));
    }

    @Test
    void throwIfInvalidCarriesFieldErrors() {
        ValidationException e = assertThrows(ValidationException.class,
                () -> Validators.validate(evaluation(null, 1L)).throwIfInvalid());
        assertTrue(e.errors().containsKey("title"));
    }

    @Test
    void worldUrlMustBeHttp() {
        assertTrue(Validators.validate(world("Attila", "FrameVR", "https://framevr.io/attila")).isValid());
        assertTrue(Validators.validate(world("Attila", "FrameVR", null)).isValid());
        assertEquals("validation.url",
                Validators.validate(world("Attila", "FrameVR", "ftp://x.org")).errors().get("url"));
        assertEquals("validation.url",
                Validators.validate(world("Attila", "FrameVR", "nao e url")).errors().get("url"));
    }

    @Test
    void worldRequiresNameAndPlatform() {
        ValidationResult r = Validators.validate(world(" ", null, null));
        assertEquals("validation.required", r.errors().get("name"));
        assertEquals("validation.required", r.errors().get("platform"));
    }

    @Test
    void approachRequiresName() {
        AssistiveApproach a = new AssistiveApproach(null, "a", null, null, null, null, null, null, null);
        assertEquals("validation.required", Validators.validate(a).errors().get("name"));
    }

    @Test
    void assetRequiresNameAndType() {
        Asset ok = new Asset(null, 1, "Hipercubo", AssetType.MODEL_3D, "Cubo 4D", null, null, null, null, null);
        assertTrue(Validators.validate(ok).isValid());
        Asset bad = new Asset(null, 1, null, null, null, null, null, null, null, null);
        ValidationResult r = Validators.validate(bad);
        assertTrue(r.errors().containsKey("name"));
        assertTrue(r.errors().containsKey("type"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"P01", "user_2", "A-1"})
    void validParticipantCodes(String code) {
        assertTrue(Validators.validate(new Participant(null, 1, code, VisionCondition.MILD, null)).isValid());
    }

    @ParameterizedTest
    @ValueSource(strings = {"João Silva", "P 01", "123456789012345678901"})
    void invalidParticipantCodes(String code) {
        assertEquals("validation.participantCode",
                Validators.validate(new Participant(null, 1, code, null, null)).errors().get("code"));
    }

    @Test
    void participantDefaultsToNoCondition() {
        assertEquals(VisionCondition.NONE, new Participant(null, 1, "P01", null, null).condition());
    }
}
