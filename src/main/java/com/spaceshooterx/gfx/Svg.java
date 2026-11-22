package com.spaceshooterx.gfx;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;

/**
 * A small, dependency-free SVG renderer for the game's own art.
 *
 * Supported: svg (viewBox), g, path (all commands incl. arcs), rect (rx/ry), circle, ellipse, line,
 * polyline, polygon, defs, linearGradient, radialGradient (objectBoundingBox and userSpaceOnUse, href
 * inheritance of stops), transforms (matrix, translate, scale, rotate, skewX, skewY), presentation
 * attributes and inline style, opacity / fill-opacity / stroke-opacity, fill-rule, stroke caps and joins.
 *
 * A document is parsed once into an immutable node tree and can then be rendered at any size.
 */
public final class Svg {
    private final List<SvgNode> children;
    private final Rectangle2D.Double viewBox;
    private final Map<String, Gradient> gradients;

    private Svg(List<SvgNode> children, Rectangle2D.Double viewBox, Map<String, Gradient> gradients) {
        this.children = children;
        this.viewBox = viewBox;
        this.gradients = gradients;
    }

    public double width() { return viewBox.width; }
    public double height() { return viewBox.height; }

    // ------------------------------------------------------------------------------------------------
    // Parsing
    // ------------------------------------------------------------------------------------------------

