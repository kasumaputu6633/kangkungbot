package dev.kasuma.bot.db;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class Database {

    private static final Logger log = LoggerFactory.getLogger(Database.class);
    private static final String URL = "jdbc:sqlite:data/bot.db";

    private final Connection connection;

    public Database() {
        try {
            new java.io.File("data").mkdirs();
            this.connection = DriverManager.getConnection(URL);
            init();
            log.info("SQLite database connected.");
        } catch (SQLException e) {
            throw new RuntimeException("Failed to connect to SQLite", e);
        }
    }

    private void init() throws SQLException {
        try (Statement stmt = connection.createStatement()) {
            stmt.executeUpdate("""
                CREATE TABLE IF NOT EXISTS guild_queue (
                    id              INTEGER PRIMARY KEY AUTOINCREMENT,
                    guild_id        TEXT NOT NULL,
                    position        INTEGER NOT NULL,
                    title           TEXT NOT NULL,
                    artist          TEXT,
                    album_art       TEXT,
                    duration_ms     INTEGER NOT NULL,
                    spotify_url     TEXT,
                    requested_by    TEXT,
                    is_current      INTEGER NOT NULL DEFAULT 0,
                    playback_pos_ms INTEGER NOT NULL DEFAULT 0,
                    voice_channel_id TEXT
                )
            """);
        }
    }

    public Connection getConnection() {
        return connection;
    }

    public void close() {
        try {
            if (connection != null && !connection.isClosed()) connection.close();
        } catch (SQLException e) {
            log.warn("Error closing SQLite connection", e);
        }
    }
}
