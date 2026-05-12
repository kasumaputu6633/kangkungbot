package dev.kasuma.bot.commands;

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import javax.annotation.Nonnull;

public class PingCommand extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(@Nonnull SlashCommandInteractionEvent event) {
        if (!event.getName().equals("ping")) return;

        long latency = event.getJDA().getGatewayPing();
        event.reply("Pong! `" + latency + "ms`").queue();
    }
}
