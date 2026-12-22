package com.overdrive.launcher;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Clean geometric AstraX X mark, shared by the launcher and platform installers. */
public final class BrandIcon {
    private BrandIcon() {}

    public static BufferedImage image(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(size / 512.0, size / 512.0);
        g.setColor(new Color(8, 8, 13));
        g.fillRoundRect(0, 0, 512, 512, 112, 112);
        g.setColor(new Color(134, 24, 237));
        g.fillPolygon(new int[]{72, 191, 264, 211}, new int[]{104, 104, 177, 230}, 4);
        g.setColor(new Color(165, 44, 255));
        g.fillPolygon(new int[]{72, 168, 294, 240}, new int[]{408, 408, 282, 228}, 4);
        g.setColor(new Color(243, 242, 250));
        g.fillPolygon(new int[]{440, 344, 168, 222}, new int[]{104, 104, 280, 334}, 4);
        g.setColor(new Color(217, 215, 229));
        g.fillPolygon(new int[]{440, 344, 271, 324}, new int[]{408, 408, 335, 282}, 4);
        g.setColor(new Color(109, 34, 216));
        g.fillPolygon(new int[]{256, 304, 256, 208}, new int[]{190, 238, 286, 238}, 4);
        g.dispose();
        return image;
    }

    private static byte[] png(int size) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image(size), "png", out);
        return out.toByteArray();
    }

    private static void writeIco(Path path) throws IOException {
        int[] sizes = {16,24,32,48,64,128,256};
        byte[][] pngs = new byte[sizes.length][];
        int total = 6 + 16 * sizes.length;
        for (int i=0;i<sizes.length;i++) { pngs[i] = png(sizes[i]); total += pngs[i].length; }
        ByteBuffer b = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN);
        b.putShort((short)0).putShort((short)1).putShort((short)sizes.length);
        int offset = 6 + 16*sizes.length;
        for(int i=0;i<sizes.length;i++) {
            b.put((byte)(sizes[i] == 256 ? 0 : sizes[i])).put((byte)(sizes[i] == 256 ? 0 : sizes[i])).put((byte)0).put((byte)0);
            b.putShort((short)1).putShort((short)32).putInt(pngs[i].length).putInt(offset);
            offset += pngs[i].length;
        }
        for(byte[] bytes:pngs) b.put(bytes);
        Files.write(path, b.array());
    }

    private static void writeIcns(Path path) throws IOException {
        String[] types = {"icp4","icp5","icp6","ic07","ic08","ic09","ic10"};
        int[] sizes = {16,32,64,128,256,512,1024};
        byte[][] images = new byte[sizes.length][];
        int total = 8;
        for (int i=0;i<sizes.length;i++) { images[i] = png(sizes[i]); total += 8 + images[i].length; }
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(path))) {
            out.writeBytes("icns");
            out.writeInt(total);
            for (int i=0;i<sizes.length;i++) {
                out.writeBytes(types[i]);
                out.writeInt(8 + images[i].length);
                out.write(images[i]);
            }
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length == 0) throw new IllegalArgumentException("Output icon path is required.");
        Path output = Path.of(args[0]);
        Files.createDirectories(output.toAbsolutePath().getParent());
        String name = output.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        if (name.endsWith(".png")) ImageIO.write(image(512), "png", output.toFile());
        else if (name.endsWith(".icns")) writeIcns(output);
        else writeIco(output);
    }
}
