package com.darkominer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MinerService extends Service {
    public static final String ACTION_START = "com.darkominer.START";
    public static final String ACTION_STOP = "com.darkominer.STOP";
    public static final String ACTION_UPDATE = "com.darkominer.UPDATE";

    private static final String TAG = "DARKO_MINER";
    private static final String CHANNEL_ID = "darko_miner";
    private static final String PREFS = "darko_miner_state";
    private static final String POOL = "rx.unmineable.com:3333";
    private static final String WALLET =
            "DOT:15E2NE7qjJsufnEfU6nGcqn1xWQDnh3FWXBqzPYkEwDMj76h.tel";
    private static final Pattern SPEED_PATTERN = Pattern.compile(
            "(?i)speed\\s+10s/60s/15m\\s+([0-9]+(?:\\.[0-9]+)?)\\s+([0-9]+(?:\\.[0-9]+)?)\\s+([0-9]+(?:\\.[0-9]+)?)\\s+([kMGT]?H/s)");
    private static final Pattern SHARES_PATTERN = Pattern.compile(
            "(?i)(?:accepted|rejected)\\s+\\((\\d+)\\s*/\\s*(\\d+)\\)");

    private volatile Process miner;
    private volatile boolean stopping = false;
    private PowerManager.WakeLock wakeLock;

    private SharedPreferences prefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    @Override public void onCreate() {
        super.onCreate();
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "DARKO MINER", NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            stopping = true;
            stopMiner();
            saveState("ARRÊTÉ", "arrêté", "en attente", 0);
            logLine("Arrêt demandé par l'utilisateur.");
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }

        startForeground(44, buildNotification("Préparation du moteur XMRig"));
        startMiner();
        return START_NOT_STICKY;
    }

    private Notification buildNotification(String message) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pending = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("DARKO MINER")
                .setContentText(message)
                .setSmallIcon(android.R.drawable.stat_sys_upload)
                .setContentIntent(pending)
                .setOngoing(true)
                .build();
    }

    private void updateNotification(String message) {
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.notify(44, buildNotification(message));
    }

    private synchronized void startMiner() {
        if (miner != null && miner.isAlive()) {
            logLine("Le moteur est déjà en cours.");
            return;
        }

        stopping = false;
        saveState("DÉMARRAGE", "connexion en cours", "en attente de mesures", 0);
        logLine("Démarrage de DARKO MINER.");
        logLine("Pool configuré : " + POOL + " • algorithme RandomX (rx).");
        logLine("Vérification du moteur ARM64…");

        try {
            File binary = new File(getApplicationInfo().nativeLibraryDir, "libxmrig.so");
            if (!binary.isFile()) {
                throw new IllegalStateException("Moteur XMRig absent du paquet : " + binary);
            }
            if (!binary.canExecute()) {
                throw new IllegalStateException("Le fichier XMRig n'est pas exécutable : " + binary);
            }

            PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
            wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DARKO:Miner");
            wakeLock.acquire();

            miner = new ProcessBuilder(
                    binary.getAbsolutePath(),
                    "-o", POOL,
                    "-a", "rx",
                    "-k",
                    "-u", WALLET,
                    "-p", "x",
                    "--threads=2",
                    "--print-time=5",
                    "--no-color")
                    .redirectErrorStream(true)
                    .start();

            final Process runningProcess = miner;
            saveState("EN COURS", "connexion au pool…", "attente du premier relevé", System.currentTimeMillis());
            logLine("Processus XMRig lancé. Attente des informations du pool…");
            updateNotification("Moteur lancé • connexion au pool…");

            Thread reader = new Thread(() -> readMinerOutput(runningProcess),
                    "darko-xmrig-output");
            reader.setDaemon(true);
            reader.start();

            Thread watcher = new Thread(() -> watchMiner(runningProcess),
                    "darko-xmrig-watch");
            watcher.setDaemon(true);
            watcher.start();
        } catch (Exception error) {
            Log.e(TAG, "Impossible de démarrer XMRig", error);
            logLine("ERREUR : " + error.getMessage());
            saveState("ERREUR", "pas de connexion", "indisponible", 0);
            stopMiner();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }
    }

    private void readMinerOutput(Process process) {
        try (BufferedReader input = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = input.readLine()) != null) {
                Log.i(TAG, line);
                handleMinerLine(line);
            }
        } catch (Exception error) {
            Log.e(TAG, "Erreur de lecture de la sortie XMRig", error);
            logLine("ERREUR lecture moteur : " + error.getMessage());
        }
    }

    private void handleMinerLine(String line) {
        logLine(line);
        String lower = line.toLowerCase(Locale.ROOT);
        SharedPreferences.Editor edit = prefs().edit();

        if (lower.contains("new job") || lower.contains("logged in")
                || lower.contains("connected to")) {
            edit.putString("pool_state", "connecté • travail reçu");
            updateNotification("Connecté au pool • minage actif");
        } else if (lower.contains("connect error") || lower.contains("connection refused")
                || lower.contains("failed to connect") || lower.contains("no active pools")) {
            edit.putString("pool_state", "erreur de connexion");
        }

        Matcher speed = SPEED_PATTERN.matcher(line);
        if (speed.find()) {
            edit.putString("hashrate", speed.group(1) + " " + speed.group(4) + " (10 s)");
        }

        Matcher shares = SHARES_PATTERN.matcher(line);
        if (shares.find()) {
            edit.putLong("accepted", parseLong(shares.group(1)));
            edit.putLong("rejected", parseLong(shares.group(2)));
        }
        edit.apply();
        broadcastUpdate();
    }

    private long parseLong(String value) {
        try { return Long.parseLong(value); }
        catch (Exception ignored) { return 0; }
    }

    private void watchMiner(Process process) {
        int exitCode;
        try {
            exitCode = process.waitFor();
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            return;
        }

        if (stopping || miner != process) return;
        logLine("Le moteur XMRig s'est arrêté. Code de sortie : " + exitCode);
        miner = null;
        releaseWakeLock();
        saveState(exitCode == 0 ? "ARRÊTÉ" : "ERREUR",
                "déconnecté", "aucune mesure", 0);
        if (exitCode != 0) logLine("Consulte les messages ci-dessus pour identifier l'erreur.");
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void saveState(String state, String poolState, String hashrate, long startedAt) {
        prefs().edit()
                .putString("state", state)
                .putString("pool_state", poolState)
                .putString("hashrate", hashrate)
                .putLong("started_at", startedAt)
                .apply();
        broadcastUpdate();
        updateNotification(state + " • " + poolState);
    }

    private void stopMiner() {
        Process process = miner;
        miner = null;
        if (process != null) {
            process.destroy();
            try {
                if (!process.waitFor(3, TimeUnit.SECONDS)) process.destroyForcibly();
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                process.destroyForcibly();
            }
        }
        releaseWakeLock();
    }

    private void releaseWakeLock() {
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        wakeLock = null;
    }

    private synchronized void logLine(String message) {
        String stamp = new SimpleDateFormat("HH:mm:ss", Locale.FRANCE).format(new Date());
        String entry = "[" + stamp + "] " + message + "\n";
        Log.i(TAG, message);
        File file = new File(getFilesDir(), "darkominer.log");
        try (FileOutputStream output = new FileOutputStream(file, true)) {
            output.write(entry.getBytes(StandardCharsets.UTF_8));
        } catch (Exception error) {
            Log.e(TAG, "Impossible d'écrire le journal", error);
        }

        if (file.length() > 512 * 1024) {
            File temp = new File(getFilesDir(), "darkominer.log.tmp");
            try (RandomAccessFile source = new RandomAccessFile(file, "r");
                 FileOutputStream target = new FileOutputStream(temp)) {
                long offset = Math.max(0, source.length() - 256 * 1024);
                source.seek(offset);
                if (offset > 0) source.readLine();
                byte[] buffer = new byte[8192];
                int count;
                while ((count = source.read(buffer)) != -1) target.write(buffer, 0, count);
            } catch (Exception ignored) { }
            if (temp.exists() && temp.length() > 0) {
                if (file.delete()) temp.renameTo(file);
                else temp.delete();
            }
        }
        broadcastUpdate();
    }

    private void broadcastUpdate() {
        Intent update = new Intent(ACTION_UPDATE);
        update.setPackage(getPackageName());
        sendBroadcast(update);
    }

    @Override public void onDestroy() {
        stopping = true;
        stopMiner();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }
}
