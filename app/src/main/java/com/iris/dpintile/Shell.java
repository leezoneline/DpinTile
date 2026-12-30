package com.iris.dpintile;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import java.util.WeakHashMap;
import java.util.concurrent.TimeUnit;

final class Shell {
    interface Listener { void finished(int result); }
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    // Listener registration and completion are serialized on the main thread.
    private static final WeakHashMap<Listener, Boolean> listeners = new WeakHashMap<>();
    private static boolean running;

    static void detach(Listener listener) { listeners.remove(listener); }

    static boolean join(Listener listener) {
        if (running) listeners.put(listener, true);
        return running;
    }

    static void start(Context context, Listener listener) {
        run(context, listener, false);
    }

    static void recover(Context context, Listener listener) {
        run(context, listener, true);
    }

    private static void run(Context context, Listener listener, boolean recovery) {
        Context app = context.getApplicationContext();
        if (join(listener)) return;
        running = true;
        listeners.put(listener, true);
        new Thread(() -> {
            int result = execute(app, recovery);
            MAIN.post(() -> {
                running = false;
                Listener[] targets = listeners.keySet().toArray(new Listener[0]);
                listeners.clear();
                for (Listener target : targets) target.finished(result);
            });
        }, "dpin-trigger").start();
    }

    private static String script(Context app, int resource) throws IOException {
        try (InputStream in = app.getResources().openRawResource(resource);
             Scanner scanner = new Scanner(in, StandardCharsets.UTF_8.name())) {
            String source = scanner.useDelimiter("\\A").next().replace("\r", "");
            return "'" + source.replace("'", "'\"'\"'") + "'";
        }
    }

    private static int execute(Context app, boolean recovery) {
        Process p = null;
        try {
            File sink = new File("/dev/null");
            String command = "exec /system/bin/timeout -s KILL 65 /system/bin/sh -c "
                    + (recovery ? script(app, R.raw.recover)
                                : script(app, R.raw.trigger) + " dpin " + script(app, R.raw.watch));
            p = new ProcessBuilder("su", "-c", command).redirectInput(sink)
                    .redirectErrorStream(true).redirectOutput(sink).start();
            if (!p.waitFor(75, TimeUnit.SECONDS)) {
                Log.w(DpinTileService.TAG, "su timeout");
                return R.string.main_fail;
            }
            Log.i(DpinTileService.TAG, "trigger rc=" + p.exitValue());
            if (recovery) return p.exitValue() == 0 ? R.string.restarting : R.string.recovery_failed;
            if (p.exitValue() == 7) return R.string.no_frames;
            return p.exitValue() == 0 ? R.string.main_ok : R.string.main_fail;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return R.string.main_fail;
        } catch (Exception e) {
            Log.w(DpinTileService.TAG, "trigger failed", e);
            return R.string.main_fail;
        } finally {
            if (p != null && p.isAlive()) p.destroyForcibly();
        }
    }
}
