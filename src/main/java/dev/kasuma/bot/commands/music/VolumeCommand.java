package dev.kasuma.bot.commands.music;

import dev.arbjerg.lavalink.client.LavalinkClient;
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

        int volume = event.getOption("level").getAsInt();
        if (volume < 0 || volume > 200) {
            event.replyEmbeds(MusicEmbeds.error("Volume harus antara 0 dan 200.")).setEphemeral(true).queue();
            return;
        }

        long guildId = event.getGuild().getIdLong();
        lavalink.getOrCreateLink(guildId)
                .updatePlayer(update -> update.setVolume(volume))
                .subscribe();

        event.replyEmbeds(MusicEmbeds.info("Volume diatur ke **" + volume + "%**")).queue();
    }
}
