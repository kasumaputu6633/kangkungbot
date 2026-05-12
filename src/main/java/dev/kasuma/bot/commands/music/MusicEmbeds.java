package dev.kasuma.bot.commands.music;

import dev.kasuma.bot.music.GuildMusicManager;
import dev.kasuma.bot.music.TrackInfo;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;

import java.awt.Color;
import java.util.List;

public final class MusicEmbeds {

    // ── Theme ─────────────────────────────────────────────────────────────────
    private static final Color PRIMARY = new Color(0x1DB954);
    private static final Color INFO    = new Color(0x22D3EE);
    private static final Color ERROR   = new Color(0xEF4444);
    private static final Color WARNING = new Color(0xF59E0B);

    private MusicEmbeds() {}

    // ── Music ─────────────────────────────────────────────────────────────────

    public static MessageEmbed startedPlaying(TrackInfo info) {
        String link = hasText(info.spotifyUrl)
                ? "[**" + truncate(escape(info.title), 100) + "**](" + info.spotifyUrl + ")"
                : "**" + truncate(escape(info.title), 100) + "**";
        String artist = hasText(info.artist) ? " by " + escape(info.artist) : "";
        return compact(PRIMARY, getSourceIcon(info.spotifyUrl) + " Started playing " + link + artist);
    }

    public static MessageEmbed nowPlaying(TrackInfo info, int queueSize) {
        String artist = hasText(info.artist) ? escape(info.artist) : "Unknown Artist";

        EmbedBuilder eb = new EmbedBuilder()
                .setColor(PRIMARY)
                .setAuthor("Now Playing")
                .setTitle(truncate(info.title, 100), hasText(info.spotifyUrl) ? info.spotifyUrl : null)
                .addField("Artist", artist, true)
                .addField("Duration", info.formatDuration(), true)
                .addField("In Queue", queueSize == 0 ? "Nothing up next" : queueSize + " song" + (queueSize > 1 ? "s" : ""), true);

        if (hasText(info.albumArt)) eb.setThumbnail(info.albumArt);

        return eb.build();
    }

    // Overload tanpa queue size untuk backward compat
    public static MessageEmbed nowPlaying(TrackInfo info) {
        return nowPlaying(info, 0);
    }

    public static MessageEmbed addedToQueue(TrackInfo info, int position, long estimatedWaitMs) {
        String trackField = formatTrackLink(info.title, info.spotifyUrl)
                + (hasText(info.artist) ? " by " + escape(info.artist) : "");
        String posLabel = position == 1 ? "Next" : String.valueOf(position);

        EmbedBuilder eb = new EmbedBuilder()
                .setTitle("Added Track")
                .setColor(PRIMARY)
                .addField("Track", trackField, false)
                .addField("Estimated time until played", formatDuration(estimatedWaitMs), true)
                .addField("Track Length", info.formatDuration(), true)
                .addField("​", "​", true)
                .addField("Position in upcoming", posLabel, true)
                .addField("Position in queue", String.valueOf(position), true)
                .addField("​", "​", true);

        if (hasText(info.albumArt))    eb.setThumbnail(info.albumArt);
        if (hasText(info.requestedBy)) eb.setFooter("Requested by " + escape(info.requestedBy));

        return eb.build();
    }

    public static MessageEmbed skipped(TrackInfo track, String skippedBy) {
        String link = formatTrackLink(track.title, track.spotifyUrl);
        String artist = hasText(track.artist) ? " by " + escape(track.artist) : "";
        return compact(PRIMARY, link + artist + " has been skipped by @" + escape(skippedBy));
    }

    public static MessageEmbed queue(List<GuildMusicManager.QueuedTrack> tracks, GuildMusicManager.QueuedTrack current) {
        EmbedBuilder eb = new EmbedBuilder()
                .setTitle("Queue")
                .setColor(PRIMARY);

        if (current != null) {
            TrackInfo info = current.spotifyInfo();
            String line = getSourceIcon(info.spotifyUrl) + " " + formatTrackLink(info.title, info.spotifyUrl)
                    + (hasText(info.artist) ? " by " + escape(info.artist) : "")
                    + " — `" + info.formatDuration() + "`";
            eb.addField("Now Playing", line, false);
        }

        if (tracks.isEmpty()) {
            eb.setDescription("Queue is empty.");
        } else {
            StringBuilder sb = new StringBuilder();
            int max = Math.min(tracks.size(), 10);
            for (int i = 0; i < max; i++) {
                TrackInfo info = tracks.get(i).spotifyInfo();
                sb.append("`").append(i + 1).append(".` ")
                        .append(formatTrackLink(info.title, info.spotifyUrl));
                if (hasText(info.artist)) sb.append(" by ").append(escape(info.artist));
                sb.append(" — `").append(info.formatDuration()).append("`\n");
            }
            if (tracks.size() > 10)
                sb.append("*... and ").append(tracks.size() - 10).append(" more*");
            eb.setDescription(sb.toString());
        }

        return eb.build();
    }

    // ── Status ────────────────────────────────────────────────────────────────

    public static MessageEmbed permissionsUpdated() {
        return compact(PRIMARY, "Permissions have been updated");
    }

    public static MessageEmbed paused() {
        return compact(PRIMARY, "Paused");
    }

    public static MessageEmbed resumed() {
        return compact(PRIMARY, "Resumed");
    }

    public static MessageEmbed queueEmpty() {
        return compact(PRIMARY, "Queue is empty");
    }

    public static MessageEmbed queueEnded() {
        return compact(PRIMARY, "Queue has ended — add more songs with `/play`");
    }

    public static MessageEmbed stopped() {
        return compact(PRIMARY, "Stopped playback and left the voice channel");
    }

    public static MessageEmbed loopEnabled() {
        return compact(PRIMARY, "Loop enabled");
    }

    public static MessageEmbed loopDisabled() {
        return compact(PRIMARY, "Loop disabled");
    }

    public static MessageEmbed shuffled() {
        return compact(PRIMARY, "Queue shuffled");
    }

    // ── Utility embeds ────────────────────────────────────────────────────────

    public static MessageEmbed error(String message) {
        return compact(ERROR, message);
    }

    public static MessageEmbed warning(String message) {
        return compact(WARNING, message);
    }

    public static MessageEmbed info(String message) {
        return compact(INFO, message);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static MessageEmbed compact(Color color, String description) {
        return new EmbedBuilder()
                .setDescription(truncate(description, 2048))
                .setColor(color)
                .build();
    }

    public static String formatDuration(long ms) {
        long minutes = ms / 60000;
        long seconds = (ms % 60000) / 1000;
        return String.format("%d:%02d", minutes, seconds);
    }

    public static String truncate(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }

    public static String escape(String text) {
        if (text == null) return "";
        return text.replace("@everyone", "@​everyone")
                   .replace("@here", "@​here")
                   .replace("@&", "@​&");
    }

    public static String formatTrackLink(String title, String url) {
        String safe = truncate(escape(title), 100);
        if (hasText(url)) return "[" + safe + "](" + url + ")";
        return safe;
    }

    public static String getSourceIcon(String url) {
        if (url == null) return "🎧";
        if (url.contains("spotify.com"))                        return "🟢";
        if (url.contains("youtube.com") || url.contains("youtu.be")) return "▶️";
        if (url.contains("deezer.com"))                         return "🎵";
        if (url.contains("apple.com"))                          return "🍎";
        return "🎧";
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }
}
