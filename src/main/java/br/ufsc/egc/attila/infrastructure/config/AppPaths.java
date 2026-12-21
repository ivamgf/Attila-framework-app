package br.ufsc.egc.attila.infrastructure.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Pastas de dados do usuário (RD01/RD02): cada perfil do sistema operacional tem seus
 * próprios dados. Windows: %APPDATA%\AttilaFrameworkApp; macOS: ~/Library/Application Support;
 * Linux: $XDG_DATA_HOME ou ~/.local/share. Na versão portátil (arquivo {@code portable.flag}
 * ao lado do executável ou {@code -Dattila.portable=true}), usa a pasta {@code data} local.
 */
public final class AppPaths {

    public static final String APP_DIR = "AttilaFrameworkApp";

    private final Path dataDir;

    public AppPaths(Path dataDir) {
        this.dataDir = dataDir.toAbsolutePath();
        try {
            Files.createDirectories(this.dataDir);
            Files.createDirectories(backupsDir());
            Files.createDirectories(logsDir());
            Files.createDirectories(draftsDir());
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível criar a pasta de dados " + this.dataDir, e);
        }
    }

    /** Resolve a pasta padrão conforme o sistema operacional. */
    public static AppPaths detect() {
        String override = System.getProperty("attila.dataDir");
        if (override != null && !override.isBlank()) {
            return new AppPaths(Path.of(override));
        }
        if (Boolean.getBoolean("attila.portable") || Files.exists(Path.of("portable.flag"))) {
            return new AppPaths(Path.of("data"));
        }
        return new AppPaths(defaultDataDir());
    }

    static Path defaultDataDir() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String home = System.getProperty("user.home");
        if (os.contains("win")) {
            String appData = System.getenv("APPDATA");
            return Path.of(appData != null ? appData : home, APP_DIR);
        }
        if (os.contains("mac")) {
            return Path.of(home, "Library", "Application Support", APP_DIR);
        }
        String xdg = System.getenv("XDG_DATA_HOME");
        return Path.of(xdg != null && !xdg.isBlank() ? xdg : home + "/.local/share", APP_DIR);
    }

    public Path dataDir() {
        return dataDir;
    }

    public Path databaseFile() {
        String custom = System.getProperty("attila.dbFile");
        return custom != null && !custom.isBlank() ? Path.of(custom) : dataDir.resolve("attila.db");
    }

    public Path backupsDir() {
        return dataDir.resolve("backups");
    }

    public Path logsDir() {
        return dataDir.resolve("logs");
    }

    public Path draftsDir() {
        return dataDir.resolve("drafts");
    }

    public Path preferencesFile() {
        return dataDir.resolve("preferences.json");
    }

    public Path sessionLockFile() {
        return dataDir.resolve("session.lock");
    }
}
