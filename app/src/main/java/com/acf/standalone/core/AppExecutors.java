package com.acf.standalone.core;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class AppExecutors {
    private static final ExecutorService IO_POOL = Executors.newFixedThreadPool(4);
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private AppExecutors() {}

    public static Future<?> io(Runnable task) {
        return IO_POOL.submit(() -> {
            try {
                task.run();
            } catch (Throwable t) {
                SafeLog.error("AppExecutors", "Unhandled background task error", t);
            }
        });
    }

    public static void main(Runnable task) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            task.run();
        } else {
            MAIN_HANDLER.post(task);
        }
    }

    public static void mainDelayed(Runnable task, long delayMs) {
        MAIN_HANDLER.postDelayed(task, delayMs);
    }

    public static void removeMain(Runnable task) {
        MAIN_HANDLER.removeCallbacks(task);
    }
}
