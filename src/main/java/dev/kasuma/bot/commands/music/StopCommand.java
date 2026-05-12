package dev.kasuma.bot.commands.music;

import dev.arbjerg.lavalink.client.LavalinkClient;
import dev.kasuma.bot.music.GuildMusicManager;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import javax.annotation.Nonnull;

public class StopCommand extends ListenerAdapter {

    private final LavalinkClient lavalink;

    public StopCommand(LavalinkClient lavalink) {
        this.lavalink = lavalink;
    }

    @Override
    public void onSlashCommandInteraction(@Nonnull SlashCommandInteractionEvent event) {
        if (!event.getName().equals("stop")) return;

        long guildId = event.getGuild().getIdLong();
        GuildMusicManager.get(guildId).clear();
        GuildMusicManager.remove(guildId);

        lavalink.getOrCreateLink(guildId)
                .updatePlayer(update -> update.setTrack(null).setPaused(false))
                .subscribe();

        event.getGuild().getJDA().getDirectAudioController().disconnect(event.getGuild());
        event.replyEmbeds(MusicEmbeds.stopped()).queue();
    }
}
