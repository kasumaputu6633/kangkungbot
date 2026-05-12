package dev.kasuma.bot.db;

import dev.kasuma.bot.music.TrackInfo;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class QueueRepository {

    public record SavedTrack(TrackInfo info, boolean isCurrent, long playbackPosMs, String voiceChannelId) {}

    private final Connection conn;

    public QueueRepository(Database db) {
        this.conn = db.getConnection();
    }

    public void saveQueue(long guildId, TrackInfo current, long playbackPosMs, String voiceChannelId,
                          List<TrackInfo> queue) {
        try {
            conn.setAutoCommit(false);

            // Delete + batch insert dalam satu transaksi
            try (PreparedStatement del = conn.prepareStatement(
                    "DELETE FROM guild_queue WHERE guild_id = ?")) {
                del.setString(1, String.valueOf(guildId));
                del.executeUpdate();
            }

            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO guild_queue
                        (guild_id, position, title, artist, album_art, duration_ms,
                         spotify_url, requested_by, is_current, playback_pos_ms, voice_channel_id)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """)) {

                int pos = 0;
                if (current != null) {
                    setTrackParams(ps, guildId, current, pos++, true, playbackPosMs, voiceChannelId);
                    ps.addBatch();
                }
                for (TrackInfo t : queue) {
                    setTrackParams(ps, guildId, t, pos++, false, 0, voiceChannelId);
                    ps.addBatch();
                }
                ps.executeBatch();
            }

            conn.commit();
        } catch (SQLException e) {
            try { conn.rollback(); } catch (SQLException ignored) {}
            throw new RuntimeException("Failed to save queue", e);
        } finally {
            try { conn.setAutoCommit(true); } catch (SQLException ignored) {}
        }
    }

    public List<SavedTrack> loadQueue(long guildId) {
        List<SavedTrack> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM guild_queue WHERE guild_id = ? ORDER BY position ASC")) {
            ps.setString(1, String.valueOf(guildId));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                TrackInfo info = new TrackInfo(
                        rs.getString("title"),
                        rs.getString("artist"),
                        rs.getString("album_art"),
                        rs.getLong("duration_ms"),
                        rs.getString("spotify_url"),
                        rs.getString("requested_by")
                );
                result.add(new SavedTrack(
                        info,
                        rs.getInt("is_current") == 1,
                        rs.getLong("playback_pos_ms"),
                        rs.getString("voice_channel_id")
                ));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load queue", e);
        }
        return result;
    }

    public List<Long> getAllGuildIds() {
        List<Long> ids = new ArrayList<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                     "SELECT DISTINCT guild_id FROM guild_queue")) {
            while (rs.next()) ids.add(Long.parseLong(rs.getString("guild_id")));
        } catch (SQLException e) {
            throw new RuntimeException("Failed to load guild ids", e);
        }
        return ids;
    }

    public void clearQueue(long guildId) {
        try (PreparedStatement ps = conn.prepareStatement(
                "DELETE FROM guild_queue WHERE guild_id = ?")) {
            ps.setString(1, String.valueOf(guildId));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to clear queue", e);
        }
    }

    public void updatePlaybackPosition(long guildId, long posMs) {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE guild_queue SET playback_pos_ms = ? WHERE guild_id = ? AND is_current = 1")) {
            ps.setLong(1, posMs);
            ps.setString(2, String.valueOf(guildId));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update playback position", e);
        }
    }

    private void setTrackParams(PreparedStatement ps, long guildId, TrackInfo info, int position,
                                 boolean isCurrent, long playbackPosMs, String voiceChannelId) throws SQLException {
        ps.setString(1, String.valueOf(guildId));
        ps.setInt(2, position);
        ps.setString(3, info.title);
        ps.setString(4, info.artist);
        ps.setString(5, info.albumArt);
        ps.setLong(6, info.durationMs);
        ps.setString(7, info.spotifyUrl);
        ps.setString(8, info.requestedBy);
        ps.setInt(9, isCurrent ? 1 : 0);
        ps.setLong(10, playbackPosMs);
        ps.setString(11, voiceChannelId);
    }
}
