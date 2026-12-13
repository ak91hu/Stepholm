package codeworld.android;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import codeworld.audio.music.MixPlan;
import codeworld.audio.music.MusicData;
import codeworld.audio.music.MusicDirector;
import codeworld.gdx.audio.AndroidMixer;
import codeworld.gdx.audio.AutomationEvent;
import codeworld.gdx.audio.MusicEngine;
import codeworld.gdx.audio.PlanEvaluator;
import com.badlogic.gdx.Gdx;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;

/**
 * Android music engine (spec 8A.6): five OGG stems streamed through per-stem
 * {@code MediaExtractor} + {@code MediaCodec} decoders on a single mixer thread into one
 * {@code AudioTrack} (stream mode, 48 kHz stereo 16 bit). Every sample's gains come from
 * the director's plan evaluated with {@link PlanEvaluator} — the same maths the JVM
 * tests pin down in {@code AndroidMixerTest}.
 *
 * <p>Looping follows the manifest ({@code mus_rail_L*} and the single beds are rendered
 * exactly {@code loopSamples} long, so the loop is {@code [0, loopSamples)}). Short
 * stinger sounds ({@code stg_rail_*}) play through libGDX {@code Sound}; a missing
 * stinger degrades to the music-bus duck alone, never to a failure. The master limiter
 * caps at −1 dBTP (spec 8A.2); at most 5 layer voices plus stinger sounds stay far below
 * the 12-voice budget.
 *
 * <p>Decoder buffers: two 8192-frame stereo ring buffers per stem (see
 * {@link AndroidMixer#decoderBytesTotal()}, 640 KiB in total, below the 4 MiB budget).
 * Lifecycle: {@link #pause()}/{@link #resume()} stop and restart the track; audio-focus
 * loss ducks the whole mix by {@link AndroidMixer#FOCUS_LOSS_DB} until focus returns.
 */
public final class AudioTrackMusicEngine implements MusicEngine {

    private static final int CHUNK_FRAMES = 2048;

    private final Context context;
    private final MusicData data;
    private final AudioManager audioManager;

    private final Object lock = new Object();
    private MusicDirector director;
    private String themeKey = "";
    private long themeStart;
    private final double[] initialGains = new double[MusicData.LAYERS];
    private int cuesApplied;
    private volatile long clock;
    private volatile float musicVolume = 1f;
    private volatile float focusGain = 1f;
    private volatile boolean open;
    private volatile boolean paused;
    private volatile boolean released;

    private AudioTrack track;
    private Thread mixer;
    private final StemDecoder[] stems = new StemDecoder[MusicData.LAYERS];
    /** Cached short stinger sounds (spec 8A.6: shorts play through libGDX Sound). */
    private final java.util.Map<String, com.badlogic.gdx.audio.Sound> stingers = new java.util.HashMap<>();
    private AudioFocusRequest focusRequest;
    private final AudioManager.OnAudioFocusChangeListener focusListener = this::onFocusChange;

    public AudioTrackMusicEngine(Context context, MusicData data) {
        this.context = context.getApplicationContext();
        this.data = data;
        this.audioManager = (AudioManager) this.context.getSystemService(Context.AUDIO_SERVICE);
    }

    @Override
    public void startMenu(int worldState) {
        start("menu", null, worldState, "FREE");
    }

    @Override
    public void startSector(int sector, int worldState, String profileId) {
        start("sector:" + sector, sector, worldState, profileId);
    }

    private void start(String key, Integer sector, int worldState, String profileId) {
        synchronized (lock) {
            if (key.equals(themeKey) && director != null) {
                director.setProfile(profileId, clock);
                director.setWorldState(worldState, clock);
                return;
            }
            themeKey = key;
            themeStart = clock;
            cuesApplied = 0;
            director = sector == null ? new MusicDirector(data, data.menuTheme(), worldState, profileId)
                    : new MusicDirector(data, sector, worldState, profileId);
            for (int l = 0; l < MusicData.LAYERS; l++) {
                initialGains[l] = director.gain(l);
            }
            openStemsLocked();
            requestFocus();
            ensureMixer();
            ensureTrack();
        }
    }

    @Override
    public void setProfile(String profileId) {
        synchronized (lock) {
            if (director != null) {
                director.setProfile(profileId, clock);
            }
        }
    }

    @Override
    public void setWorldState(int worldState) {
        synchronized (lock) {
            if (director != null) {
                director.setWorldState(worldState, clock);
            }
        }
    }

