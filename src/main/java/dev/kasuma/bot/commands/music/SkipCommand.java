package dev.kasuma.bot.commands.music;

import dev.arbjerg.lavalink.client.LavalinkClient;
import dev.kasuma.bot.music.GuildMusicManager;
import dev.kasuma.bot.music.GuildMusicManager.QueuedTrack;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.List;

public class SkipCommand extends ListenerAdapter {

    private final LavalinkClient lavalink;

    public SkipCommand(LavalinkClient lavalink) {
        this.lavalink = lavalink;
    }

    @Override
    public void onSlashCommandInteraction(@Nonnull SlashCommandInteractionEvent event) {
        if (!event.getName().equals("skip")) return;

        long guildId = event.getGuild().getIdLong();
        GuildMusicManager manager = GuildMusicManager.get(guildId);
        QueuedTrack current = manager.getCurrent();

        if (current == null) {
            event.replyEmbeds(MusicEmbeds.error("Nothing is currently playing.")).setEphemeral(true).queue();
            return;
        }

        String skippedBy = event.getUser().getName();
        QueuedTrack next = manager.poll();

        if (next == null) {
            manager.clear();
            lavalink.getOrCreateLink(guildId)
                    .updatePlayer(update -> update.setTrack(null).setPaused(false))
                    .subscribe();
            event.replyEmbeds(
                    MusicEmbeds.skipped(current.spotifyInfo(), skippedBy),
                    MusicEmbeds.queueEnded()
            ).queue();
            return;
        }

        manager.setCurrent(next);
        lavalink.getOrCreateLink(guildId)
                .updatePlayer(update -> update.setTrack(next.lavalinkTrack()))
                .subscribe();

        // Show skipped + now playing next
        List<net.dv8tion.jda.api.entities.MessageEmbed> embeds = new ArrayList<>();
        embeds.add(MusicEmbeds.skipped(current.spotifyInfo(), skippedBy));
        embeds.add(MusicEmbeds.startedPlaying(next.spotifyInfo()));
        event.replyEmbeds(embeds).queue();
    }
}
