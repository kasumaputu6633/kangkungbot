package dev.kasuma.bot.music;

public class TrackInfo {
    public final String title;
    public final String artist;
    public final String albumArt;
    public final long durationMs;
    public final String spotifyUrl;
    public final String requestedBy;

    public TrackInfo(String title, String artist, String albumArt, long durationMs, String spotifyUrl, String requestedBy) {
        this.title = title;
        this.artist = artist;
        this.albumArt = albumArt;
        this.durationMs = durationMs;
        this.spotifyUrl = spotifyUrl;
        this.requestedBy = requestedBy;
    }

    public String formatDuration() {
        long minutes = durationMs / 60000;
        long seconds = (durationMs % 60000) / 1000;
        return String.format("%d:%02d", minutes, seconds);
    }
}
