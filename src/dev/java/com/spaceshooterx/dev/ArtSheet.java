package com.spaceshooterx.dev;

import com.spaceshooterx.gfx.Images;
import com.spaceshooterx.gfx.Svg;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.stream.Stream;

/** Renders every SVG under a resource folder onto one contact sheet PNG for visual review. */
public final class ArtSheet {
    public static void main(String[] args) throws Exception {
        Path dir = Paths.get(args[0]);
        int cell = args.length > 2 ? Integer.parseInt(args[2]) : 128;
        List<Path> files;
        try (Stream<Path> s = Files.walk(dir)) {
            files = s.filter(p -> p.toString().endsWith(".svg")).sorted().toList();
        }
        int cols = Math.min(8, Math.max(1, files.size()));
        int rows = (files.size() + cols - 1) / cols;
        BufferedImage sheet = new BufferedImage(cols * (cell + 16) + 16, rows * (cell + 34) + 16, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        Images.quality(g);
        g.setColor(new Color(10, 14, 30));
        g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        g.setFont(new Font("SansSerif", Font.PLAIN, 11));
        Map<String, String> tokens = Map.of("{{HULL}}", "#8fa3c7", "{{HULL_LIGHT}}", "#e6eefc", "{{HULL_DARK}}", "#3b4a6b",
            "{{ACCENT}}", "#3ef2ff", "{{GLOW}}", "#4cc9ff", "{{C}}", "#e8f1ff");
        int i = 0;
        for (Path f : files) {
            String text = Files.readString(f);
            for (var e : tokens.entrySet()) text = text.replace(e.getKey(), e.getValue());
            int x = 16 + (i % cols) * (cell + 16), y = 16 + (i / cols) * (cell + 34);
            g.setColor(new Color(22, 30, 56));
            g.fillRect(x, y, cell, cell);
            try {
                Svg svg = Svg.parse(text);
                g.drawImage(svg.toImage(cell, cell), x, y, null);
            } catch (Exception e) {
                g.setColor(Color.RED);
                g.drawString("ERR " + e.getMessage(), x, y + 20);
            }
            g.setColor(new Color(200, 210, 240));
            g.drawString(dir.relativize(f).toString().replace('\\', '/'), x, y + cell + 14);
            i++;
        }
        g.dispose();
        File out = new File(args[1]);
        out.getParentFile().mkdirs();
        ImageIO.write(sheet, "png", out);
        System.out.println("Wrote " + out + " (" + files.size() + " svgs)");
    }
}
