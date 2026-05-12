package dev.kasuma.bot.commands.music;

import dev.kasuma.bot.music.GuildMusicManager;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import javax.annotation.Nonnull;
import java.util.List;

public class QueueCommand extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(@Nonnull SlashCommandInteractionEvent event) {
        if (!event.getName().equals("queue")) return;

        long guildId = event.getGuild().getIdLong();
        GuildMusicManager manager = GuildMusicManager.get(guildId);
        List<GuildMusicManager.QueuedTrack> queue = manager.getQueue();

        event.replyEmbeds(MusicEmbeds.queue(queue, manager.getCurrent())).queue();
    }
}
