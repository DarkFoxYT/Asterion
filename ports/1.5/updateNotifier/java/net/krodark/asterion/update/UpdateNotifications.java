package net.krodark.asterion.update;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class UpdateNotifications {
    public record Notice(String version, String installed, String minecraft, String loader, String url) {}
    public static final String DOWNLOADS = "https://www.curseforge.com/minecraft/mc-mods/asterion/files";
    private static Notice available;
    private static boolean started;
    private static Path preferences;
    private static final Properties settings = new Properties();

    private UpdateNotifications() {}

    public static synchronized void start(Path gameDirectory) {
        if (!isEnabled(gameDirectory) || started) return;
        started = true;
        Thread worker = new Thread(() -> {
            try {
                Properties build = new Properties();
                try (var input = UpdateNotifications.class.getResourceAsStream("/asterion-update.properties")) {
                    if (input == null) return;
                    build.load(input);
                }
                String loader = build.getProperty("loader");
                if (loader.equals("fabric")) {
                    try {
                        Class.forName("org.quiltmc.loader.api.QuiltLoader", false, UpdateNotifications.class.getClassLoader());
                        loader = "quilt";
                    } catch (ClassNotFoundException absent) { }
                }
                String minecraft = build.getProperty("minecraft");
                String installed = build.getProperty("version");
                var target = UpdateFeed.fetchRelease(loader, minecraft, installed);
                if (target != null) {
                    synchronized (UpdateNotifications.class) {
                        available = new Notice(target.version(), installed, minecraft, loader, target.url());
                    }
                }
            } catch (Exception ignored) {
                // Offline play and an unavailable feed must not interrupt the menu.
            }
        }, "Asterion update check");
        worker.setDaemon(true);
        worker.start();
    }

    public static synchronized boolean isEnabled(Path gameDirectory) {
        if (preferences == null) {
            preferences = gameDirectory.resolve("config/asterion-updates.properties");
            if (Files.isRegularFile(preferences)) {
                try (var input = Files.newInputStream(preferences)) {
                    settings.load(input);
                } catch (IOException | IllegalArgumentException ignored) { }
            }
        }
        return enabled();
    }

    public static synchronized void setEnabled(Path gameDirectory, boolean enabled) {
        if (isEnabled(gameDirectory) == enabled) return;
        settings.setProperty("enabled", Boolean.toString(enabled));
        save();
        if (enabled) start(gameDirectory);
    }

    public static synchronized Notice available() {
        return enabled() && available != null && !available.version().equals(settings.getProperty("dismissed"))
                ? available : null;
    }

    public static synchronized void dismiss() {
        Notice notice = available();
        if (notice == null || preferences == null) return;
        settings.setProperty("dismissed", notice.version());
        save();
    }

    private static boolean enabled() {
        return Boolean.parseBoolean(settings.getProperty("enabled", "true"));
    }

    private static void save() {
        try {
            Files.createDirectories(preferences.getParent());
            try (var output = Files.newOutputStream(preferences)) {
                settings.store(output, "Asterion update notifications");
            }
        } catch (IOException ignored) { }
    }
}
