package dev.kasuma.bot.spotify;

import se.michaelthelin.spotify.SpotifyApi;
import se.michaelthelin.spotify.model_objects.credentials.ClientCredentials;
import se.michaelthelin.spotify.model_objects.specification.Track;
import se.michaelthelin.spotify.model_objects.specification.Paging;
import se.michaelthelin.spotify.requests.authorization.client_credentials.ClientCredentialsRequest;
import se.michaelthelin.spotify.requests.data.search.simplified.SearchTracksRequest;
import se.michaelthelin.spotify.requests.data.tracks.GetTrackRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class SpotifyService {

    private static final Logger log = LoggerFactory.getLogger(SpotifyService.class);
    private final SpotifyApi spotifyApi;
    private final ScheduledExecutorService tokenRefresher = Executors.newSingleThreadScheduledExecutor();

    public SpotifyService(String clientId, String clientSecret) {
        this.spotifyApi = new SpotifyApi.Builder()
                .setClientId(clientId)
                .setClientSecret(clientSecret)
                .build();

        refreshToken();
        // Spotify client credentials expire after 1 hour, refresh every 50 minutes
        tokenRefresher.scheduleAtFixedRate(this::refreshToken, 50, 50, TimeUnit.MINUTES);
    }

    private void refreshToken() {
        try {
            ClientCredentialsRequest request = spotifyApi.clientCredentials().build();
            ClientCredentials credentials = request.execute();
            spotifyApi.setAccessToken(credentials.getAccessToken());
            log.info("Spotify token refreshed successfully.");
        } catch (Exception e) {
            // Log tapi jangan throw — kalau throw, scheduled task mati selamanya
            log.error("Failed to refresh Spotify token, will retry next cycle: {}", e.getMessage());
        }
    }

    public Track searchTrack(String query) {
        try {
            SearchTracksRequest request = spotifyApi.searchTracks(query)
                    .limit(1)
                    .build();
            Paging<Track> result = request.execute();
            if (result.getItems().length == 0) return null;
            return result.getItems()[0];
        } catch (Exception e) {
            log.warn("Spotify search failed for '{}': {}", query, e.getMessage());
            return null;
        }
    }

    public Track getTrack(String trackId) {
        try {
            GetTrackRequest request = spotifyApi.getTrack(trackId).build();
            return request.execute();
        } catch (Exception e) {
            log.warn("Failed to get Spotify track '{}': {}", trackId, e.getMessage());
            return null;
        }
    }

    public String buildSearchQuery(Track track) {
        String artist = track.getArtists()[0].getName();
        String title = track.getName();
        // Exclude MV/music video results, prefer official audio or lyric video
        return artist + " " + title + " official audio";
    }

    public void shutdown() {
        tokenRefresher.shutdown();
    }
}
