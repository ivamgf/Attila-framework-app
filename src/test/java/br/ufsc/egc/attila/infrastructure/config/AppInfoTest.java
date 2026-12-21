package br.ufsc.egc.attila.infrastructure.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Garante que a versão exibida no app é a mesma do pom.xml, que é a usada
 * pelo instalador (o Windows Installer só atualiza quando a versão aumenta).
 */
class AppInfoTest {

    @Test
    void versionMatchesPomVersion() throws Exception {
        String pom = Files.readString(Path.of("pom.xml"));
        // Primeira <version> depois de <artifactId> do projeto
        Matcher m = Pattern.compile("<artifactId>attila-framework-app</artifactId>\\s*<version>([^<]+)</version>")
                .matcher(pom);
        assertTrue(m.find(), "versão do projeto não encontrada no pom.xml");
        assertEquals(m.group(1), AppInfo.VERSION);
        assertTrue(AppInfo.VERSION.matches("\\d+\\.\\d+\\.\\d+"), "o instalador exige versão X.Y.Z");
    }
}
