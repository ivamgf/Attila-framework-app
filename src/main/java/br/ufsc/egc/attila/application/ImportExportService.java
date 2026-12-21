package br.ufsc.egc.attila.application;

import br.ufsc.egc.attila.application.io.Csv;
import br.ufsc.egc.attila.application.io.ExportBundle;
import br.ufsc.egc.attila.application.io.ExportBundle.ApproachDto;
import br.ufsc.egc.attila.application.io.ExportBundle.AssetDto;
import br.ufsc.egc.attila.application.io.ExportBundle.EvaluationDto;
import br.ufsc.egc.attila.application.io.ExportBundle.ParticipantDto;
import br.ufsc.egc.attila.application.io.ExportBundle.ScoreDto;
import br.ufsc.egc.attila.application.io.ExportBundle.WorldDto;
import br.ufsc.egc.attila.application.io.ImportItem;
import br.ufsc.egc.attila.application.io.ImportItem.Action;
import br.ufsc.egc.attila.application.io.ImportItem.Issue;
import br.ufsc.egc.attila.application.io.ImportSummary;
import br.ufsc.egc.attila.domain.exception.DomainException;
import br.ufsc.egc.attila.domain.model.Asset;
import br.ufsc.egc.attila.domain.model.AssetType;
import br.ufsc.egc.attila.domain.model.AssistiveApproach;
import br.ufsc.egc.attila.domain.model.ChecklistType;
import br.ufsc.egc.attila.domain.model.CriteriaCatalog;
import br.ufsc.egc.attila.domain.model.Evaluation;
import br.ufsc.egc.attila.domain.model.EvaluationStatus;
import br.ufsc.egc.attila.domain.model.Likert;
import br.ufsc.egc.attila.domain.model.Participant;
import br.ufsc.egc.attila.domain.model.ScoreEntry;
import br.ufsc.egc.attila.domain.model.Texts;
import br.ufsc.egc.attila.domain.model.VirtualWorld;
import br.ufsc.egc.attila.domain.model.VisionCondition;
import br.ufsc.egc.attila.domain.repository.ApproachRepository;
import br.ufsc.egc.attila.domain.repository.EvaluationRepository;
import br.ufsc.egc.attila.domain.repository.EvaluationRow;
import br.ufsc.egc.attila.domain.repository.TransactionRunner;
import br.ufsc.egc.attila.domain.repository.VirtualWorldRepository;
import br.ufsc.egc.attila.domain.validation.ValidationResult;
import br.ufsc.egc.attila.domain.validation.Validators;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntSupplier;

/**
 * Importação (RF05, RN04) e exportação (RF06) de avaliações em JSON e CSV.
 *
 * <p>A chave de identificação entre arquivos é o UUID da avaliação. Na importação, registros
 * já existentes só são substituídos se o usuário escolher; linhas inválidas são ignoradas e
 * listadas com o motivo.</p>
 */
public class ImportExportService {

    /** Colunas do CSV (resumo das avaliações). */
    public static final List<String> CSV_COLUMNS = List.of("uuid", "title", "virtual_world", "platform",
            "approach", "evaluator", "status", "notes", "created_at", "updated_at", "general_percent");

    private final EvaluationRepository evaluations;
    private final VirtualWorldRepository worlds;
    private final ApproachRepository approaches;
    private final EvaluationService evaluationService;
    private final TransactionRunner tx;
    private final CriteriaCatalog catalog;
    private final IntSupplier schemaVersion;
    private final ObjectMapper json = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    public ImportExportService(EvaluationRepository evaluations, VirtualWorldRepository worlds,
                               ApproachRepository approaches, EvaluationService evaluationService,
                               TransactionRunner tx, CriteriaCatalog catalog, IntSupplier schemaVersion) {
        this.evaluations = evaluations;
        this.worlds = worlds;
        this.approaches = approaches;
        this.evaluationService = evaluationService;
        this.tx = tx;
        this.catalog = catalog;
        this.schemaVersion = schemaVersion;
    }

