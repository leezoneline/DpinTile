package com.iris.dpintile;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.io.File;
import java.util.WeakHashMap;
import java.util.concurrent.TimeUnit;

final class Shell {
    interface Listener { void finished(boolean ok); }
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    // Listener registration and completion are serialized on the main thread.
    private static final WeakHashMap<Listener, Boolean> listeners = new WeakHashMap<>();
    private static boolean running;

    static void detach(Listener listener) { listeners.remove(listener); }

    static boolean join(Listener listener) {
        if (running) listeners.put(listener, true);
        return running;
    }

    static void start(Listener listener) {
        if (join(listener)) return;
        running = true;
        listeners.put(listener, true);
        new Thread(() -> {
            boolean ok = execute();
            MAIN.post(() -> {
                running = false;
                Listener[] targets = listeners.keySet().toArray(new Listener[0]);
                listeners.clear();
                for (Listener target : targets) target.finished(ok);
            });
        }, "dpin-trigger").start();
    }

    private static boolean execute() {
        Process p = null;
        try {
            File sink = new File("/dev/null");
            String script = DpinTileService.TRIGGER.replace("'", "'\"'\"'");
            String command = "exec /system/bin/timeout -s KILL 55 /system/bin/sh -c '" + script + "'";
            p = new ProcessBuilder("su", "-c", command).redirectInput(sink)
                    .redirectErrorStream(true).redirectOutput(sink).start();
            if (!p.waitFor(65, TimeUnit.SECONDS)) {
                Log.w(DpinTileService.TAG, "su timeout");
                return false;
            }
            Log.i(DpinTileService.TAG, "trigger rc=" + p.exitValue());
            return p.exitValue() == 0;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            Log.w(DpinTileService.TAG, "trigger failed", e);
            return false;
        } finally {
            if (p != null && p.isAlive()) p.destroyForcibly();
        }
    }
}
