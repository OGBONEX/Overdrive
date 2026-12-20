package com.overdrive.launcher;

import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Shared vector geometry for the OverDrive lightning mark. */
public final class BrandIcon {
    private BrandIcon() {}
    public static BufferedImage image(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(size / 1024.0, size / 1024.0);
        g.setColor(new Color(18, 20, 31));
        g.fill(new RoundRectangle2D.Double(0, 0, 1024, 1024, 440, 440));
        g.translate(138, 180.5);
        g.scale(17, 17);
        g.setColor(new Color(157, 45, 255));
        g.fillPolygon(new int[]{14,28,14,21,13,2}, new int[]{3,3,21,22,35,20}, 6);
        g.fillPolygon(new int[]{32,43,30,15,30,24}, new int[]{3,20,37,37,20,18}, 6);
        g.dispose();
        return image;
    }
    public static void main(String[] args) throws IOException {
        int[] sizes = {16,24,32,48,64,128,256};
        byte[][] pngs = new byte[sizes.length][];
        int total = 6 + 16 * sizes.length;
        for (int i=0;i<sizes.length;i++) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image(sizes[i]), "png", out);
            pngs[i] = out.toByteArray(); total += pngs[i].length;
        }
        ByteBuffer b = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN);
        b.putShort((short)0).putShort((short)1).putShort((short)sizes.length);
        int offset = 6 + 16*sizes.length;
        for(int i=0;i<sizes.length;i++) {
            b.put((byte)sizes[i]).put((byte)sizes[i]).put((byte)0).put((byte)0);
            b.putShort((short)1).putShort((short)32).putInt(pngs[i].length).putInt(offset);
            offset += pngs[i].length;
        }
        for(byte[] png:pngs) b.put(png);
        Files.write(Path.of(args[0]), b.array());
    }
}