    // ================================================================== exportação

    /** Exporta as avaliações indicadas (todas ou as filtradas) para JSON completo. */
    public int exportJson(List<Long> evaluationIds, Path target, String appVersion) {
        List<EvaluationDto> list = new ArrayList<>();
        for (Long id : evaluationIds) {
            list.add(toDto(id));
        }
        ExportBundle bundle = new ExportBundle(ExportBundle.FORMAT_VERSION, schemaVersion.getAsInt(), appVersion,
                Instant.now().toString(), list);
        try {
            Files.writeString(target, json.writeValueAsString(bundle), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DomainException("error.export", "Falha ao gravar " + target.getFileName() + ": " + e.getMessage(), e);
        }
        return list.size();
    }

    /** Exporta o resumo das avaliações para CSV (separador ';', UTF-8 com BOM para planilhas). */
    public int exportCsv(List<EvaluationRow> rows, Path target) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append(Csv.line(CSV_COLUMNS, Csv.DEFAULT_SEPARATOR)).append("\r\n");
        for (EvaluationRow r : rows) {
            Evaluation e = evaluationService.get(r.id());
            VirtualWorld w = worlds.findById(e.virtualWorldId()).orElse(null);
            double general = evaluationService.report(r.id()).generalPercent();
            sb.append(Csv.line(List.of(e.uuid(), Texts.orEmpty(e.title()), w == null ? "" : w.name(),
                    w == null ? "" : w.platform(), Texts.orEmpty(r.approachName()), Texts.orEmpty(e.evaluator()),
                    e.status().name(), Texts.orEmpty(e.notes()), String.valueOf(e.createdAt()),
                    String.valueOf(e.updatedAt()), String.format(Locale.ROOT, "%.2f", general)),
                    Csv.DEFAULT_SEPARATOR)).append("\r\n");
        }
        try {
            Files.writeString(target, sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DomainException("error.export", "Falha ao gravar " + target.getFileName() + ": " + e.getMessage(), e);
        }
        return rows.size();
    }

    EvaluationDto toDto(long id) {
        Evaluation e = evaluationService.get(id);
        VirtualWorld w = worlds.findById(e.virtualWorldId()).orElseThrow();
        List<AssetDto> assets = worlds.assets(w.id()).stream()
                .map(a -> new AssetDto(a.name(), a.type().name(), a.altText(), a.color(), a.levelOfDetail(),
                        a.dimensions(), a.scale(), a.description()))
                .toList();
        WorldDto world = new WorldDto(w.uuid(), w.name(), w.platform(), w.url(), w.learningContext(),
                w.description(), assets);
        ApproachDto approach = e.approachId() == null ? null : approaches.findById(e.approachId())
                .map(a -> new ApproachDto(a.uuid(), a.name(), a.vendor(), a.technology(), a.reference(), a.description()))
                .orElse(null);
        List<ParticipantDto> participants = new ArrayList<>();
        for (Participant p : evaluations.participants(id)) {
            participants.add(new ParticipantDto(p.code(), p.condition().name(), p.notes(),
                    scoreDtos(evaluations.participantScores(p.id()))));
        }
        return new EvaluationDto(e.uuid(), e.title(), e.evaluator(), e.status().name(), e.notes(),
                e.recommendations(), String.valueOf(e.createdAt()), String.valueOf(e.updatedAt()), world, approach,
                scoreDtos(evaluations.scores(id, ChecklistType.ASSISTIVE_APPROACH)),
                scoreDtos(evaluations.scores(id, ChecklistType.VIRTUAL_WORLD)), participants);
    }

    private static List<ScoreDto> scoreDtos(List<ScoreEntry> entries) {
        return entries.stream().map(s -> new ScoreDto(s.criterionCode(), s.likert(), s.note())).toList();
    }

    // ================================================================== importação: prévia

    /** Lê o arquivo (CSV ou JSON, pela extensão) e mostra a prévia com os erros, sem gravar nada. */
    public List<ImportItem> preview(Path file) {
        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DomainException("error.import", "Não foi possível ler o arquivo: " + e.getMessage(), e);
        }
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".json") ? previewJson(text) : previewCsv(text);
    }

    public List<ImportItem> previewJson(String text) {
        ExportBundle bundle;
        try {
            bundle = json.readValue(text.startsWith("\uFEFF") ? text.substring(1) : text, ExportBundle.class);
        } catch (IOException e) {
            throw new DomainException("error.import.format", "JSON inválido: " + e.getMessage(), e);
        }
        if (bundle.schemaVersion() > schemaVersion.getAsInt()) {
            throw new DomainException("error.newerVersion", "Arquivo gerado por versão mais nova do sistema");
        }
        List<ImportItem> items = new ArrayList<>();
        List<EvaluationDto> list = bundle.evaluations() == null ? List.of() : bundle.evaluations();
        for (int i = 0; i < list.size(); i++) {
            items.add(check(i + 1, list.get(i)));
        }
        return items;
    }

    public List<ImportItem> previewCsv(String text) {
        List<List<String>> rows = Csv.parse(text);
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<String, Integer> idx = new HashMap<>();
        List<String> header = rows.get(0);
        for (int i = 0; i < header.size(); i++) {
            idx.put(header.get(i).strip().toLowerCase(Locale.ROOT), i);
        }
        if (!idx.containsKey("title") || !idx.containsKey("virtual_world")) {
            throw new DomainException("error.import.header", "Cabeçalho deve conter as colunas title e virtual_world");
        }
        List<ImportItem> items = new ArrayList<>();
        for (int r = 1; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            String platform = col(row, idx, "platform");
            String approach = col(row, idx, "approach");
            EvaluationDto dto = new EvaluationDto(col(row, idx, "uuid"), col(row, idx, "title"),
                    col(row, idx, "evaluator"), col(row, idx, "status"), col(row, idx, "notes"), null,
                    col(row, idx, "created_at"), col(row, idx, "updated_at"),
                    new WorldDto(null, col(row, idx, "virtual_world"), platform == null ? "Não informada" : platform,
                            null, null, null, List.of()),
                    approach == null ? null : new ApproachDto(null, approach, null, null, null, null),
                    List.of(), List.of(), List.of());
            items.add(check(r + 1, dto));
        }
        return items;
    }

    private static String col(List<String> row, Map<String, Integer> idx, String name) {
        Integer i = idx.get(name);
        return i == null || i >= row.size() ? null : Texts.clean(row.get(i));
    }

    /** Valida um registro importado (RN01 e RN04). */
    ImportItem check(int position, EvaluationDto dto) {
        List<Issue> issues = new ArrayList<>();
        if (dto == null) {
            return new ImportItem(position, null, null, null, Action.INVALID, List.of(new Issue("import.issue.empty", "")));
        }
        String uuid = Texts.clean(dto.uuid());
        if (uuid != null) {
            try {
                UUID.fromString(uuid);
            } catch (IllegalArgumentException ex) {
                issues.add(new Issue("import.issue.uuid", uuid));
            }
        }
        ValidationResult v = Validators.validate(new Evaluation(null, uuid == null ? "x" : uuid, dto.title(), 0L, null,
                dto.evaluator(), null, dto.notes(), dto.recommendations(), null, null));
        v.errors().forEach((field, key) -> issues.add(new Issue(key, field)));
        if (dto.status() != null && parseStatus(dto.status()) == null) {
            issues.add(new Issue("import.issue.status", dto.status()));
        }
        if (dto.virtualWorld() == null) {
            issues.add(new Issue("validation.required", "virtual_world"));
        } else {
            VirtualWorld w = new VirtualWorld(null, "x", dto.virtualWorld().name(), dto.virtualWorld().platform(),
                    dto.virtualWorld().url(), dto.virtualWorld().learningContext(), dto.virtualWorld().description(),
                    null, null);
            Validators.validate(w).errors().forEach((f, k) -> issues.add(new Issue(k, "virtual_world." + f)));
            if (dto.virtualWorld().assets() != null) {
                for (AssetDto a : dto.virtualWorld().assets()) {
                    if (Texts.isBlank(a.name()) || parseEnum(AssetType.class, a.type()) == null) {
                        issues.add(new Issue("import.issue.asset", Texts.orEmpty(a.name())));
                    }
                }
            }
        }
        if (dto.approach() != null && Texts.isBlank(dto.approach().name())) {
            issues.add(new Issue("validation.required", "approach.name"));
        }
        checkScores(dto.approachScores(), issues);
        checkScores(dto.worldScores(), issues);
        if (dto.participants() != null) {
            for (ParticipantDto p : dto.participants()) {
                Participant pp = new Participant(null, 0, p.code(), parseEnum(VisionCondition.class, p.condition()), p.notes());
                Validators.validate(pp).errors().forEach((f, k) -> issues.add(new Issue(k, "participant." + f)));
                if (p.condition() != null && parseEnum(VisionCondition.class, p.condition()) == null) {
                    issues.add(new Issue("import.issue.condition", p.condition()));
                }
                checkScores(p.scores(), issues);
            }
        }
        checkInstant(dto.createdAt(), issues);
        checkInstant(dto.updatedAt(), issues);
        if (!issues.isEmpty()) {
            return new ImportItem(position, uuid, dto.title(), null, Action.INVALID, issues);
        }
        boolean exists = uuid != null && evaluations.findByUuid(uuid).isPresent();
        return new ImportItem(position, uuid, dto.title(), dto, exists ? Action.EXISTING : Action.NEW, List.of());
    }

    private void checkScores(List<ScoreDto> scores, List<Issue> issues) {
        if (scores == null) {
            return;
        }
        for (ScoreDto s : scores) {
            if (s.criterion() == null || catalog.find(s.criterion()).isEmpty()) {
                issues.add(new Issue("import.issue.criterion", String.valueOf(s.criterion())));
            } else if (s.likert() < Likert.MIN || s.likert() > Likert.MAX) {
                issues.add(new Issue("import.issue.likert", s.criterion() + "=" + s.likert()));
            }
        }
    }

    private static void checkInstant(String value, List<Issue> issues) {
        if (value != null && !value.isBlank() && !"null".equals(value)) {
            try {
                Instant.parse(value);
            } catch (DateTimeParseException ex) {
                issues.add(new Issue("import.issue.date", value));
            }
        }
    }

    // ================================================================== importação: gravação

    /**
     * Grava os itens válidos. Itens existentes só são substituídos se {@code replaceExisting}.
     * Cada registro é gravado em transação própria: uma falha não desfaz os demais.
     */
    public ImportSummary apply(List<ImportItem> items, boolean replaceExisting) {
        int inserted = 0;
        int updated = 0;
        int ignored = 0;
        List<ImportItem> invalid = new ArrayList<>();
        for (ImportItem item : items) {
            if (!item.valid()) {
                invalid.add(item);
                ignored++;
                continue;
            }
            boolean exists = item.uuid() != null && evaluations.findByUuid(item.uuid()).isPresent();
            if (exists && !replaceExisting) {
                ignored++;
                continue;
            }
            tx.run(() -> write(item.data()));
            if (exists) {
                updated++;
            } else {
                inserted++;
            }
        }
        return new ImportSummary(inserted, updated, ignored, invalid);
    }

    private void write(EvaluationDto d) {
        VirtualWorld world = resolveWorld(d.virtualWorld());
        AssistiveApproach approach = d.approach() == null ? null : resolveApproach(d.approach());
        String uuid = d.uuid() == null ? UUID.randomUUID().toString() : d.uuid();
        EvaluationStatus status = d.status() == null ? EvaluationStatus.DRAFT : parseStatus(d.status());
        Evaluation existing = evaluations.findByUuid(uuid).orElse(null);
        Evaluation e = new Evaluation(existing == null ? null : existing.id(), uuid, d.title(), world.id(),
                approach == null ? null : approach.id(), d.evaluator(), status, d.notes(), d.recommendations(),
                existing != null ? existing.createdAt() : instantOrNull(d.createdAt()),
                instantOrNull(d.updatedAt()));
        Evaluation saved;
        if (existing == null) {
            saved = evaluations.insert(e);
        } else {
            saved = evaluations.update(e);
            for (ChecklistType t : List.of(ChecklistType.ASSISTIVE_APPROACH, ChecklistType.VIRTUAL_WORLD)) {
                evaluations.scores(saved.id(), t).forEach(s -> evaluations.removeScore(saved.id(), t, s.criterionCode()));
            }
            evaluations.participants(saved.id()).forEach(p -> evaluations.deleteParticipant(p.id()));
        }
        saveScores(saved.id(), ChecklistType.ASSISTIVE_APPROACH, d.approachScores());
        saveScores(saved.id(), ChecklistType.VIRTUAL_WORLD, d.worldScores());
        if (d.participants() != null) {
            for (ParticipantDto p : d.participants()) {
                VisionCondition c = parseEnum(VisionCondition.class, p.condition());
                Participant inserted = evaluations.insertParticipant(new Participant(null, saved.id(), p.code(), c, p.notes()));
                if (p.scores() != null) {
                    p.scores().forEach(s -> evaluations.saveParticipantScore(inserted.id(),
                            new ScoreEntry(s.criterion(), s.likert(), s.note())));
                }
            }
        }
    }

    private void saveScores(long evaluationId, ChecklistType type, List<ScoreDto> scores) {
        if (scores != null) {
            scores.forEach(s -> evaluations.saveScore(evaluationId, type, new ScoreEntry(s.criterion(), s.likert(), s.note())));
        }
    }

    private VirtualWorld resolveWorld(WorldDto w) {
        VirtualWorld found = w.uuid() == null ? null : worlds.findByUuid(w.uuid()).orElse(null);
        if (found == null) {
            found = worlds.findByName(w.name()).orElse(null);
        }
        if (found != null) {
            return found;
        }
        VirtualWorld created = worlds.insert(new VirtualWorld(null, w.uuid() == null ? UUID.randomUUID().toString() : w.uuid(),
                w.name(), w.platform(), w.url(), w.learningContext(), w.description(), null, null));
        if (w.assets() != null) {
            for (AssetDto a : w.assets()) {
                worlds.insertAsset(new Asset(null, created.id(), a.name(), parseEnum(AssetType.class, a.type()),
                        a.altText(), a.color(), a.levelOfDetail(), a.dimensions(), a.scale(), a.description()));
            }
        }
        return created;
    }

    private AssistiveApproach resolveApproach(ApproachDto a) {
        AssistiveApproach found = a.uuid() == null ? null : approaches.findByUuid(a.uuid()).orElse(null);
        if (found == null) {
            found = approaches.findByName(a.name()).orElse(null);
        }
        return found != null ? found : approaches.insert(new AssistiveApproach(null,
                a.uuid() == null ? UUID.randomUUID().toString() : a.uuid(), a.name(), a.vendor(), a.technology(),
                a.reference(), a.description(), null, null));
    }

    // ================================================================== auxiliares

    static EvaluationStatus parseStatus(String value) {
        if (value == null) {
            return null;
        }
        EvaluationStatus s = parseEnum(EvaluationStatus.class, value);
        if (s != null) {
            return s;
        }
        for (EvaluationStatus st : EvaluationStatus.values()) {
            if (st.label().equalsIgnoreCase(value.strip())) {
                return st;
            }
        }
        return null;
    }

    static <E extends Enum<E>> E parseEnum(Class<E> type, String value) {
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static Instant instantOrNull(String v) {
        if (v == null || v.isBlank() || "null".equals(v)) {
            return null;
        }
        return Instant.parse(v);
    }
}
