package dev.kasuma.bot.music;

import dev.arbjerg.lavalink.client.LavalinkClient;
import dev.arbjerg.lavalink.client.NodeOptions;
import dev.arbjerg.lavalink.client.event.ReadyEvent;
import dev.arbjerg.lavalink.client.event.TrackEndEvent;
import dev.arbjerg.lavalink.client.event.TrackStartEvent;
import dev.arbjerg.lavalink.client.Helpers;
import dev.kasuma.bot.db.QueueRepository;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.Activity;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class LavaPlayerManager {

    private static final Logger log = LoggerFactory.getLogger(LavaPlayerManager.class);

    private final LavalinkClient client;
    private QueueRepository repository;
    private JDA jda;
    private String pendingActivity;
    private InactivityHandler inactivityHandler;
    private final ScheduledExecutorService positionPoller = Executors.newSingleThreadScheduledExecutor();

    public LavaPlayerManager(String botToken, String host, int port, String password) {
        this.client = new LavalinkClient(Helpers.getUserIdFromToken(botToken));

        client.addNode(new NodeOptions.Builder()
                .setName("main")
                .setServerUri(URI.create("ws://" + host + ":" + port))
                .setPassword(password)
                .build());

        client.on(TrackStartEvent.class).subscribe(event -> {
            log.info("Track started in guild {}: {}", event.getGuildId(),
                    event.getTrack().getInfo().getTitle());
            GuildMusicManager manager = GuildMusicManager.get(event.getGuildId());
            if (inactivityHandler != null) inactivityHandler.onTrackStarted(event.getGuildId());
            if (manager.getCurrent() != null) {
                String title = manager.getCurrent().spotifyInfo().title;
                String artist = manager.getCurrent().spotifyInfo().artist;
                String activityText = title + (artist != null && !artist.isBlank() ? " by " + artist : "");
                if (jda != null) {
                    String vcId = manager.getVoiceChannelId();
                    if (vcId != null) VoiceChannelStatus.set(jda, vcId, "🎶  " + title + (artist != null && !artist.isBlank() ? " by " + artist : ""));
                } else {
                    pendingActivity = activityText;
                }
            }
        });

        client.on(TrackEndEvent.class).subscribe(event -> {
            if (!event.getEndReason().getMayStartNext()) return;

            long guildId = event.getGuildId();
            GuildMusicManager manager = GuildMusicManager.get(guildId);
            GuildMusicManager.QueuedTrack next = manager.poll();

            if (next == null) {
                if (jda != null) {
                    String vcId = manager.getVoiceChannelId();
                    if (vcId != null) VoiceChannelStatus.set(jda, vcId, "⏳ Waiting for next song...");
                    String tcId = manager.getTextChannelId();
                    if (tcId != null) {
                        net.dv8tion.jda.api.entities.channel.concrete.TextChannel tc = jda.getTextChannelById(tcId);
                        if (tc != null) tc.sendMessageEmbeds(dev.kasuma.bot.commands.music.MusicEmbeds.queueEnded()).queue();
                    }
                }
                if (inactivityHandler != null) inactivityHandler.onQueueEnded(guildId);
                return;
            }

            manager.setCurrent(next);
            client.getOrCreateLink(guildId)
                    .updatePlayer(update -> update.setTrack(next.lavalinkTrack()))
                    .subscribe();
        });

        // Restore queues once Lavalink node is ready
        client.on(ReadyEvent.class).subscribe(event -> {
            if (repository != null && jda != null) restoreQueues();
        });
    }

    public void setRepository(QueueRepository repository) {
        this.repository = repository;
    }

    public void setInactivityHandler(InactivityHandler handler) {
        this.inactivityHandler = handler;
    }

    public void setJda(JDA jda) {
        this.jda = jda;
        // Static bot presence
        jda.getPresence().setActivity(Activity.listening("/play to listen music"));

        if (pendingActivity != null) {
            // Apply voice channel status for any guild that was already playing
            for (GuildMusicManager manager : GuildMusicManager.getAll().values()) {
                String vcId = manager.getVoiceChannelId();
                if (vcId != null && manager.getCurrent() != null) {
                    String title = manager.getCurrent().spotifyInfo().title;
                    String artist = manager.getCurrent().spotifyInfo().artist;
                    String status = title + (artist != null && !artist.isBlank() ? " by " + artist : "");
                    VoiceChannelStatus.set(jda, vcId, "🎶  " + status);
                }
            }
            pendingActivity = null;
        }

        // If node is already ready by the time JDA is set, restore immediately
        boolean nodeReady = client.getNodes().stream().anyMatch(n -> n.getAvailable());
        if (nodeReady && repository != null) restoreQueues();

        // Poll playback position every 5 seconds and persist to DB
        positionPoller.scheduleAtFixedRate(() -> {
            if (repository == null) return;
            for (long guildId : GuildMusicManager.getAll().keySet()) {
                GuildMusicManager manager = GuildMusicManager.get(guildId);
                if (manager.getCurrent() == null) continue;
                client.getOrCreateLink(guildId)
                        .getPlayer()
                        .subscribe(player -> {
                            if (player != null && player.getPosition() > 0) {
                                repository.updatePlaybackPosition(guildId, player.getPosition());
                            }
                        });
            }
        }, 5, 5, TimeUnit.SECONDS);
    }

    public LavalinkClient getClient() {
        return client;
    }

    private void restoreQueues() {
        List<Long> guildIds = repository.getAllGuildIds();
        if (guildIds.isEmpty()) return;

        log.info("Restoring queues for {} guild(s)...", guildIds.size());

        for (long guildId : guildIds) {
            List<QueueRepository.SavedTrack> saved = repository.loadQueue(guildId);
            if (saved.isEmpty()) continue;

            QueueRepository.SavedTrack currentSaved = saved.stream()
                    .filter(QueueRepository.SavedTrack::isCurrent)
                    .findFirst()
                    .orElse(null);

            if (currentSaved == null) continue;

            String voiceChannelId = currentSaved.voiceChannelId();
            if (voiceChannelId == null) continue;

            VoiceChannel vc = jda.getVoiceChannelById(voiceChannelId);
            if (vc == null) {
                log.warn("Voice channel {} not found for guild {}, skipping restore", voiceChannelId, guildId);
                repository.clearQueue(guildId);
                continue;
            }

            // Rebuild in-memory queue (without lavalinkTrack — will be null until played)
            GuildMusicManager manager = GuildMusicManager.get(guildId);
            manager.setVoiceChannelId(voiceChannelId);

            for (QueueRepository.SavedTrack st : saved) {
                if (!st.isCurrent()) {
                    manager.enqueue(new GuildMusicManager.QueuedTrack(null, st.info()));
                }
            }

            // Join voice and search+play the current track
            jda.getDirectAudioController().connect(vc);

            String searchQuery = "ytsearch:" + currentSaved.info().artist + " " + currentSaved.info().title + " official audio";
            long seekMs = currentSaved.playbackPosMs();

            client.getOrCreateLink(guildId).loadItem(searchQuery)
                    .doOnError(err -> log.warn("Failed to restore track for guild {}: {}", guildId, err.getMessage()))
                    .onErrorComplete()
                    .subscribe(result -> {
                        dev.arbjerg.lavalink.client.player.Track track = null;
                        if (result instanceof dev.arbjerg.lavalink.client.player.TrackLoaded tl) {
                            track = tl.getTrack();
                        } else if (result instanceof dev.arbjerg.lavalink.client.player.SearchResult sr) {
                            if (!sr.getTracks().isEmpty()) track = sr.getTracks().get(0);
                        }

                        if (track == null) {
                            log.warn("Could not resolve track for guild {} on restore", guildId);
                            return;
                        }

                        final dev.arbjerg.lavalink.client.player.Track finalTrack = track;
                        GuildMusicManager.QueuedTrack queued = new GuildMusicManager.QueuedTrack(finalTrack, currentSaved.info());
                        manager.setCurrent(queued);

                        client.getOrCreateLink(guildId)
                                .updatePlayer(update -> update.setTrack(finalTrack).setPosition(seekMs))
                                .subscribe(p -> log.info("Restored guild {} at {}ms", guildId, seekMs));
                    });
        }
    }

    public void shutdown() {
        positionPoller.shutdown();
        if (inactivityHandler != null) inactivityHandler.shutdown();
        client.close();
    }
}