    @Override
    public void setBetweenTasks(boolean between) {
        synchronized (lock) {
            if (director != null) {
                director.setBetweenTasks(between, clock);
            }
        }
    }

    @Override
    public void decisionOpened() {
        synchronized (lock) {
            if (director != null) {
                director.decisionOpened(clock);
            }
        }
    }

    @Override
    public void decisionClosed() {
        synchronized (lock) {
            if (director != null) {
                director.decisionClosed(clock);
            }
        }
    }

    @Override
    public void playStinger(String id) {
        synchronized (lock) {
            if (director != null) {
                director.stinger(id, clock);
            }
        }
    }

    @Override
    public void setMusicVolume(float volume) {
        musicVolume = Math.max(0f, Math.min(1f, volume));
    }

    @Override
    public void pause() {
        paused = true;
        AudioTrack t = track;
        if (t != null) {
            try {
                t.pause();
            } catch (IllegalStateException ignored) {
                // Best effort; the mixer thread already stopped feeding.
            }
        }
    }

    @Override
    public void resume() {
        AudioTrack t = track;
        if (t != null) {
            try {
                t.play();
            } catch (IllegalStateException ignored) {
                // Best effort; the mixer thread keeps running.
            }
        }
        paused = false;
    }

    @Override
    public void update(float deltaSeconds) {
        // The mixer thread owns the clock on Android; nothing to pump per frame.
    }

    @Override
    public long sampleNow() {
        return clock;
    }

    @Override
    public boolean isRunning() {
        return track != null && open && !released;
    }

