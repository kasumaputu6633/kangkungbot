package dev.kasuma.bot.commands.music;

import dev.kasuma.bot.music.GuildMusicManager;
import dev.kasuma.bot.music.TrackInfo;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import javax.annotation.Nonnull;

public class NowPlayingCommand extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(@Nonnull SlashCommandInteractionEvent event) {
        if (!event.getName().equals("nowplaying")) return;

        long guildId = event.getGuild().getIdLong();
        GuildMusicManager manager = GuildMusicManager.get(guildId);
        GuildMusicManager.QueuedTrack current = manager.getCurrent();

        if (current == null) {
            event.replyEmbeds(MusicEmbeds.error("Tidak ada lagu yang sedang diputar.")).setEphemeral(true).queue();
            return;
        }

        event.replyEmbeds(MusicEmbeds.nowPlaying(current.spotifyInfo(), manager.getQueue().size())).queue();
    }
}
