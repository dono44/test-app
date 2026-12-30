package com.darkominer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;

public class MinerService extends Service {
    public static final String ACTION_START = "com.darkominer.START";
    public static final String ACTION_STOP = "com.darkominer.STOP";

    private static final String TAG = "DARKO_MINER";
    private static final String CHANNEL_ID = "darko_miner";
    private static final String POOL = "rx.unmineable.com:3333";
    private static final String WALLET =
            "DOT:15E2NE7qjJsufnEfU6nGcqn1xWQDnh3FWXBqzPYkEwDMj76h.tel";

    private Process miner;
    private PowerManager.WakeLock wakeLock;

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "DARKO MINER", NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();

        if (ACTION_STOP.equals(action)) {
            stopMiner();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }

        startForeground(44, new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("DARKO MINER")
                .setContentText("Démarrage du moteur XMRig")
                .setSmallIcon(android.R.drawable.stat_sys_upload)
                .setOngoing(true)
                .build());
        startMiner();
        return START_NOT_STICKY;
    }

    private synchronized void startMiner() {
        if (miner != null && miner.isAlive()) return;

        try {
            // Le binaire est empaqueté dans jniLibs/arm64-v8a et extrait par Android.
            File binary = new File(getApplicationInfo().nativeLibraryDir, "libxmrig.so");
            if (!binary.isFile() || !binary.canExecute()) {
                throw new IllegalStateException(
                        "Moteur XMRig ARM64 absent ou non exécutable : " + binary);
            }

            PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
            wakeLock = power.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK, "DARKO:Miner");
            wakeLock.acquire();

            miner = new ProcessBuilder(
                    binary.getAbsolutePath(),
                    "-o", POOL,
                    "-a", "rx",
                    "-k",
                    "-u", WALLET,
                    "-p", "x",
                    "--threads=2")
                    .redirectErrorStream(true)
                    .start();

            final Process runningProcess = miner;
            Thread reader = new Thread(() -> {
                try (BufferedReader input = new BufferedReader(
                        new InputStreamReader(runningProcess.getInputStream()))) {
                    String line;
                    while ((line = input.readLine()) != null) {
                        Log.i(TAG, line);
                    }
                } catch (Exception error) {
                    Log.e(TAG, "Erreur de lecture de la sortie XMRig", error);
                }
            }, "darko-xmrig-output");
            reader.start();

            Log.i(TAG, "Processus XMRig lancé. Vérifier la connexion et les shares dans Logcat.");
        } catch (Exception error) {
            Log.e(TAG, "Impossible de démarrer XMRig", error);
            stopMiner();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }
    }

    private synchronized void stopMiner() {
        if (miner != null) {
            miner.destroy();
            try {
                if (!miner.waitFor(3, TimeUnit.SECONDS)) {
                    miner.destroyForcibly();
                }
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                miner.destroyForcibly();
            }
            miner = null;
        }
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
        wakeLock = null;
    }

    @Override
    public void onDestroy() {
        stopMiner();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
