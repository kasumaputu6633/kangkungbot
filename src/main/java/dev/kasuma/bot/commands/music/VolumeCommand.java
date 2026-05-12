package dev.kasuma.bot.commands.music;

import dev.arbjerg.lavalink.client.LavalinkClient;
import dev.kasuma.bot.music.GuildMusicManager;
import net.dv8tion.jda.api.entities.GuildVoiceState;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import javax.annotation.Nonnull;

public class VolumeCommand extends ListenerAdapter {

    private final LavalinkClient lavalink;

    public VolumeCommand(LavalinkClient lavalink) {
        this.lavalink = lavalink;
    }

    @Override
    public void onSlashCommandInteraction(@Nonnull SlashCommandInteractionEvent event) {
        if (!event.getName().equals("volume")) return;

        long guildId = event.getGuild().getIdLong();
        GuildMusicManager manager = GuildMusicManager.get(guildId);

        if (manager.getCurrent() == null) {
            event.replyEmbeds(MusicEmbeds.error("Nothing is currently playing.")).setEphemeral(true).queue();
            return;
        }

        int volume = event.getOption("level").getAsInt();
        if (volume < 0 || volume > 200) {
            event.replyEmbeds(MusicEmbeds.error("Volume must be between 0 and 200.")).setEphemeral(true).queue();
            return;
        }

        lavalink.getOrCreateLink(guildId)
                .updatePlayer(update -> update.setVolume(volume))
                .subscribe();

        event.replyEmbeds(MusicEmbeds.info("Volume set to **" + volume + "%**")).queue();
    }
}
