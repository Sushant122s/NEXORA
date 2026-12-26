package com.acf.standalone.media;

import android.content.Context;
import android.net.Uri;
import android.view.Surface;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.SeekParameters;

import java.io.File;
import java.util.List;

@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public final class ExoPreviewPlayer {
    private ExoPlayer player;
    private final Context ctx;
    private Runnable onEnded;
    private Runnable onPlayingChanged;

    public ExoPreviewPlayer(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    public void attachSurface(Surface surface) {
        ensurePlayer();
        player.setVideoSurface(surface);
    }

    public void setListeners(Runnable onEnded, Runnable onPlayingChanged) {
        this.onEnded = onEnded;
        this.onPlayingChanged = onPlayingChanged;
    }

    private void ensurePlayer() {
        if (player != null) return;
        player = new ExoPlayer.Builder(ctx).build();
        player.setSeekParameters(SeekParameters.EXACT);
        player.setRepeatMode(Player.REPEAT_MODE_OFF);
        player.addListener(new Player.Listener() {
            @Override public void onIsPlayingChanged(boolean isPlaying) {
                if (onPlayingChanged != null) onPlayingChanged.run();
            }
            @Override public void onPlaybackStateChanged(int state) {
                if (state == Player.STATE_ENDED && onEnded != null) onEnded.run();
            }
        });
    }

    public void loadTimelineClips(List<VideoTimelineController.TimelineClip> clips, long startGlobalMs, boolean autoPlay) {
        ensurePlayer();
        player.clearMediaItems();
        for (VideoTimelineController.TimelineClip c : clips) {
            if (c == null || c.sourceFile == null || !c.sourceFile.exists()) continue;
            MediaItem.Builder mb = new MediaItem.Builder().setUri(Uri.fromFile(c.sourceFile));
            MediaItem.ClippingConfiguration.Builder cb = new MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(Math.max(0L, c.trimStartMs));
            if (c.trimEndMs > c.trimStartMs) cb.setEndPositionMs(c.trimEndMs);
            mb.setClippingConfiguration(cb.build());
            player.addMediaItem(mb.build());
        }
        player.prepare();
        seekGlobalMs(clips, startGlobalMs);
        player.setPlayWhenReady(autoPlay);
    }

    public void seekGlobalMs(List<VideoTimelineController.TimelineClip> clips, long globalMs) {
        if (player == null || clips == null || clips.isEmpty()) return;
        long acc = 0L;
        for (int i = 0; i < clips.size(); i++) {
            long dur = Math.max(200L, clips.get(i).effectiveDurationMs());
            if (globalMs <= acc + dur || i == clips.size() - 1) {
                long rel = Math.max(0L, Math.min(dur, globalMs - acc));
                player.seekTo(i, rel);
                return;
            }
            acc += dur;
        }
    }

    public long getGlobalPositionMs(List<VideoTimelineController.TimelineClip> clips) {
        if (player == null || clips == null || clips.isEmpty()) return 0L;
        int idx = Math.max(0, Math.min(clips.size() - 1, player.getCurrentMediaItemIndex()));
        long acc = 0L;
        for (int i = 0; i < idx; i++) acc += Math.max(0L, clips.get(i).effectiveDurationMs());
        return acc + Math.max(0L, player.getCurrentPosition());
    }

    public boolean isPlaying() { return player != null && player.isPlaying(); }
    public void play() { if (player != null) player.play(); }
    public void pause() { if (player != null) player.pause(); }
    public void setVolume(float vol) { if (player != null) player.setVolume(Math.max(0f, Math.min(1f, vol))); }
    public void setSpeed(float speed) {
        if (player != null) player.setPlaybackParameters(new PlaybackParameters(Math.max(0.25f, Math.min(4f, speed))));
    }

    public void release() {
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
