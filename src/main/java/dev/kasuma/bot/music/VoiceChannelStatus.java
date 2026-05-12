package dev.kasuma.bot.music;

import net.dv8tion.jda.api.JDA;
import okhttp3.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nonnull;
import java.io.IOException;

public class VoiceChannelStatus {

    private static final Logger log = LoggerFactory.getLogger(VoiceChannelStatus.class);
    private static final MediaType JSON = MediaType.get("application/json");
    private static final OkHttpClient http = new OkHttpClient();

    public static void set(JDA jda, String channelId, String status) {
        String token = jda.getToken();
        String body = "{\"status\":\"" + (status != null ? status.replace("\"", "\\\"") : "") + "\"}";

        Request request = new Request.Builder()
                .url("https://discord.com/api/v10/channels/" + channelId + "/voice-status")
                .put(RequestBody.create(body, JSON))
                .header("Authorization", token)
                .header("Content-Type", "application/json")
                .build();

        http.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@Nonnull Call call, @Nonnull IOException e) {
                log.warn("Failed to set voice channel status: {}", e.getMessage());
            }

            @Override
            public void onResponse(@Nonnull Call call, @Nonnull Response response) {
                if (!response.isSuccessful()) {
                    log.warn("Voice channel status returned {}", response.code());
                }
                response.close();
            }
        });
    }

    public static void clear(JDA jda, String channelId) {
        set(jda, channelId, "");
    }
}
