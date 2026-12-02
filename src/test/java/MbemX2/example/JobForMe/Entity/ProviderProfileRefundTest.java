package MbemX2.example.JobForMe.Entity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/** Credit reversal after a completed refund may make the balance negative. */
class ProviderProfileRefundTest {

    private ProviderProfile profile;

    @BeforeEach
    void setUp() {
        profile = ProviderProfile.create(mock(User.class), "Akwa", Set.of("PLUMBING"));
        ReflectionTestUtils.setField(profile, "creditsBalance", 3);
    }

    @Test
    void theFullReversalMayGoBelowZero() {
        profile.reverseCreditsForRefund(10);

        assertEquals(-7, profile.getCreditsBalance());
        assertTrue(profile.hasNegativeBalance());
    }

    @Test
    void theReversalMustBePositive() {
        assertThrows(IllegalArgumentException.class, () -> profile.reverseCreditsForRefund(0));
        assertThrows(IllegalArgumentException.class, () -> profile.reverseCreditsForRefund(-1));
        assertEquals(3, profile.getCreditsBalance());
    }

    @Test
    void ordinaryDeductionsStillCannotGoBelowZero() {
        profile.reverseCreditsForRefund(5);

        assertThrows(IllegalStateException.class, () -> profile.deductCredits(1));
        assertEquals(-2, profile.getCreditsBalance());
    }

    @Test
    void addingCreditsRestoresANegativeBalance() {
        profile.reverseCreditsForRefund(5);
        profile.addCredits(4);

        assertEquals(2, profile.getCreditsBalance());
        assertFalse(profile.hasNegativeBalance());
    }

    @Test
    void zeroIsNotNegative() {
        profile.reverseCreditsForRefund(3);

        assertEquals(0, profile.getCreditsBalance());
        assertFalse(profile.hasNegativeBalance());
    }
}
