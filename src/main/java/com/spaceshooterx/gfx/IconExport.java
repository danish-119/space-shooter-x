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
 * Build tool: renders the emblem SVG into the packaged app's icon. The file extension picks the format:
 * {@code .ico} (Windows, multi-resolution), {@code .icns} (macOS) or {@code .png} (Linux, 512 px).
 * Usage: {@code IconExport <out.ico|out.icns|out.png>}.
 */
public final class IconExport {
    private IconExport() { }

    public static void main(String[] args) throws IOException {
        System.setProperty("java.awt.headless", "true");
        Path out = Paths.get(args.length > 0 ? args[0] : "app.ico");
        if (out.getParent() != null) Files.createDirectories(out.getParent());
        Svg svg = Svg.parse(Assets.svgText("logo/emblem"));
        String name = out.getFileName().toString().toLowerCase();
        if (name.endsWith(".png")) {
            Files.write(out, png(svg, 512));
        } else if (name.endsWith(".icns")) {
            Files.write(out, icns(svg));
        } else {
            Files.write(out, ico(svg));
        }
        System.out.println("Wrote " + out);
    }

    private static byte[] png(Svg svg, int size) throws IOException {
        BufferedImage img = Images.toArgb(svg.toImage(size, size));
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        ImageIO.write(img, "png", bo);
        return bo.toByteArray();
    }

    /** Apple icon family: big-endian header, then PNG entries tagged ic07 (128), ic08 (256), ic09 (512), ic10 (1024). */
    private static byte[] icns(Svg svg) throws IOException {
        String[] types = { "ic07", "ic08", "ic09", "ic10" };
        int[] sizes = { 128, 256, 512, 1024 };
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(body);
        for (int i = 0; i < sizes.length; i++) {
            byte[] p = png(svg, sizes[i]);
            d.writeBytes(types[i]);
            d.writeInt(p.length + 8);
            d.write(p);
        }
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        DataOutputStream f = new DataOutputStream(file);
        f.writeBytes("icns");
        f.writeInt(body.size() + 8);
        body.writeTo(f);
        return file.toByteArray();
    }

    private static byte[] ico(Svg svg) throws IOException {
        int[] sizes = { 16, 24, 32, 48, 64, 128, 256 };
        byte[][] pngs = new byte[sizes.length][];
        for (int i = 0; i < sizes.length; i++) pngs[i] = png(svg, sizes[i]);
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
        return b.array();
    }
}
