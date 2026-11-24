package MbemX2.example.JobForMe.Service;

import java.security.SecureRandom;

/**
 * JobForMe payment references: "JF-" followed by 8 characters from an alphabet without easily
 * confused characters (no 0/O, 1/I/L), so a provider can type it in a Mobile Money payment note.
 *
 * <p>31 possible characters, 8 positions: about 8.5 × 10^11 combinations. Generated with
 * {@link SecureRandom}; uniqueness is still checked before saving and guaranteed by the
 * database constraint uk_payment_reference.</p>
 */
public final class PaymentReferences {

    static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    static final String PREFIX = "JF-";
    static final int LENGTH = 8;

    private static final SecureRandom RANDOM = new SecureRandom();

    private PaymentReferences() {
    }

    public static String generate() {

        StringBuilder reference = new StringBuilder(PREFIX.length() + LENGTH).append(PREFIX);

        for (int i = 0; i < LENGTH; i++) {
            reference.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }

        return reference.toString();
    }
}
