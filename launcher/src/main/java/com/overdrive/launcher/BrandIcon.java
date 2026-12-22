package com.overdrive.launcher;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Clean geometric AstraX X mark, shared by the launcher and installer. */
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
