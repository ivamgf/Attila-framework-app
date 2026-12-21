package br.ufsc.egc.attila.application;

/** Manifesto gravado dentro do arquivo de backup (RD03): versão do app e do esquema. */
public record BackupManifest(String app, String appVersion, int schemaVersion, String createdAt) {
}
