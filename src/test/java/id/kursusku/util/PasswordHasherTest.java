package id.kursusku.util;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    @Test
    void hashMatchesOnlyTheOriginalPassword() {
        String hash = PasswordHasher.hash("rahasia");

        assertNotEquals("rahasia", hash);
        assertTrue(PasswordHasher.matches("rahasia", hash));
        assertFalse(PasswordHasher.matches("Rahasia", hash));
    }

    @Test
    void seedAdminHashMatchesDocumentedPassword() throws IOException {
        String seed = Files.readString(Path.of("sql", "seed.sql"), StandardCharsets.UTF_8);
        Matcher matcher = Pattern.compile("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}").matcher(seed);

        assertTrue(matcher.find(), "seed.sql harus berisi hash BCrypt");
        assertTrue(PasswordHasher.matches("admin123", matcher.group()));
    }
}
