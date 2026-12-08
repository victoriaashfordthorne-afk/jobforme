package MbemX2.example.JobForMe;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Committed configuration must never contain database credentials or connection details:
 * they come from environment variables (DB_URL, DB_USERNAME, DB_PASSWORD) on the server.
 */
class ConfigurationSecretsTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");

    private static List<Path> configFiles() throws IOException {
        try (Stream<Path> files = Files.list(RESOURCES)) {
            return files.filter(p -> p.getFileName().toString().matches("application.*\\.(yml|yaml|properties)")).toList();
        }
    }

    @Test
    void noDatabaseCredentialsOrHostsAreCommitted() throws IOException {
        Pattern forbidden = Pattern.compile(
                "password=|user=|pooler\\.supabase\\.com|\\.supabase\\.co|jdbc:postgresql://[^$\\s]*@",
                Pattern.CASE_INSENSITIVE);

        for (Path file : configFiles()) {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            assertFalse(forbidden.matcher(text).find(), file + " contains database connection details");
        }
    }

    @Test
    void smsCredentialsComeOnlyFromEnvironmentVariables() throws IOException {
        String shared = Files.readString(RESOURCES.resolve("application.yml"), StandardCharsets.UTF_8);

        assertTrue(shared.contains("account-sid: ${TWILIO_ACCOUNT_SID:}"));
        assertTrue(shared.contains("auth-token: ${TWILIO_AUTH_TOKEN:}"));
        assertTrue(shared.contains("from-number: ${TWILIO_FROM_NUMBER:}"));

        Pattern twilioSecret = Pattern.compile("AC[0-9a-f]{32}|SK[0-9a-f]{32}");
        for (Path file : configFiles()) {
            assertFalse(twilioSecret.matcher(Files.readString(file, StandardCharsets.UTF_8)).find(),
                    file + " contains a Twilio account or key id");
        }
    }

    @Test
    void productionReadsTheDatabaseFromEnvironmentVariables() throws IOException {
        String prod = Files.readString(RESOURCES.resolve("application-prod.yml"), StandardCharsets.UTF_8);

        assertTrue(prod.contains("url: ${DB_URL}"));
        assertTrue(prod.contains("username: ${DB_USERNAME}"));
        assertTrue(prod.contains("password: ${DB_PASSWORD}"));
        assertTrue(prod.contains("ddl-auto: validate"), "production must only validate the schema");
        assertTrue(prod.contains("prepareThreshold: 0"), "needed behind Supabase's transaction pooler");
    }
}
