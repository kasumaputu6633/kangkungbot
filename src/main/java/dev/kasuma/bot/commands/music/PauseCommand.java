package dev.kasuma.bot.commands.music;

import dev.arbjerg.lavalink.client.LavalinkClient;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import javax.annotation.Nonnull;

public class PauseCommand extends ListenerAdapter {

    private final LavalinkClient lavalink;

    public PauseCommand(LavalinkClient lavalink) {
        this.lavalink = lavalink;
    }

    @Override
    public void onSlashCommandInteraction(@Nonnull SlashCommandInteractionEvent event) {
        if (!event.getName().equals("pause") && !event.getName().equals("resume")) return;

        boolean pause = event.getName().equals("pause");
        long guildId = event.getGuild().getIdLong();

        lavalink.getOrCreateLink(guildId)
                .getPlayer()
                .flatMap(player -> player.setPaused(pause))
                .subscribe();

        event.replyEmbeds(pause ? MusicEmbeds.paused() : MusicEmbeds.resumed()).queue();
    }
}