    public static Svg parse(String text) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(false);
            f.setValidating(false);
            f.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setExpandEntityReferences(false);
            DocumentBuilder b = f.newDocumentBuilder();
            Document doc = b.parse(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
            Element root = doc.getDocumentElement();
            if (!"svg".equals(root.getTagName())) throw new IllegalArgumentException("root is not <svg>");

            Rectangle2D.Double vb;
            String vbAttr = root.getAttribute("viewBox");
            if (!vbAttr.isEmpty()) {
                double[] v = numbers(vbAttr);
                vb = new Rectangle2D.Double(v[0], v[1], v[2], v[3]);
            } else {
                vb = new Rectangle2D.Double(0, 0, len(root.getAttribute("width"), 100), len(root.getAttribute("height"), 100));
            }

            Map<String, Gradient> gradients = new HashMap<>();
            List<Element> gradientEls = new ArrayList<>();
            collectGradients(root, gradientEls);
            for (Element ge : gradientEls) gradients.put(ge.getAttribute("id"), parseGradient(ge));
            // resolve href stop inheritance
            for (Element ge : gradientEls) {
                String href = ge.getAttribute("href");
                if (href.isEmpty()) href = ge.getAttribute("xlink:href");
                if (href.startsWith("#")) {
                    Gradient g = gradients.get(ge.getAttribute("id"));
                    Gradient parent = gradients.get(href.substring(1));
                    if (g != null && parent != null && g.stops.isEmpty()) g.stops.addAll(parent.stops);
                }
            }

            Style rootStyle = Style.DEFAULT.derive(root);
            List<SvgNode> nodes = parseChildren(root, rootStyle);
            return new Svg(nodes, vb, gradients);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid SVG: " + e.getMessage(), e);
        }
    }

    private static void collectGradients(Element el, List<Element> out) {
        NodeList nl = el.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node n = nl.item(i);
            if (n instanceof Element c) {
                String t = c.getTagName();
                if (t.equals("linearGradient") || t.equals("radialGradient")) out.add(c);
                else collectGradients(c, out);
            }
        }
    }

    private static Gradient parseGradient(Element el) {
        Gradient g = new Gradient();
        g.radial = el.getTagName().equals("radialGradient");
        g.userSpace = "userSpaceOnUse".equals(el.getAttribute("gradientUnits"));
        if (g.radial) {
            g.cx = frac(el.getAttribute("cx"), 0.5);
            g.cy = frac(el.getAttribute("cy"), 0.5);
            g.r = frac(el.getAttribute("r"), 0.5);
            g.fx = el.hasAttribute("fx") ? frac(el.getAttribute("fx"), g.cx) : g.cx;
            g.fy = el.hasAttribute("fy") ? frac(el.getAttribute("fy"), g.cy) : g.cy;
        } else {
            g.x1 = frac(el.getAttribute("x1"), 0);
            g.y1 = frac(el.getAttribute("y1"), 0);
            g.x2 = frac(el.getAttribute("x2"), 1);
            g.y2 = frac(el.getAttribute("y2"), 0);
        }
        String gt = el.getAttribute("gradientTransform");
        if (!gt.isEmpty()) g.transform = parseTransform(gt);
        NodeList nl = el.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            if (nl.item(i) instanceof Element s && s.getTagName().equals("stop")) {
                Map<String, String> st = styleMap(s);
                double off = frac(st.getOrDefault("offset", "0"), 0);
                Color c = parseColor(st.getOrDefault("stop-color", "#000"));
                double op = num(st.getOrDefault("stop-opacity", "1"), 1);
                if (c == null) c = Color.BLACK;
                c = new Color(c.getRed(), c.getGreen(), c.getBlue(), clamp255(c.getAlpha() * op));
                g.stops.add(new Stop((float) Math.max(0, Math.min(1, off)), c));
            }
        }
        return g;
    }

    private static List<SvgNode> parseChildren(Element parent, Style parentStyle) {
        List<SvgNode> list = new ArrayList<>();
        NodeList nl = parent.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            if (!(nl.item(i) instanceof Element el)) continue;
            String tag = el.getTagName();
            if (tag.equals("defs") || tag.equals("animate") || tag.equals("animateTransform") || tag.equals("linearGradient") || tag.equals("radialGradient")
                || tag.equals("title") || tag.equals("desc") || tag.equals("metadata")) continue;
            Style style = parentStyle.derive(el);
            if ("none".equals(style.display)) continue;
            AffineTransform tx = el.hasAttribute("transform") ? parseTransform(el.getAttribute("transform")) : null;
            double opacity = num(styleMap(el).getOrDefault("opacity", "1"), 1);
            if (tag.equals("g") || tag.equals("svg")) {
                list.add(new SvgNode(null, style, tx, opacity, parseChildren(el, style), parseAnims(el)));
            } else {
                Shape shape = parseShape(el, tag);
                if (shape != null) list.add(new SvgNode(shape, style, tx, opacity, null, parseAnims(el)));
            }
        }
        return list;
    }

    private static Shape parseShape(Element el, String tag) {
        switch (tag) {
            case "path": {
                Path2D.Double p = PathParser.parse(el.getAttribute("d"));
                return p;
            }
            case "rect": {
                double x = len(el.getAttribute("x"), 0), y = len(el.getAttribute("y"), 0);
                double w = len(el.getAttribute("width"), 0), h = len(el.getAttribute("height"), 0);
                double rx = el.hasAttribute("rx") ? len(el.getAttribute("rx"), 0) : -1;
                double ry = el.hasAttribute("ry") ? len(el.getAttribute("ry"), 0) : -1;
                if (rx < 0) rx = Math.max(ry, 0);
                if (ry < 0) ry = rx;
                if (rx > 0 || ry > 0) return new RoundRectangle2D.Double(x, y, w, h, rx * 2, ry * 2);
                return new Rectangle2D.Double(x, y, w, h);
            }
            case "circle": {
                double cx = len(el.getAttribute("cx"), 0), cy = len(el.getAttribute("cy"), 0), r = len(el.getAttribute("r"), 0);
                return new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2);
            }
            case "ellipse": {
                double cx = len(el.getAttribute("cx"), 0), cy = len(el.getAttribute("cy"), 0);
                double rx = len(el.getAttribute("rx"), 0), ry = len(el.getAttribute("ry"), 0);
                return new Ellipse2D.Double(cx - rx, cy - ry, rx * 2, ry * 2);
            }
            case "line":
                return new Line2D.Double(len(el.getAttribute("x1"), 0), len(el.getAttribute("y1"), 0),
                    len(el.getAttribute("x2"), 0), len(el.getAttribute("y2"), 0));
            case "polyline":
            case "polygon": {
                double[] v = numbers(el.getAttribute("points"));
                Path2D.Double p = new Path2D.Double();
                for (int i = 0; i + 1 < v.length; i += 2) {
                    if (i == 0) p.moveTo(v[i], v[i + 1]); else p.lineTo(v[i], v[i + 1]);
                }
                if (tag.equals("polygon")) p.closePath();
                return p;
            }
            default:
                return null;
        }
    }

    // ------------------------------------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------------------------------------

    /** Renders into a new translucent image of the given pixel size (aspect is preserved, centered). */
    public BufferedImage toImage(int w, int h) {
        return toImage(w, h, 0);
    }

    /** Renders the document at animation time {@code t} seconds. */
    public BufferedImage toImage(int w, int h, double t) {
        BufferedImage img = Images.translucent(w, h);
        Graphics2D g = img.createGraphics();
        Images.quality(g);
        render(g, 0, 0, w, h, t);
        g.dispose();
        return img;
    }

    /** True when the document contains at least one animation. */
    public boolean animated() { return loopDuration() > 0; }

    /** Length of one full loop: the longest animation duration (0 for a static image). */
    public double loopDuration() {
        double[] max = {0};
        walk(children, n -> {
            if (n.anims != null) for (Anim a : n.anims) max[0] = Math.max(max[0], a.dur);
        });
        return max[0];
    }

    private static void walk(List<SvgNode> nodes, java.util.function.Consumer<SvgNode> f) {
        for (SvgNode n : nodes) {
            f.accept(n);
            if (n.children != null) walk(n.children, f);
        }
    }

    /** Pre-renders one loop of the animation as a flipbook of {@code count} frames. */
    public BufferedImage[] frames(int w, int h, int count) {
        double loop = loopDuration();
        if (loop <= 0) return new BufferedImage[] { toImage(w, h, 0) };
        BufferedImage[] out = new BufferedImage[count];
        for (int i = 0; i < count; i++) out[i] = toImage(w, h, loop * i / count);
        return out;
    }

    /** Renders the document fitted into the given rectangle (xMidYMid meet). */
    public void render(Graphics2D g, double x, double y, double w, double h) {
        render(g, x, y, w, h, 0);
    }

    public void render(Graphics2D g, double x, double y, double w, double h, double t) {
        double s = Math.min(w / viewBox.width, h / viewBox.height);
        double ox = x + (w - viewBox.width * s) / 2 - viewBox.x * s;
        double oy = y + (h - viewBox.height * s) / 2 - viewBox.y * s;
        AffineTransform saved = g.getTransform();
        Composite savedComp = g.getComposite();
        g.translate(ox, oy);
        g.scale(s, s);
        for (SvgNode n : children) draw(g, n, 1.0, t);
        g.setTransform(saved);
        g.setComposite(savedComp);
    }

    private void draw(Graphics2D g, SvgNode n, double parentOpacity, double t) {
        AffineTransform saved = null;
        if (n.transform != null || n.anims != null) saved = g.getTransform();
        if (n.transform != null) g.transform(n.transform);
        double nodeOpacity = n.opacity;
        if (n.anims != null) {
            for (Anim a : n.anims) {
                if (a.kind == Anim.OPACITY) nodeOpacity = Math.max(0, Math.min(1, a.sample(t)[0]));
                else a.apply(g, t);
            }
        }
        double op = parentOpacity * nodeOpacity;
        if (n.children != null) {
            for (SvgNode c : n.children) draw(g, c, op, t);
        } else if (n.shape != null) {
            Style st = n.style;
            Shape shape = n.shape;
            if (shape instanceof Path2D p) p.setWindingRule(st.evenOdd ? Path2D.WIND_EVEN_ODD : Path2D.WIND_NON_ZERO);
            if (st.fill != null && !(shape instanceof Line2D)) {
                Paint paint = paintFor(st.fill, shape);
                if (paint != null) {
                    setAlpha(g, op * st.fillOpacity);
                    g.setPaint(paint);
                    g.fill(shape);
                }
            }
            if (st.stroke != null && st.strokeWidth > 0) {
                Paint paint = paintFor(st.stroke, shape);
                if (paint != null) {
                    setAlpha(g, op * st.strokeOpacity);
                    g.setPaint(paint);
                    g.setStroke(st.dash == null ? new BasicStroke((float) st.strokeWidth, st.cap, st.join, 4f)
                        : new BasicStroke((float) st.strokeWidth, st.cap, st.join, 4f, st.dash, 0f));
                    g.draw(shape);
                }
            }
        }
        if (saved != null) g.setTransform(saved);
    }

    private static void setAlpha(Graphics2D g, double a) {
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.max(0, Math.min(1, a))));
    }

    private Paint paintFor(String spec, Shape shape) {
        if (spec.startsWith("url(")) {
            int a = spec.indexOf('#'), b = spec.indexOf(')');
            if (a < 0 || b < 0) return null;
            Gradient gr = gradients.get(spec.substring(a + 1, b).trim());
            if (gr == null || gr.stops.isEmpty()) return null;
            return gr.toPaint(shape.getBounds2D());
        }
        return parseColor(spec);
    }

    // ------------------------------------------------------------------------------------------------
    // Model
    // ------------------------------------------------------------------------------------------------

    private record SvgNode(Shape shape, Style style, AffineTransform transform, double opacity, List<SvgNode> children,
                           List<Anim> anims) { }

    /** One SMIL animation: {@code <animate>} on opacity or {@code <animateTransform>}. Always loops. */
    private static final class Anim {
        static final int OPACITY = 0, ROTATE = 1, TRANSLATE = 2, SCALE = 3;
        int kind;
        double[][] values;
        double[] keyTimes;
        double dur = 1, begin = 0;

        double[] sample(double t) {
            double p = ((t - begin) % dur + dur) % dur / dur;
            int n = values.length;
            if (n == 1) return values[0];
            for (int i = 0; i < n - 1; i++) {
                double a = keyTimes[i], b = keyTimes[i + 1];
                if (p <= b || i == n - 2) {
                    double f = b > a ? Math.max(0, Math.min(1, (p - a) / (b - a))) : 1;
                    double[] va = values[i], vb = values[i + 1];
                    double[] out = new double[Math.max(va.length, vb.length)];
                    for (int k = 0; k < out.length; k++) {
                        double x = k < va.length ? va[k] : 0, y = k < vb.length ? vb[k] : 0;
                        out[k] = x + (y - x) * f;
                    }
                    return out;
                }
            }
            return values[n - 1];
        }

        void apply(Graphics2D g, double t) {
            double[] v = sample(t);
            switch (kind) {
                case ROTATE -> {
                    if (v.length >= 3) g.rotate(Math.toRadians(v[0]), v[1], v[2]);
                    else g.rotate(Math.toRadians(v[0]));
                }
                case TRANSLATE -> g.translate(v[0], v.length > 1 ? v[1] : 0);
                case SCALE -> g.scale(v[0], v.length > 1 ? v[1] : v[0]);
                default -> { }
            }
        }
    }

    private static double seconds(String s, double def) {
        if (s == null || s.isEmpty() || s.equals("indefinite")) return def;
        s = s.trim();
        try {
            if (s.endsWith("ms")) return Double.parseDouble(s.substring(0, s.length() - 2)) / 1000.0;
            if (s.endsWith("s")) return Double.parseDouble(s.substring(0, s.length() - 1));
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static List<Anim> parseAnims(Element el) {
        List<Anim> list = null;
        NodeList nl = el.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            if (!(nl.item(i) instanceof Element a)) continue;
            String tag = a.getTagName();
            Anim an = new Anim();
            if (tag.equals("animate")) {
                if (!a.getAttribute("attributeName").equals("opacity")) continue;
                an.kind = Anim.OPACITY;
            } else if (tag.equals("animateTransform")) {
                an.kind = switch (a.getAttribute("type")) {
                    case "rotate" -> Anim.ROTATE;
                    case "translate" -> Anim.TRANSLATE;
                    case "scale" -> Anim.SCALE;
                    default -> -1;
                };
                if (an.kind < 0) continue;
            } else {
                continue;
            }
            String vals = a.getAttribute("values");
            if (vals.isEmpty()) vals = a.getAttribute("from") + ";" + a.getAttribute("to");
            String[] parts = vals.split(";");
            an.values = new double[parts.length][];
            for (int k = 0; k < parts.length; k++) an.values[k] = numbers(parts[k]);
            if (an.values.length == 0 || an.values[0].length == 0) continue;
            an.keyTimes = new double[parts.length];
            String kt = a.getAttribute("keyTimes");
            double[] ktv = kt.isEmpty() ? null : numbers(kt.replace(';', ' '));
            for (int k = 0; k < parts.length; k++) {
                an.keyTimes[k] = ktv != null && ktv.length == parts.length ? ktv[k] : (parts.length == 1 ? 0 : (double) k / (parts.length - 1));
            }
            an.dur = Math.max(0.01, seconds(a.getAttribute("dur"), 1));
            an.begin = seconds(a.getAttribute("begin"), 0);
            if (list == null) list = new ArrayList<>();
            list.add(an);
        }
        return list;
    }

    private record Stop(float offset, Color color) { }

    private static final class Gradient {
        boolean radial, userSpace;
        double x1, y1, x2, y2, cx, cy, r, fx, fy;
        AffineTransform transform;
        final List<Stop> stops = new ArrayList<>();

        Paint toPaint(Rectangle2D bounds) {
            // Stops must be strictly increasing for Java's MultipleGradientPaint.
            List<Stop> s = new ArrayList<>(stops);
            s.sort(Comparator.comparingDouble(Stop::offset));
            int n = s.size();
            if (n == 1) return s.get(0).color;
            float[] fr = new float[n];
            Color[] cs = new Color[n];
            float last = -1;
            for (int i = 0; i < n; i++) {
                float o = s.get(i).offset;
                if (o <= last) o = Math.min(1f, last + 0.0001f);
                if (o <= last) { // ran out of room at 1.0: pull earlier stops back
                    o = last;
                }
                fr[i] = o;
                last = o;
                cs[i] = s.get(i).color;
            }
            // make strictly increasing when the tail collapsed at 1.0
            for (int i = n - 2; i >= 0; i--) if (fr[i] >= fr[i + 1]) fr[i] = fr[i + 1] - 0.0001f;
            if (fr[0] < 0) {
                for (int i = 0; i < n; i++) fr[i] = (float) i / (n - 1);
            }

            AffineTransform tx = new AffineTransform();
            if (!userSpace) {
                tx.translate(bounds.getX(), bounds.getY());
                tx.scale(Math.max(bounds.getWidth(), 1e-6), Math.max(bounds.getHeight(), 1e-6));
            }
            if (transform != null) tx.concatenate(transform);
            MultipleGradientPaint.CycleMethod cycle = MultipleGradientPaint.CycleMethod.NO_CYCLE;
            if (radial) {
                return new RadialGradientPaint(new Point2D.Double(cx, cy), (float) Math.max(r, 1e-6),
                    new Point2D.Double(fx, fy), fr, cs, cycle, MultipleGradientPaint.ColorSpaceType.SRGB, tx);
            }
            Point2D.Double p1 = new Point2D.Double(x1, y1), p2 = new Point2D.Double(x2, y2);
            if (p1.distance(p2) < 1e-9) p2 = new Point2D.Double(x1 + 1e-6, y1);
            return new LinearGradientPaint(p1, p2, fr, cs, cycle, MultipleGradientPaint.ColorSpaceType.SRGB, tx);
        }
    }

    /** Inheritable presentation state. */
    private static final class Style {
        static final Style DEFAULT = new Style();
        String fill = "#000";
        String stroke = null;
        double strokeWidth = 1, fillOpacity = 1, strokeOpacity = 1;
        int cap = BasicStroke.CAP_BUTT, join = BasicStroke.JOIN_MITER;
        boolean evenOdd = false;
        float[] dash = null;
        String display = "inline";

        Style copy() {
            Style s = new Style();
            s.fill = fill; s.stroke = stroke; s.strokeWidth = strokeWidth; s.fillOpacity = fillOpacity;
            s.strokeOpacity = strokeOpacity; s.cap = cap; s.join = join; s.evenOdd = evenOdd; s.dash = dash;
            return s;
        }

        Style derive(Element el) {
            Map<String, String> m = styleMap(el);
            if (m.isEmpty()) return this;
            Style s = copy();
            String v;
            if ((v = m.get("fill")) != null) s.fill = v.equals("none") ? null : v;
            if ((v = m.get("stroke")) != null) s.stroke = v.equals("none") ? null : v;
            if ((v = m.get("stroke-width")) != null) s.strokeWidth = len(v, 1);
            if ((v = m.get("fill-opacity")) != null) s.fillOpacity = num(v, 1);
            if ((v = m.get("stroke-opacity")) != null) s.strokeOpacity = num(v, 1);
            if ((v = m.get("fill-rule")) != null) s.evenOdd = v.equals("evenodd");
            if ((v = m.get("display")) != null) s.display = v;
            if ((v = m.get("stroke-dasharray")) != null) {
                double[] d = numbers(v);
                if (v.equals("none") || d.length == 0) s.dash = null;
                else {
                    s.dash = new float[d.length % 2 == 0 ? d.length : d.length * 2];
                    for (int i = 0; i < s.dash.length; i++) s.dash[i] = (float) Math.max(0.01, d[i % d.length]);
                }
            }
            if ((v = m.get("stroke-linecap")) != null) {
                s.cap = switch (v) { case "round" -> BasicStroke.CAP_ROUND; case "square" -> BasicStroke.CAP_SQUARE; default -> BasicStroke.CAP_BUTT; };
            }
            if ((v = m.get("stroke-linejoin")) != null) {
                s.join = switch (v) { case "round" -> BasicStroke.JOIN_ROUND; case "bevel" -> BasicStroke.JOIN_BEVEL; default -> BasicStroke.JOIN_MITER; };
            }
            return s;
        }
    }

    private static final Set<String> STYLE_KEYS = Set.of("fill", "stroke", "stroke-width", "fill-opacity",
        "stroke-opacity", "fill-rule", "stroke-linecap", "stroke-linejoin", "opacity", "display", "stroke-dasharray",
        "stop-color", "stop-opacity", "offset");

    private static Map<String, String> styleMap(Element el) {
        Map<String, String> m = new HashMap<>();
        for (String k : STYLE_KEYS) {
            if (el.hasAttribute(k)) m.put(k, el.getAttribute(k).trim());
        }
        String style = el.getAttribute("style");
        if (!style.isEmpty()) {
            for (String part : style.split(";")) {
                int c = part.indexOf(':');
                if (c > 0) m.put(part.substring(0, c).trim(), part.substring(c + 1).trim());
            }
        }
        return m;
    }

    // ------------------------------------------------------------------------------------------------
    // Value parsing
    // ------------------------------------------------------------------------------------------------

    private static final Map<String, Color> NAMED = Map.ofEntries(
        Map.entry("black", Color.BLACK), Map.entry("white", Color.WHITE), Map.entry("red", Color.RED),
        Map.entry("green", new Color(0, 128, 0)), Map.entry("blue", Color.BLUE), Map.entry("yellow", Color.YELLOW),
        Map.entry("cyan", Color.CYAN), Map.entry("magenta", Color.MAGENTA), Map.entry("orange", new Color(255, 165, 0)),
        Map.entry("gray", Color.GRAY), Map.entry("grey", Color.GRAY), Map.entry("transparent", new Color(0, 0, 0, 0)));

    public static Color parseColor(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.equals("none")) return null;
        try {
            if (s.startsWith("#")) {
                String h = s.substring(1);
                if (h.length() == 3) {
                    return new Color(Integer.parseInt("" + h.charAt(0) + h.charAt(0), 16),
                        Integer.parseInt("" + h.charAt(1) + h.charAt(1), 16), Integer.parseInt("" + h.charAt(2) + h.charAt(2), 16));
                }
                if (h.length() == 6) return new Color(Integer.parseInt(h, 16));
                if (h.length() == 8) {
                    int v = (int) Long.parseLong(h, 16);
                    return new Color((v >> 24) & 255, (v >> 16) & 255, (v >> 8) & 255, v & 255);
                }
            }
            if (s.startsWith("rgb")) {
                double[] v = numbers(s.substring(s.indexOf('(') + 1, s.indexOf(')')));
                int a = v.length > 3 ? clamp255(v[3] * 255) : 255;
                return new Color(clamp255(v[0]), clamp255(v[1]), clamp255(v[2]), a);
            }
        } catch (RuntimeException ignored) {
            return Color.MAGENTA; // obvious "bad colour" marker
        }
        Color c = NAMED.get(s.toLowerCase(Locale.ROOT));
        return c != null ? c : Color.MAGENTA;
    }

    private static int clamp255(double v) { return (int) Math.max(0, Math.min(255, Math.round(v))); }

    static double num(String s, double def) {
        if (s == null || s.isEmpty()) return def;
        try {
            s = s.trim();
            if (s.endsWith("%")) return Double.parseDouble(s.substring(0, s.length() - 1)) / 100.0;
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    static double len(String s, double def) {
        if (s == null || s.isEmpty()) return def;
        s = s.trim();
        if (s.endsWith("px")) s = s.substring(0, s.length() - 2);
        return num(s, def);
    }

    /** Gradient coordinates: "50%" -> 0.5, "0.5" -> 0.5, "12" -> 12. */
    static double frac(String s, double def) { return num(s, def); }

    static double[] numbers(String s) {
        List<Double> out = new ArrayList<>();
        int i = 0, n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (c == '-' || c == '+' || c == '.' || Character.isDigit(c)) {
                int j = i + 1;
                boolean dot = c == '.', exp = false;
                while (j < n) {
                    char d = s.charAt(j);
                    if (Character.isDigit(d)) { j++; continue; }
                    if (d == '.' && !dot && !exp) { dot = true; j++; continue; }
                    if ((d == 'e' || d == 'E') && !exp) { exp = true; j++; if (j < n && (s.charAt(j) == '-' || s.charAt(j) == '+')) j++; continue; }
                    break;
                }
                out.add(Double.parseDouble(s.substring(i, j)));
                i = j;
            } else {
                i++;
            }
        }
        double[] r = new double[out.size()];
        for (int k = 0; k < r.length; k++) r[k] = out.get(k);
        return r;
    }

    static AffineTransform parseTransform(String s) {
        AffineTransform t = new AffineTransform();
        int i = 0;
        while (i < s.length()) {
            int open = s.indexOf('(', i);
            if (open < 0) break;
            int close = s.indexOf(')', open);
            if (close < 0) break;
            String name = s.substring(i, open).replace(",", " ").trim();
            double[] v = numbers(s.substring(open + 1, close));
            switch (name) {
                case "matrix" -> { if (v.length == 6) t.concatenate(new AffineTransform(v[0], v[1], v[2], v[3], v[4], v[5])); }
                case "translate" -> t.translate(v.length > 0 ? v[0] : 0, v.length > 1 ? v[1] : 0);
                case "scale" -> t.scale(v.length > 0 ? v[0] : 1, v.length > 1 ? v[1] : (v.length > 0 ? v[0] : 1));
                case "rotate" -> {
                    if (v.length >= 3) t.rotate(Math.toRadians(v[0]), v[1], v[2]);
                    else if (v.length == 1) t.rotate(Math.toRadians(v[0]));
                }
                case "skewX" -> { if (v.length > 0) t.shear(Math.tan(Math.toRadians(v[0])), 0); }
                case "skewY" -> { if (v.length > 0) t.shear(0, Math.tan(Math.toRadians(v[0]))); }
                default -> { }
            }
            i = close + 1;
        }
        return t;
    }

    // ------------------------------------------------------------------------------------------------
    // Path data
    // ------------------------------------------------------------------------------------------------

    static final class PathParser {
        private final String d;
        private int pos;

        private PathParser(String d) { this.d = d; }

        static Path2D.Double parse(String d) {
            return new PathParser(d).run();
        }

        private Path2D.Double run() {
            Path2D.Double p = new Path2D.Double();
            double cx = 0, cy = 0, sx = 0, sy = 0, lcx = 0, lcy = 0;
            char cmd = 0, prev = 0;
            boolean started = false;
            while (true) {
                skipSep();
                if (pos >= d.length()) break;
                char c = d.charAt(pos);
                if (Character.isLetter(c) && c != 'e' && c != 'E') {
                    cmd = c;
                    pos++;
                } else if (cmd == 0) {
                    pos++;
                    continue;
                } else if (cmd == 'M') {
                    cmd = 'L';
                } else if (cmd == 'm') {
                    cmd = 'l';
                }
                boolean rel = Character.isLowerCase(cmd);
                switch (Character.toUpperCase(cmd)) {
                    case 'M' -> {
                        double x = next(), y = next();
                        if (rel) { x += cx; y += cy; }
                        p.moveTo(x, y); started = true;
                        cx = sx = x; cy = sy = y;
                    }
                    case 'L' -> {
                        double x = next(), y = next();
                        if (rel) { x += cx; y += cy; }
                        if (!started) { p.moveTo(cx, cy); started = true; }
                        p.lineTo(x, y); cx = x; cy = y;
                    }
                    case 'H' -> {
                        double x = next(); if (rel) x += cx;
                        p.lineTo(x, cy); cx = x;
                    }
                    case 'V' -> {
                        double y = next(); if (rel) y += cy;
                        p.lineTo(cx, y); cy = y;
                    }
                    case 'C' -> {
                        double x1 = next(), y1 = next(), x2 = next(), y2 = next(), x = next(), y = next();
                        if (rel) { x1 += cx; y1 += cy; x2 += cx; y2 += cy; x += cx; y += cy; }
                        p.curveTo(x1, y1, x2, y2, x, y);
                        lcx = x2; lcy = y2; cx = x; cy = y;
                    }
                    case 'S' -> {
                        double x2 = next(), y2 = next(), x = next(), y = next();
                        if (rel) { x2 += cx; y2 += cy; x += cx; y += cy; }
                        double x1 = cx, y1 = cy;
                        char pu = Character.toUpperCase(prev);
                        if (pu == 'C' || pu == 'S') { x1 = 2 * cx - lcx; y1 = 2 * cy - lcy; }
                        p.curveTo(x1, y1, x2, y2, x, y);
                        lcx = x2; lcy = y2; cx = x; cy = y;
                    }
                    case 'Q' -> {
                        double x1 = next(), y1 = next(), x = next(), y = next();
                        if (rel) { x1 += cx; y1 += cy; x += cx; y += cy; }
                        p.quadTo(x1, y1, x, y);
                        lcx = x1; lcy = y1; cx = x; cy = y;
                    }
                    case 'T' -> {
                        double x = next(), y = next();
                        if (rel) { x += cx; y += cy; }
                        double x1 = cx, y1 = cy;
                        char pu = Character.toUpperCase(prev);
                        if (pu == 'Q' || pu == 'T') { x1 = 2 * cx - lcx; y1 = 2 * cy - lcy; }
                        p.quadTo(x1, y1, x, y);
                        lcx = x1; lcy = y1; cx = x; cy = y;
                    }
                    case 'A' -> {
                        double rx = next(), ry = next(), rot = next();
                        double large = flag(), sweep = flag();
                        double x = next(), y = next();
                        if (rel) { x += cx; y += cy; }
                        arcTo(p, cx, cy, rx, ry, rot, large != 0, sweep != 0, x, y);
                        cx = x; cy = y;
                    }
                    case 'Z' -> {
                        p.closePath(); cx = sx; cy = sy;
                    }
                    default -> pos++;
                }
                prev = cmd;
            }
            return p;
        }

        private void skipSep() {
            while (pos < d.length()) {
                char c = d.charAt(pos);
                if (c == ' ' || c == ',' || c == '\n' || c == '\r' || c == '\t') pos++; else break;
            }
        }

        private double flag() {
            skipSep();
            if (pos < d.length() && (d.charAt(pos) == '0' || d.charAt(pos) == '1')) {
                return d.charAt(pos++) - '0';
            }
            return next();
        }

        private double next() {
            skipSep();
            int start = pos;
            int n = d.length();
            if (pos < n && (d.charAt(pos) == '-' || d.charAt(pos) == '+')) pos++;
            boolean dot = false, exp = false;
            while (pos < n) {
                char c = d.charAt(pos);
                if (Character.isDigit(c)) { pos++; continue; }
                if (c == '.' && !dot && !exp) { dot = true; pos++; continue; }
                if ((c == 'e' || c == 'E') && !exp) {
                    exp = true; pos++;
                    if (pos < n && (d.charAt(pos) == '-' || d.charAt(pos) == '+')) pos++;
                    continue;
                }
                break;
            }
            if (start == pos) { pos++; return 0; }
            return Double.parseDouble(d.substring(start, pos));
        }

        /** Endpoint-parameterised elliptical arc -> cubic Béziers (SVG spec F.6). */
        private static void arcTo(Path2D.Double p, double x1, double y1, double rx, double ry, double angle,
                                  boolean large, boolean sweep, double x2, double y2) {
            if (rx == 0 || ry == 0) { p.lineTo(x2, y2); return; }
            rx = Math.abs(rx); ry = Math.abs(ry);
            double phi = Math.toRadians(angle % 360);
            double cos = Math.cos(phi), sin = Math.sin(phi);
            double dx = (x1 - x2) / 2, dy = (y1 - y2) / 2;
            double x1p = cos * dx + sin * dy, y1p = -sin * dx + cos * dy;
            double lambda = (x1p * x1p) / (rx * rx) + (y1p * y1p) / (ry * ry);
            if (lambda > 1) { double s = Math.sqrt(lambda); rx *= s; ry *= s; }
            double num = rx * rx * ry * ry - rx * rx * y1p * y1p - ry * ry * x1p * x1p;
            double den = rx * rx * y1p * y1p + ry * ry * x1p * x1p;
            double coef = (large == sweep ? -1 : 1) * Math.sqrt(Math.max(0, num / den));
            double cxp = coef * (rx * y1p / ry), cyp = coef * -(ry * x1p / rx);
            double cx = cos * cxp - sin * cyp + (x1 + x2) / 2, cy = sin * cxp + cos * cyp + (y1 + y2) / 2;
            double t1 = Math.atan2((y1p - cyp) / ry, (x1p - cxp) / rx);
            double t2 = Math.atan2((-y1p - cyp) / ry, (-x1p - cxp) / rx);
            double dt = t2 - t1;
            if (sweep && dt < 0) dt += 2 * Math.PI;
            else if (!sweep && dt > 0) dt -= 2 * Math.PI;
            int segs = (int) Math.ceil(Math.abs(dt) / (Math.PI / 2));
            double step = dt / segs;
            double k = 4.0 / 3.0 * Math.tan(step / 4);
            double t = t1;
            for (int i = 0; i < segs; i++) {
                double c1 = Math.cos(t), s1 = Math.sin(t), c2 = Math.cos(t + step), s2 = Math.sin(t + step);
                double ex1 = c1 - k * s1, ey1 = s1 + k * c1;
                double ex2 = c2 + k * s2, ey2 = s2 - k * c2;
                p.curveTo(cx + rx * (cos * ex1) - ry * (sin * ey1), cy + rx * (sin * ex1) + ry * (cos * ey1),
                    cx + rx * (cos * ex2) - ry * (sin * ey2), cy + rx * (sin * ex2) + ry * (cos * ey2),
                    cx + rx * (cos * c2) - ry * (sin * s2), cy + rx * (sin * c2) + ry * (cos * s2));
                t += step;
            }
        }
    }
}
