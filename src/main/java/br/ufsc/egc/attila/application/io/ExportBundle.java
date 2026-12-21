package br.ufsc.egc.attila.application.io;

import java.util.List;

/**
 * Formato JSON de exportação/importação (RF05/RF06). Leva a versão do esquema (RD03).
 */
public record ExportBundle(int formatVersion, int schemaVersion, String appVersion, String exportedAt,
                           List<EvaluationDto> evaluations) {

    public static final int FORMAT_VERSION = 1;

    /** Avaliação completa, com virtual world, ferramenta, respostas e participantes. */
    public record EvaluationDto(String uuid, String title, String evaluator, String status, String notes,
                                String recommendations, String createdAt, String updatedAt,
                                WorldDto virtualWorld, ApproachDto approach,
                                List<ScoreDto> approachScores, List<ScoreDto> worldScores,
                                List<ParticipantDto> participants) {
    }

    public record WorldDto(String uuid, String name, String platform, String url, String learningContext,
                           String description, List<AssetDto> assets) {
    }

    public record AssetDto(String name, String type, String altText, String color, String levelOfDetail,
                           String dimensions, String scale, String description) {
    }

    public record ApproachDto(String uuid, String name, String vendor, String technology, String reference,
                              String description) {
    }

    public record ScoreDto(String criterion, int likert, String note) {
    }

    public record ParticipantDto(String code, String condition, String notes, List<ScoreDto> scores) {
    }
}
