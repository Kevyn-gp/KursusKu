package id.kursusku.service;

import id.kursusku.util.Database;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Menyiapkan PostgreSQL untuk tes. Tes dilewati jika -Dtest.db.url tidak diisi. Hanya database yang
 * namanya berakhiran _test yang diterima, karena seluruh isinya DIHAPUS lalu diisi data contoh.
 */
final class TestDatabase {

    private TestDatabase() {
    }

    static Database reset(Path directory) throws IOException, SQLException {
        String url = System.getProperty("test.db.url", "");
        assumeTrue(!url.isBlank(), "test.db.url tidak diisi; tes database dilewati");
        assertTrue(url.matches("[^?]+_test(\\?.*)?"), "Nama database tes harus berakhiran _test");

        Path config = directory.resolve("db.properties");
        Files.writeString(config, "db.url=" + url
                + "\ndb.user=" + System.getProperty("test.db.user", "postgres")
                + "\ndb.password=" + System.getProperty("test.db.password", "") + "\n");
        Database database = new Database(config);
        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("DROP SCHEMA public CASCADE; CREATE SCHEMA public;");
            statement.execute(Files.readString(Path.of("sql", "schema.sql"), StandardCharsets.UTF_8));
            statement.execute(Files.readString(Path.of("sql", "seed.sql"), StandardCharsets.UTF_8));
        }
        return database;
    }
}
