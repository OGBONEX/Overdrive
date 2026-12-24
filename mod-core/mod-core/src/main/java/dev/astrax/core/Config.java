package dev.astrax.core;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;

public final class Config {
    public static void save(Path path, ModuleRegistry registry) throws IOException {
        Properties p = new Properties();
        for (Module m : registry.all()) {
            String k = m.id + ".";
            p.setProperty(k + "enabled", Boolean.toString(m.enabled()));
            p.setProperty(k + "x", Float.toString(m.layout().x()));
            p.setProperty(k + "y", Float.toString(m.layout().y()));
            p.setProperty(k + "scale", Float.toString(m.layout().scale()));
        }
        Path parent = path.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Path temp = Files.createTempFile(parent, "astrax-", ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(temp)) { p.store(out, "AstraX modules"); }
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }
    public static void load(Path path, ModuleRegistry registry) throws IOException {
        if (!Files.exists(path)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(path)) { p.load(in); }
        for (Module m : registry.all()) {
            String k = m.id + ".";
            String enabled = p.getProperty(k + "enabled");
            if ("true".equals(enabled) || "false".equals(enabled)) m.setEnabled(Boolean.parseBoolean(enabled));
            try {
                Layout l = m.layout();
                l.set(Float.parseFloat(p.getProperty(k + "x", Float.toString(l.x()))),
                      Float.parseFloat(p.getProperty(k + "y", Float.toString(l.y()))),
                      Float.parseFloat(p.getProperty(k + "scale", Float.toString(l.scale()))));
            } catch (NumberFormatException ignored) { }
        }
    }
    private Config() {}
}
