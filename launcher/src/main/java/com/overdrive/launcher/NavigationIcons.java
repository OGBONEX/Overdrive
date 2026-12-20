package com.overdrive.launcher;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.swing.*;
import org.apache.batik.transcoder.*;
import org.apache.batik.transcoder.image.PNGTranscoder;

/** Modrinth navigation artwork, rendered at the requested scale for crisp HiDPI display.
 * Artwork from modrinth/code (ISC); see nav/ATTRIBUTION.txt.
 */
final class NavigationIcons {
    private static final Map<String, ImageIcon> CACHE = new ConcurrentHashMap<>();
    private NavigationIcons() {}
    static Icon forPage(String page, Color tint) {
        String key = switch (page) {
            case "Mods" -> "mods";
            case "Modpacks" -> "modpacks";
            case "Resource Packs" -> "resourcepacks";
            case "Shaders" -> "shaders";
            case "Data Packs" -> "datapacks";
            default -> null;
        };
        if (key == null) return null;
        return CACHE.computeIfAbsent(key + tint.getRGB(), ignored -> render(key, tint));
    }
    private static ImageIcon render(String key, Color tint) {
        try (InputStream in = NavigationIcons.class.getResourceAsStream("/nav/" + key + ".svg")) {
            if (in == null) return new ImageIcon();
            String svg = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            String hex = String.format("#%02x%02x%02x", tint.getRed(), tint.getGreen(), tint.getBlue());
            svg = svg.replace("#ffffff", hex);
            PNGTranscoder renderer = new PNGTranscoder();
            renderer.addTranscodingHint(PNGTranscoder.KEY_WIDTH, 20f);
            renderer.addTranscodingHint(PNGTranscoder.KEY_HEIGHT, 20f);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            renderer.transcode(new TranscoderInput(new StringReader(svg)), new TranscoderOutput(bytes));
            BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(bytes.toByteArray()));
            return new ImageIcon(image);
        } catch (Exception ex) {
            return new ImageIcon();
        }
    }
}
