package dev.kasuma.bot.music;

import dev.kasuma.bot.db.QueueRepository;
import dev.arbjerg.lavalink.client.player.Track;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class GuildMusicManager {

    private final Deque<QueuedTrack> queue = new ArrayDeque<>();
    private QueuedTrack currentTrack;
    private boolean looping = false;
    private String voiceChannelId;
    private String textChannelId;

    private final long guildId;
    private static QueueRepository repository;

    public record QueuedTrack(Track lavalinkTrack, TrackInfo spotifyInfo) {}

    private GuildMusicManager(long guildId) {
        this.guildId = guildId;
    }

    public static void setRepository(QueueRepository repo) {
        repository = repo;
    }

    private void persist() {
        if (repository == null) return;
        List<TrackInfo> queueInfos = new ArrayList<>();
        for (QueuedTrack t : queue) queueInfos.add(t.spotifyInfo());
        TrackInfo current = currentTrack != null ? currentTrack.spotifyInfo() : null;
        repository.saveQueue(guildId, current, 0, voiceChannelId, queueInfos);
    }

    public synchronized void enqueue(QueuedTrack track) {
        queue.addLast(track);
        persist();
    }

    public synchronized QueuedTrack poll() {
        if (looping && currentTrack != null) return currentTrack;
        currentTrack = queue.pollFirst();
        persist();
        return currentTrack;
    }

    public synchronized QueuedTrack getCurrent() {
        return currentTrack;
    }

    public synchronized void setCurrent(QueuedTrack track) {
        currentTrack = track;
        persist();
    }

    public synchronized List<QueuedTrack> getQueue() {
        return new ArrayList<>(queue);
    }

    public synchronized boolean isEmpty() {
        return queue.isEmpty();
    }

    public synchronized void clear() {
        queue.clear();
        currentTrack = null;
        if (repository != null) repository.clearQueue(guildId);
    }

    public synchronized void skip() {
        currentTrack = queue.pollFirst();
        persist();
    }

    public synchronized boolean isLooping() {
        return looping;
    }

    public synchronized void setLooping(boolean looping) {
        this.looping = looping;
    }

    public String getVoiceChannelId() {
        return voiceChannelId;
    }

    public void setVoiceChannelId(String voiceChannelId) {
        this.voiceChannelId = voiceChannelId;
        persist();
    }

    public String getTextChannelId() {
        return textChannelId;
    }

    public void setTextChannelId(String textChannelId) {
        this.textChannelId = textChannelId;
    }

    public synchronized void shuffle() {
        List<QueuedTrack> list = new ArrayList<>(queue);
        Collections.shuffle(list);
        queue.clear();
        queue.addAll(list);
        persist();
    }

    private static final Map<Long, GuildMusicManager> instances = new ConcurrentHashMap<>();

    public static GuildMusicManager get(long guildId) {
        return instances.computeIfAbsent(guildId, GuildMusicManager::new);
    }

    public static void remove(long guildId) {
        instances.remove(guildId);
    }

    public static Map<Long, GuildMusicManager> getAll() {
        return Collections.unmodifiableMap(instances);
    }
}
