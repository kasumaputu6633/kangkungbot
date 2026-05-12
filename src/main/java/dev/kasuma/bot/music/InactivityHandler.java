package dev.kasuma.bot.music;

import dev.arbjerg.lavalink.client.LavalinkClient;
import dev.kasuma.bot.commands.music.MusicEmbeds;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import net.dv8tion.jda.api.events.guild.voice.GuildVoiceUpdateEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nonnull;
import java.util.Map;
import java.util.concurrent.*;

public class InactivityHandler extends ListenerAdapter {

    private static final Logger log = LoggerFactory.getLogger(InactivityHandler.class);
    private static final long TIMEOUT_MINUTES = 20;

    private final LavalinkClient lavalink;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    private final Map<Long, ScheduledFuture<?>> emptyChannelTimers = new ConcurrentHashMap<>();
    private final Map<Long, ScheduledFuture<?>> inactivityTimers = new ConcurrentHashMap<>();

    public InactivityHandler(LavalinkClient lavalink) {
        this.lavalink = lavalink;
    }

    public void onTrackStarted(long guildId) {
        cancelInactivityTimer(guildId);
        cancelEmptyChannelTimer(guildId);
    }

    public void onQueueEnded(long guildId) {
        scheduleInactivityLeave(guildId);
    }

    private void scheduleInactivityLeave(long guildId) {
        cancelInactivityTimer(guildId);
        ScheduledFuture<?> future = scheduler.schedule(() -> {
            GuildMusicManager manager = GuildMusicManager.get(guildId);
            if (manager.getCurrent() != null) return;
            leaveAndNotify(guildId, "No songs have been played for " + TIMEOUT_MINUTES + " minutes.");
        }, TIMEOUT_MINUTES, TimeUnit.MINUTES);
        inactivityTimers.put(guildId, future);
    }

    private void scheduleEmptyChannelLeave(long guildId) {
        cancelEmptyChannelTimer(guildId);
        ScheduledFuture<?> future = scheduler.schedule(() ->
                leaveAndNotify(guildId, "The voice channel has been empty for " + TIMEOUT_MINUTES + " minutes."),
                TIMEOUT_MINUTES, TimeUnit.MINUTES);
        emptyChannelTimers.put(guildId, future);
    }

    private void leaveAndNotify(long guildId, String reason) {
        GuildMusicManager manager = GuildMusicManager.get(guildId);

        manager.clear();
        GuildMusicManager.remove(guildId);

        lavalink.getOrCreateLink(guildId)
                .updatePlayer(update -> update.setTrack(null).setPaused(false))
                .subscribe();

        log.info("Auto-leaving guild {} — {}", guildId, reason);
    }

    public void cancelAll(long guildId) {
        cancelEmptyChannelTimer(guildId);
        cancelInactivityTimer(guildId);
    }

    private void cancelEmptyChannelTimer(long guildId) {
        ScheduledFuture<?> f = emptyChannelTimers.remove(guildId);
        if (f != null) f.cancel(false);
    }

    private void cancelInactivityTimer(long guildId) {
        ScheduledFuture<?> f = inactivityTimers.remove(guildId);
        if (f != null) f.cancel(false);
    }

    @Override
    public void onGuildVoiceUpdate(@Nonnull GuildVoiceUpdateEvent event) {
        if (event.getMember().getUser().isBot()) return;

        long guildId = event.getGuild().getIdLong();
        GuildMusicManager manager = GuildMusicManager.get(guildId);
        String vcId = manager.getVoiceChannelId();
        if (vcId == null) return;

        // User join ke channel bot — batalkan empty timer
        if (event.getChannelJoined() != null && event.getChannelJoined().getId().equals(vcId)) {
            cancelEmptyChannelTimer(guildId);
            return;
        }

        // User keluar dari channel bot
        if (event.getChannelLeft() == null || !event.getChannelLeft().getId().equals(vcId)) return;

        VoiceChannel vc = event.getGuild().getVoiceChannelById(vcId);
        if (vc == null) return;

        long humanCount = vc.getMembers().stream()
                .filter(m -> !m.getUser().isBot())
                .count();

        if (humanCount == 0) {
            String tcId = manager.getTextChannelId();
            if (tcId != null) {
                TextChannel tc = event.getGuild().getTextChannelById(tcId);
                if (tc != null) {
                    tc.sendMessageEmbeds(MusicEmbeds.warning(
                            "The voice channel is now empty. I'll leave in " + TIMEOUT_MINUTES + " minutes if no one joins."
                    )).queue();
                }
            }
            scheduleEmptyChannelLeave(guildId);
        } else {
            cancelEmptyChannelTimer(guildId);
        }
    }

    public void shutdown() {
        scheduler.shutdown();
    }
}
