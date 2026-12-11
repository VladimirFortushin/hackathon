
package ru.hackathon.unit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.hackathon.user.service.ReferralCodeGenerator;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ReferralCodeGeneratorTest {

    private final ReferralCodeGenerator generator =
            new ReferralCodeGenerator();

    @Test
    @DisplayName("Referral code has correct format")
    void correctCodeFormat() {

        for (int i = 0; i < 1000; i++) {

            String code = generator.generate();

            assertNotNull(code);

            assertEquals(8, code.length());

            assertTrue(code.matches("[A-Z0-9]{8}"));
        }
    }

    @Test
    @DisplayName("Generator produces different codes")
    void generatesDifferentCodes() {

        Set<String> codes = new HashSet<>();

        for (int i = 0; i < 1000; i++) {

            codes.add(generator.generate());
        }

        assertTrue(
                codes.size() > 990,
                "Generator must produce diverse codes"
        );
    }
}
