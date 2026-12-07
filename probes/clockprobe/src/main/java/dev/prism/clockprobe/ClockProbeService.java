package dev.prism.clockprobe;

/** Permission-gate probe, NOT a functional clock provider. No UI or background work. */
public final class ClockProbeService extends android.app.Service {
    @Override public android.os.IBinder onBind(android.content.Intent intent) { return null; }
}
