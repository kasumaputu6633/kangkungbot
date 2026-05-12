package dev.kasuma.bot.commands.music;

import dev.kasuma.bot.music.GuildMusicManager;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import javax.annotation.Nonnull;

public class ShuffleCommand extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(@Nonnull SlashCommandInteractionEvent event) {
        if (!event.getName().equals("shuffle")) return;

        long guildId = event.getGuild().getIdLong();
        GuildMusicManager manager = GuildMusicManager.get(guildId);

        if (manager.isEmpty()) {
            event.replyEmbeds(MusicEmbeds.error("Queue kosong, tidak ada yang bisa di-shuffle.")).setEphemeral(true).queue();
            return;
        }

        manager.shuffle();
        event.replyEmbeds(MusicEmbeds.shuffled()).queue();
    }
}
