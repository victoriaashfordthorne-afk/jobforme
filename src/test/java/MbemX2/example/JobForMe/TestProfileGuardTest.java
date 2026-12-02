package MbemX2.example.JobForMe;

import org.junit.jupiter.api.Test;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.util.ClassUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Safety net: every Spring Boot test must run with the "test" profile (in-memory H2).
 *
 * <p>Without it, the default "dev" profile connects to the local development PostgreSQL
 * database, where ddl-auto: update changes the schema. This happened once (step 3), so this test
 * fails the build if any @SpringBootTest class does not declare @ActiveProfiles("test").</p>
 */
class TestProfileGuardTest {

    @Test
    void everySpringBootTestUsesTheTestProfile() throws ClassNotFoundException {

        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false) {
                    @Override
                    protected boolean isCandidateComponent(
                            org.springframework.beans.factory.annotation.AnnotatedBeanDefinition definition) {
                        return definition.getMetadata().isIndependent();
                    }
                };
        scanner.addIncludeFilter(new AnnotationTypeFilter(SpringBootTest.class));

        String basePackage = JobForMeApplication.class.getPackageName();
        var candidates = scanner.findCandidateComponents(basePackage);

        assertFalse(candidates.isEmpty(), "no @SpringBootTest classes were found; the guard would be ineffective");

        List<String> missing = new ArrayList<>();

        for (var candidate : candidates) {
            Class<?> testClass = ClassUtils.forName(candidate.getBeanClassName(), getClass().getClassLoader());
            ActiveProfiles profiles = AnnotatedElementUtils.findMergedAnnotation(testClass, ActiveProfiles.class);

            boolean usesTestProfile = profiles != null
                    && (Arrays.asList(profiles.profiles()).contains("test")
                    || Arrays.asList(profiles.value()).contains("test"));

            if (!usesTestProfile) {
                missing.add(testClass.getName());
            }
        }

        assertTrue(missing.isEmpty(),
                "These @SpringBootTest classes do not use @ActiveProfiles(\"test\") and could reach PostgreSQL: " + missing);
    }
}
