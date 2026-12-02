package MbemX2.example.JobForMe;

import org.junit.jupiter.api.Test;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Keeps the complete PostgreSQL schema for a fresh database (db/schema/) identical to what the
 * entities require. Hibernate writes the PostgreSQL DDL of the current entities to
 * target/schema/; nothing is executed against any database (the test context uses in-memory H2
 * and creates no tables in this context). If this test fails after an entity change, regenerate
 * the committed script from target/schema/postgresql-schema.sql.
 */
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect",
        "spring.jpa.properties.jakarta.persistence.schema-generation.scripts.action=create",
        "spring.jpa.properties.jakarta.persistence.schema-generation.scripts.create-target=target/schema/postgresql-schema.sql",
        "spring.jpa.properties.hibernate.hbm2ddl.delimiter=;",
        "spring.jpa.properties.hibernate.format_sql=false"
})
@ActiveProfiles("test")
class PostgresSchemaScriptTest {

    static final Path GENERATED = Path.of("target", "schema", "postgresql-schema.sql");
    static final Path COMMITTED = Path.of("db", "schema", "jobforme_initial_schema_postgresql.sql");

    static {
        // Hibernate appends to an existing script: start from an empty file.
        try {
            Files.deleteIfExists(GENERATED);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Statements without comments, whitespace-normalised and lower-cased, in a sorted set. */
    static Set<String> statements(String sql) {
        String withoutComments = Arrays.stream(sql.split("\\R"))
                .filter(line -> !line.trim().startsWith("--"))
                .collect(Collectors.joining("\n"));
        return Arrays.stream(withoutComments.split(";"))
                .map(s -> s.replaceAll("\\s+", " ").trim().toLowerCase())
                .filter(s -> s.startsWith("create ") || s.startsWith("alter "))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    void theCommittedSchemaContainsExactlyTheEntitySchema() throws IOException {
        assertTrue(Files.exists(GENERATED), "Hibernate did not write " + GENERATED);
        Set<String> generated = statements(Files.readString(GENERATED, StandardCharsets.UTF_8));
        Set<String> committed = statements(Files.readString(COMMITTED, StandardCharsets.UTF_8));

        assertFalse(generated.isEmpty());
        Set<String> missing = new TreeSet<>(generated);
        missing.removeAll(committed);
        Set<String> extra = new TreeSet<>(committed);
        extra.removeAll(generated);

        assertTrue(missing.isEmpty() && extra.isEmpty(),
                "db/schema is out of date.\nMissing: " + missing + "\nExtra: " + extra);
    }

    @Test
    void theCommittedSchemaIsSafeForAnExistingDatabase() throws IOException {
        String script = Files.readString(COMMITTED, StandardCharsets.UTF_8).toUpperCase();

        assertTrue(script.contains("BEGIN;"));
        assertTrue(script.trim().endsWith("COMMIT;"));
        assertTrue(script.contains("RAISE EXCEPTION"), "must refuse to run on a non-empty database");
        for (String forbidden : new String[]{"DROP ", "DELETE ", "TRUNCATE ", "UPDATE "}) {
            assertFalse(Arrays.stream(script.split("\\R")).filter(l -> !l.trim().startsWith("--"))
                    .anyMatch(l -> l.contains(forbidden)), "the schema script must not contain " + forbidden.trim());
        }
    }
}