    @Override
    public void dispose() {
        released = true;
        open = false;
        abandonFocus();
        Thread m = mixer;
        mixer = null;
        if (m != null) {
            try {
                m.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        synchronized (lock) {
            closeStemsLocked();
            for (com.badlogic.gdx.audio.Sound s : stingers.values()) {
                try {
                    s.dispose();
                } catch (RuntimeException ignored) {
                    // Best effort.
                }
            }
            stingers.clear();
        }
        AudioTrack t = track;
        track = null;
        if (t != null) {
            try {
                t.stop();
            } catch (IllegalStateException ignored) {
                // Already stopped.
            }
            t.release();
        }
    }

    /** Asset id of the layer stem for the current theme (5 stems on sector 1, one bed elsewhere). */
    private String stemIdLocked(int layer) {
        if (themeKey.startsWith("sector:1")) {
            return "mus_rail_L" + layer;
        }
        if (layer != 0) {
            return null;
        }
        if (themeKey.equals("menu")) {
            return "mus_menu";
        }
        try {
            int sector = Integer.parseInt(themeKey.substring("sector:".length()));
            return "mus_theme_s" + sector;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void openStemsLocked() {
        closeStemsLocked();
        for (int l = 0; l < MusicData.LAYERS; l++) {
            String id = stemIdLocked(l);
            if (id == null) {
                continue;
            }
            try {
                stems[l] = new StemDecoder(context, "audio/android/" + id + ".ogg");
            } catch (IOException | IllegalStateException e) {
                stems[l] = null;
                log("Music", "stem " + id + " unavailable (" + e.getMessage() + "); layer silent.");
            }
        }
    }

    private void closeStemsLocked() {
        for (int l = 0; l < MusicData.LAYERS; l++) {
            if (stems[l] != null) {
                stems[l].release();
                stems[l] = null;
            }
        }
    }

    private void ensureTrack() {
        if (track != null || released) {
            return;
        }
        int minBytes = AudioTrack.getMinBufferSize(AndroidMixer.SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
        int bufBytes = Math.max(minBytes, CHUNK_FRAMES * 2 * 2 * 2);
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
        AudioFormat fmt = new AudioFormat.Builder()
                .setSampleRate(AndroidMixer.SAMPLE_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .build();
        track = new AudioTrack(attrs, fmt, bufBytes, AudioTrack.MODE_STREAM,
                audioManager != null ? audioManager.generateAudioSessionId()
                        : AudioManager.AUDIO_SESSION_ID_GENERATE);
        try {
            track.play();
        } catch (IllegalStateException e) {
            log("Music", "AudioTrack unavailable; music is silent.");
            track.release();
            track = null;
        }
    }

    private void ensureMixer() {
        if (mixer != null || released) {
            return;
        }
        open = true;
        mixer = new Thread(this::loop, "music-mixer");
        mixer.setDaemon(true);
        mixer.start();
    }

    private void loop() {
        float[] chunk = new float[CHUNK_FRAMES * 2];
        short[] pcm = new short[CHUNK_FRAMES * 2];
        ByteBuffer bytes = ByteBuffer.allocateDirect(CHUNK_FRAMES * 2 * 2).order(ByteOrder.LITTLE_ENDIAN);
        while (open && !released) {
            if (paused || track == null) {
                try {
                    Thread.sleep(30);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                continue;
            }
            render(chunk, CHUNK_FRAMES);
            for (int i = 0; i < chunk.length; i++) {
                pcm[i] = (short) Math.round(chunk[i] * 32767);
            }
            bytes.clear();
            bytes.asShortBuffer().put(pcm);
            try {
                track.write(bytes, CHUNK_FRAMES * 2 * 2, AudioTrack.WRITE_BLOCKING);
            } catch (IllegalStateException e) {
                log("Music", "mixer stopped: " + e.getMessage());
                return;
            }
        }
    }

    /** Renders frames of the current theme through the shared mixer maths and advances the clock. */
    void render(float[] out, int frames) {
        MusicDirector dir;
        long start;
        double[] initials = new double[MusicData.LAYERS];
        StemDecoder[] decoders = new StemDecoder[MusicData.LAYERS];
        long theme;
        float vol;
        float focus;
        List<AutomationEvent> events;
        List<MixPlan.Cue> cues;
        long loopLength;
        synchronized (lock) {
            dir = director;
            start = clock;
            clock += frames;
            theme = themeStart;
            System.arraycopy(initialGains, 0, initials, 0, initials.length);
            System.arraycopy(stems, 0, decoders, 0, decoders.length);
            vol = musicVolume;
            focus = focusGain;
            if (dir == null) {
                events = List.of();
                cues = List.of();
                loopLength = 1;
            } else {
                events = PlanEvaluator.events(dir.plan());
                cues = dir.plan().cues();
                loopLength = dir.loopSamples();
            }
        }
        if (dir == null || paused) {
            for (int i = 0; i < frames * 2; i++) {
                out[i] = 0;
            }
            return;
        }
        float[][][] layers = new float[MusicData.LAYERS][][];
        for (int l = 0; l < MusicData.LAYERS; l++) {
            layers[l] = decoders[l] == null ? null : decoders[l].window(start, frames, theme, (int) loopLength);
        }
        AndroidMixer.mix(out, frames, start, theme, 0, (int) loopLength, layers, events, initials, vol, focus);
        playDueCues(cues, start, vol * focus);
    }

    /**
     * Plays due stinger cues through libGDX Sound (spec 8A.6); the music-bus duck under
     * them still comes from the plan evaluated above. Missing files degrade to the duck
     * alone, never to a failure. The wrong-answer case never reaches this engine: the
     * screens only forward correct-answer stingers.
     */
    private void playDueCues(List<MixPlan.Cue> cues, long sample, float volume) {
        synchronized (lock) {
            while (cuesApplied < cues.size()) {
                MixPlan.Cue cue = cues.get(cuesApplied);
                if (cue.start() > sample) {
                    break;
                }
                cuesApplied++;
                try {
                    com.badlogic.gdx.audio.Sound s = stingers.get(cue.id());
                    if (s == null && Gdx.audio != null) {
                        s = Gdx.audio.newSound(
                                Gdx.files.internal("audio/android/stg_rail_" + cue.id() + ".ogg"));
                        stingers.put(cue.id(), s);
                    }
                    if (s != null) {
                        s.play(Math.max(0f, Math.min(1f, volume)));
                    }
                } catch (Exception e) {
                    log("Music", "stinger " + cue.id() + " unavailable; bus duck only.");
                }
            }
        }
    }

    private void onFocusChange(int change) {
        if (change == AudioManager.AUDIOFOCUS_GAIN) {
            focusGain = 1f;
        } else if (change == AudioManager.AUDIOFOCUS_LOSS
                || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
            focusGain = AndroidMixer.amp(AndroidMixer.FOCUS_LOSS_DB);
        }
    }

    private void requestFocus() {
        if (audioManager == null) {
            return;
        }
        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build();
            focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setOnAudioFocusChangeListener(focusListener)
                    .build();
            audioManager.requestAudioFocus(focusRequest);
        } catch (RuntimeException e) {
            focusRequest = null;
        }
    }

    private void abandonFocus() {
        if (audioManager != null && focusRequest != null) {
            try {
                audioManager.abandonAudioFocusRequest(focusRequest);
            } catch (RuntimeException ignored) {
                // Best effort.
            }
            focusRequest = null;
        }
    }

    private static void log(String tag, String msg) {
        try {
            if (Gdx.app != null) {
                Gdx.app.log(tag, msg);
            } else {
                android.util.Log.i(tag, msg);
            }
        } catch (RuntimeException ignored) {
            // Logging is best-effort.
        }
    }

    /**
     * Streaming OGG decoder for one stem: a {@code MediaExtractor} + {@code MediaCodec}
     * pair decoded forward on the mixer thread into two alternating 8192-frame stereo
     * ring buffers (the frame counts behind {@link AndroidMixer#decoderBytesTotal()}).
     */
    static final class StemDecoder {
        private final MediaExtractor extractor = new MediaExtractor();
        private final MediaCodec codec;
        private final float[][] ringA = new float[2][AndroidMixer.DECODER_FRAMES];
        private final float[][] ringB = new float[2][AndroidMixer.DECODER_FRAMES];
        private boolean useA;
        private long ringStart = -1;
        private int ringFrames;
        private boolean eos;

        StemDecoder(Context context, String assetPath) throws IOException {
            AssetFileDescriptor afd = context.getAssets().openFd(assetPath);
            extractor.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    extractor.selectTrack(i);
                    format = f;
                    break;
                }
            }
            if (format == null) {
                throw new IOException("no audio track in " + assetPath);
            }
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            codec.configure(format, null, null, 0);
            codec.start();
        }

        /**
         * Decoded stereo window covering {@code [start, start + frames)} of the engine
         * clock, mapped into the stem loop; returns null while the decoder is catching up.
         */
        synchronized float[][] window(long start, int frames, long themeStart, int loopLength) {
            long pos = Math.floorMod(start - themeStart, (long) loopLength);
            if (ringStart < 0 || pos < ringStart || pos + frames > ringStart + ringFrames) {
                refill(pos, Math.max(frames, AndroidMixer.DECODER_FRAMES));
            }
            if (ringStart < 0 || pos < ringStart || pos + frames > ringStart + ringFrames) {
                return null;
            }
            int off = (int) (pos - ringStart);
            float[][] ring = useA ? ringA : ringB;
            float[][] out = new float[2][frames];
            System.arraycopy(ring[0], off, out[0], 0, frames);
            System.arraycopy(ring[1], off, out[1], 0, frames);
            return out;
        }

        private void refill(long pos, int want) {
            try {
                extractor.seekTo(pos * 1_000_000L / AndroidMixer.SAMPLE_RATE,
                        MediaExtractor.SEEK_TO_CLOSEST_SYNC);
                codec.flush();
                eos = false;
                useA = !useA;
                float[][] ring = useA ? ringA : ringB;
                int filled = 0;
                MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
                int guard = 0;
                while (filled < want && guard++ < 200) {
                    int in = codec.dequeueInputBuffer(10_000);
                    if (in >= 0 && !eos) {
                        ByteBuffer ib = codec.getInputBuffer(in);
                        int chunk = extractor.readSampleData(ib, 0);
                        if (chunk < 0) {
                            codec.queueInputBuffer(in, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            eos = true;
                        } else {
                            codec.queueInputBuffer(in, 0, chunk, extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                    }
                    int out = codec.dequeueOutputBuffer(info, 10_000);
                    if (out >= 0) {
                        ByteBuffer ob = codec.getOutputBuffer(out);
                        int samples = info.size / 4;
                        ob.order(ByteOrder.LITTLE_ENDIAN);
                        for (int i = 0; i < samples && filled < want; i += 2) {
                            ring[0][filled] = ob.getShort() / 32768f;
                            ring[1][filled] = ob.getShort() / 32768f;
                            filled++;
                        }
                        codec.releaseOutputBuffer(out, false);
                        if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            break;
                        }
                    }
                }
                ringStart = pos;
                ringFrames = filled;
            } catch (IllegalStateException e) {
                ringStart = -1;
                ringFrames = 0;
            }
        }

        void release() {
            try {
                codec.stop();
            } catch (IllegalStateException ignored) {
                // Already stopped.
            }
            codec.release();
            extractor.release();
        }
    }
}
