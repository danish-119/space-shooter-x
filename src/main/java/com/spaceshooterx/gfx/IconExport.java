package com.spaceshooterx.gfx;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Build tool: renders the emblem SVG into a multi-resolution Windows .ico (PNG-compressed entries)
 * for the packaged executable. Usage: {@code IconExport <out.ico>}.
 */
public final class IconExport {
    private IconExport() { }

    public static void main(String[] args) throws IOException {
        System.setProperty("java.awt.headless", "true");
        Path out = Paths.get(args.length > 0 ? args[0] : "app.ico");
        if (out.getParent() != null) Files.createDirectories(out.getParent());
        int[] sizes = { 16, 24, 32, 48, 64, 128, 256 };
        byte[][] pngs = new byte[sizes.length][];
        Svg svg = Svg.parse(Assets.svgText("logo/emblem"));
        for (int i = 0; i < sizes.length; i++) {
            BufferedImage img = Images.toArgb(svg.toImage(sizes[i], sizes[i]));
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            ImageIO.write(img, "png", bo);
            pngs[i] = bo.toByteArray();
        }
        int header = 6 + 16 * sizes.length;
        ByteBuffer b = ByteBuffer.allocate(header + java.util.Arrays.stream(pngs).mapToInt(p -> p.length).sum()).order(ByteOrder.LITTLE_ENDIAN);
        b.putShort((short) 0).putShort((short) 1).putShort((short) sizes.length);
        int offset = header;
        for (int i = 0; i < sizes.length; i++) {
            int s = sizes[i];
            b.put((byte) (s >= 256 ? 0 : s)).put((byte) (s >= 256 ? 0 : s)).put((byte) 0).put((byte) 0);
            b.putShort((short) 1).putShort((short) 32).putInt(pngs[i].length).putInt(offset);
            offset += pngs[i].length;
        }
        for (byte[] p : pngs) b.put(p);
        Files.write(out, b.array());
        System.out.println("Wrote " + out);
    }
}
