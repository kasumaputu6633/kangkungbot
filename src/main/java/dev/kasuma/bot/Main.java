package dev.kasuma.bot;

import dev.kasuma.bot.commands.PingCommand;
import dev.kasuma.bot.commands.music.*;
import dev.kasuma.bot.db.Database;
import dev.kasuma.bot.db.QueueRepository;
import dev.kasuma.bot.music.GuildMusicManager;
import dev.kasuma.bot.music.InactivityHandler;
import dev.kasuma.bot.music.LavaPlayerManager;
import dev.kasuma.bot.spotify.SpotifyService;
import dev.arbjerg.lavalink.libraries.jda.JDAVoiceUpdateListener;
import io.github.cdimascio.dotenv.Dotenv;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.requests.GatewayIntent;
import net.dv8tion.jda.api.utils.cache.CacheFlag;

public class Main {

    public static void main(String[] args) throws InterruptedException {
        Dotenv dotenv = Dotenv.load();

        String token = dotenv.get("DISCORD_TOKEN");
        String spotifyClientId = dotenv.get("SPOTIFY_CLIENT_ID");
        String spotifyClientSecret = dotenv.get("SPOTIFY_CLIENT_SECRET");
        String lavalinkHost = dotenv.get("LAVALINK_HOST");
        int lavalinkPort = Integer.parseInt(dotenv.get("LAVALINK_PORT"));
        String lavalinkPassword = dotenv.get("LAVALINK_PASSWORD");

        Database database = new Database();
        QueueRepository queueRepository = new QueueRepository(database);

        GuildMusicManager.setRepository(queueRepository);

        SpotifyService spotify = new SpotifyService(spotifyClientId, spotifyClientSecret);
        LavaPlayerManager lavaManager = new LavaPlayerManager(token, lavalinkHost, lavalinkPort, lavalinkPassword);
        lavaManager.setRepository(queueRepository);

        InactivityHandler inactivityHandler = new InactivityHandler(lavaManager.getClient());
        lavaManager.setInactivityHandler(inactivityHandler);

        JDA jda = JDABuilder.createDefault(token)
                .enableIntents(GatewayIntent.GUILD_VOICE_STATES, GatewayIntent.GUILD_MESSAGES, GatewayIntent.MESSAGE_CONTENT)
                .enableCache(CacheFlag.VOICE_STATE)
                .setVoiceDispatchInterceptor(new JDAVoiceUpdateListener(lavaManager.getClient()))
                .addEventListeners(
                        new PingCommand(),
                        new PlayCommand(spotify, lavaManager.getClient()),
                        new SkipCommand(lavaManager.getClient()),
                        new StopCommand(lavaManager.getClient()),
                        new PauseCommand(lavaManager.getClient()),
                        new VolumeCommand(lavaManager.getClient()),
                        new LoopCommand(),
                        new ShuffleCommand(),
                        new QueueCommand(),
                        new NowPlayingCommand(),
                        inactivityHandler
                )
                .build()
                .awaitReady();

        lavaManager.setJda(jda);

        jda.updateCommands()
                .addCommands(
                        Commands.slash("ping", "Replies with Pong!"),
                        Commands.slash("play", "Putar lagu dari Spotify")
                                .addOption(OptionType.STRING, "query", "Nama lagu atau Spotify URL", true),
                        Commands.slash("skip", "Skip lagu yang sedang diputar"),
                        Commands.slash("stop", "Hentikan musik dan keluar dari voice channel"),
                        Commands.slash("pause", "Jeda musik"),
                        Commands.slash("resume", "Lanjutkan musik"),
                        Commands.slash("volume", "Atur volume musik")
                                .addOption(OptionType.INTEGER, "level", "Volume 0-200", true),
                        Commands.slash("loop", "Toggle loop lagu yang sedang diputar"),
                        Commands.slash("shuffle", "Acak urutan queue"),
                        Commands.slash("queue", "Lihat antrian lagu"),
                        Commands.slash("nowplaying", "Lihat lagu yang sedang diputar")
                )
                .queue(
                        cmds -> System.out.println("Registered " + cmds.size() + " slash commands."),
                        err -> System.err.println("Failed to register slash commands: " + err.getMessage())
                );

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            database.close();
            lavaManager.shutdown();
        }));

        System.out.println("Bot is ready! Logged in as " + jda.getSelfUser().getAsTag());
    }
}
