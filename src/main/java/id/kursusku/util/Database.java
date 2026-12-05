package id.kursusku.util;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/** Membuka koneksi PostgreSQL memakai pengaturan di db.properties. */
public class Database {

    private static final Path CONFIG_FILE = Path.of("db.properties");

    private final Path configFile;

    public Database() {
        this(CONFIG_FILE);
    }

    public Database(Path configFile) {
        this.configFile = configFile;
    }

    public Connection getConnection() throws SQLException {
        Properties config = loadConfig();
        return DriverManager.getConnection(
                required(config, "db.url"),
                required(config, "db.user"),
                config.getProperty("db.password", ""));
    }

    private Properties loadConfig() throws SQLException {
        if (!Files.exists(configFile)) {
            throw new SQLException("File " + configFile.toAbsolutePath()
                    + " tidak ditemukan. Salin db.properties.example menjadi db.properties.");
        }
        Properties config = new Properties();
        try (Reader reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
            config.load(reader);
        } catch (IOException e) {
            throw new SQLException("Gagal membaca " + configFile.toAbsolutePath() + ".", e);
        }
        return config;
    }

    private static String required(Properties config, String key) throws SQLException {
        String value = config.getProperty(key, "").trim();
        if (value.isEmpty()) {
            throw new SQLException("Pengaturan " + key + " belum diisi di db.properties.");
        }
        return value;
    }
}
