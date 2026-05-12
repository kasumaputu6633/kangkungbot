package dev.kasuma.bot.commands.music;

import dev.kasuma.bot.music.GuildMusicManager;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import javax.annotation.Nonnull;

public class LoopCommand extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(@Nonnull SlashCommandInteractionEvent event) {
        if (!event.getName().equals("loop")) return;

        long guildId = event.getGuild().getIdLong();
        GuildMusicManager manager = GuildMusicManager.get(guildId);

        if (manager.getCurrent() == null) {
            event.replyEmbeds(MusicEmbeds.error("Tidak ada lagu yang sedang diputar.")).setEphemeral(true).queue();
            return;
        }

        boolean newState = !manager.isLooping();
        manager.setLooping(newState);

        event.replyEmbeds(newState ? MusicEmbeds.loopEnabled() : MusicEmbeds.loopDisabled()).queue();
    }
}
