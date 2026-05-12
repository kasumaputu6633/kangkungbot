package dev.kasuma.bot.commands.music;

import dev.arbjerg.lavalink.client.LavalinkClient;
import dev.arbjerg.lavalink.client.player.Track;
import dev.kasuma.bot.music.GuildMusicManager;
import dev.kasuma.bot.music.GuildMusicManager.QueuedTrack;
import dev.kasuma.bot.music.TrackInfo;
import dev.kasuma.bot.spotify.SpotifyService;
import net.dv8tion.jda.api.entities.GuildVoiceState;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import reactor.core.publisher.Mono;

import javax.annotation.Nonnull;
import java.util.List;

public class PlayCommand extends ListenerAdapter {

    private static final String[] MV_KEYWORDS = {"m/v", "mv", "music video", "뮤직비디오", "official video"};

    private final SpotifyService spotify;
    private final LavalinkClient lavalink;

    public PlayCommand(SpotifyService spotify, LavalinkClient lavalink) {
        this.spotify = spotify;
        this.lavalink = lavalink;
    }

    @Override
    public void onSlashCommandInteraction(@Nonnull SlashCommandInteractionEvent event) {
        if (!event.getName().equals("play")) return;

        String query = event.getOption("query").getAsString();
        Member member = event.getMember();
        GuildVoiceState voiceState = member.getVoiceState();

        if (voiceState == null || !voiceState.inAudioChannel()) {
            event.replyEmbeds(MusicEmbeds.error("Kamu harus join voice channel dulu!")).setEphemeral(true).queue();
            return;
        }

        event.deferReply().queue();

        se.michaelthelin.spotify.model_objects.specification.Track spotifyTrack;
        if (query.startsWith("https://open.spotify.com/track/")) {
            String trackId = query.split("/track/")[1].split("\\?")[0];
            spotifyTrack = spotify.getTrack(trackId);
        } else {
            spotifyTrack = spotify.searchTrack(query);
        }

        if (spotifyTrack == null) {
            event.getHook().editOriginalEmbeds(MusicEmbeds.error("Spotify is currently unavailable. This is not an issue with the bot — please try again in a moment.")).queue();
            return;
        }

        TrackInfo info = new TrackInfo(
                spotifyTrack.getName(),
                spotifyTrack.getArtists() != null && spotifyTrack.getArtists().length > 0
                        ? spotifyTrack.getArtists()[0].getName() : "",
                spotifyTrack.getAlbum() != null && spotifyTrack.getAlbum().getImages() != null
                        && spotifyTrack.getAlbum().getImages().length > 0
                        ? spotifyTrack.getAlbum().getImages()[0].getUrl() : null,
                spotifyTrack.getDurationMs(),
                spotifyTrack.getExternalUrls().get("spotify"),
                member.getUser().getName()
        );

        long guildId = event.getGuild().getIdLong();
        GuildMusicManager manager = GuildMusicManager.get(guildId);
        manager.setVoiceChannelId(voiceState.getChannel().getId());
        manager.setTextChannelId(event.getChannel().getId());
        event.getGuild().getJDA().getDirectAudioController().connect(voiceState.getChannel());

        boolean nodeAvailable = lavalink.getNodes().stream().anyMatch(n -> n.getAvailable());
        if (!nodeAvailable) {
            event.getHook().editOriginalEmbeds(MusicEmbeds.error("Lavalink server tidak tersedia, coba beberapa saat lagi.")).queue();
            return;
        }

        String artist = spotifyTrack.getArtists() != null && spotifyTrack.getArtists().length > 0
                ? spotifyTrack.getArtists()[0].getName() : spotifyTrack.getName();
        String base = artist + " " + spotifyTrack.getName();
        String[] queries = {
                "ytsearch:" + base + " official audio",
                "ytsearch:" + base + " audio",
                "ytsearch:" + base + " lyrics",
                "ytsearch:" + base
        };

        resolveWithFallback(queries, 0, guildId)
                .doOnError(err -> event.getHook().editOriginalEmbeds(MusicEmbeds.error("Error: " + err.getMessage())).queue())
                .onErrorComplete()
                .subscribe(track -> {
                    if (track == null) {
                        event.getHook().editOriginalEmbeds(MusicEmbeds.error("Tidak bisa menemukan audio untuk lagu ini.")).queue();
                        return;
                    }
                    playOrQueue(event, manager, guildId, new QueuedTrack(track, info));
                });
    }

    private Mono<Track> resolveWithFallback(String[] queries, int index, long guildId) {
        if (index >= queries.length) return Mono.empty();

        return lavalink.getOrCreateLink(guildId).loadItem(queries[index])
                .flatMap(result -> {
                    Track candidate = null;
                    if (result instanceof dev.arbjerg.lavalink.client.player.TrackLoaded tl) {
                        candidate = tl.getTrack();
                    } else if (result instanceof dev.arbjerg.lavalink.client.player.SearchResult sr) {
                        List<Track> tracks = sr.getTracks();
                        // Pick first non-MV result
                        candidate = tracks.stream()
                                .filter(t -> !isMv(t.getInfo().getTitle()))
                                .findFirst()
                                .orElse(tracks.isEmpty() ? null : tracks.get(0));
                    }

                    if (candidate != null && !isMv(candidate.getInfo().getTitle())) {
                        return Mono.just(candidate);
                    }

                    // Result is MV or empty, try next query
                    final Track fallbackCandidate = candidate;
                    return resolveWithFallback(queries, index + 1, guildId)
                            .switchIfEmpty(fallbackCandidate != null ? Mono.just(fallbackCandidate) : Mono.empty());
                });
    }

    private boolean isMv(String title) {
        if (title == null) return false;
        String lower = title.toLowerCase();
        for (String kw : MV_KEYWORDS) {
            if (lower.contains(kw)) return true;
        }
        return false;
    }

    private void playOrQueue(SlashCommandInteractionEvent event, GuildMusicManager manager, long guildId, QueuedTrack queued) {
        if (manager.getCurrent() == null) {
            manager.setCurrent(queued);
            lavalink.getOrCreateLink(guildId)
                    .updatePlayer(update -> update.setTrack(queued.lavalinkTrack()))
                    .subscribe();
            event.getHook().editOriginalEmbeds(MusicEmbeds.startedPlaying(queued.spotifyInfo())).queue();
        } else {
            manager.enqueue(queued);
            List<QueuedTrack> queue = manager.getQueue();
            long waitMs = queue.stream()
                    .limit(queue.size() - 1)
                    .mapToLong(t -> t.spotifyInfo().durationMs)
                    .sum();
            if (manager.getCurrent() != null) waitMs += manager.getCurrent().spotifyInfo().durationMs;
            event.getHook().editOriginalEmbeds(MusicEmbeds.addedToQueue(queued.spotifyInfo(), queue.size(), waitMs)).queue();
        }
    }
}
