package MbemX2.example.JobForMe.Service;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class PaymentReferencesTest {

    private static final Pattern FORMAT = Pattern.compile("^JF-[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{8}$");

    @Test
    void referencesHaveTheShortFormatWithoutAmbiguousCharacters() {

        for (int i = 0; i < 1_000; i++) {
            String reference = PaymentReferences.generate();

            assertTrue(FORMAT.matcher(reference).matches(), reference);
            assertFalse(reference.substring(3).matches(".*[01OIL].*"), reference);
        }
    }

    @Test
    void referencesAreRandom() {

        Set<String> references = new HashSet<>();

        for (int i = 0; i < 1_000; i++) {
            references.add(PaymentReferences.generate());
        }

        // About 8.5 x 10^11 possible values: 1,000 draws are practically never equal.
        assertEquals(1_000, references.size());
    }

    @Test
    void alphabetExcludesConfusableCharacters() {
        assertEquals(31, PaymentReferences.ALPHABET.length());
        assertFalse(PaymentReferences.ALPHABET.matches(".*[01OIL].*"));
    }
}
