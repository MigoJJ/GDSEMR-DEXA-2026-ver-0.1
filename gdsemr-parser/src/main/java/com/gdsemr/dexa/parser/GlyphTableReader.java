package com.gdsemr.dexa.parser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Reads fixed-font report tables by exact glyph reconstruction. A cell is returned only when the
 * known glyphs rebuild its pixels exactly; otherwise the cell is null and must be reviewed by a person.
 */
final class GlyphTableReader {

    private static final String RESOURCE = "/lunar-dpx-13.60.glyphs";
    private static final int INK_SUM_BELOW = 600;
    private static final int TOKEN_GAP = 4;

    record Glyph(char ch, boolean[][] bits) {
        int area() {
            int n = 0;
            for (boolean[] row : bits) for (boolean v : row) if (v) n++;
            return n;
        }
    }

    record Band(int y0, int y1) {
        int height() {
            return y1 - y0;
        }
    }

    private final List<Glyph> glyphs;

    private GlyphTableReader(List<Glyph> glyphs) {
        this.glyphs = glyphs.stream()
                .sorted(Comparator.comparingInt(Glyph::area).reversed().thenComparingInt(Glyph::ch))
                .toList();
    }

    static GlyphTableReader loadDefault() throws IOException {
        try (InputStream in = GlyphTableReader.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException("Missing glyph library " + RESOURCE);
            return new GlyphTableReader(parseGlyphs(new String(in.readAllBytes(), StandardCharsets.UTF_8)));
        }
    }

    static List<Glyph> parseGlyphs(String text) {
        List<Glyph> out = new ArrayList<>();
        char current = 0;
        List<String> rows = new ArrayList<>();
        for (String raw : text.split("\n")) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("# ")) continue;
            if (line.startsWith("glyph ")) {
                if (current != 0) out.add(toGlyph(current, rows));
                current = line.charAt(6);
                rows.clear();
            } else {
                rows.add(line);
            }
        }
        if (current != 0) out.add(toGlyph(current, rows));
        return out;
    }

    private static Glyph toGlyph(char ch, List<String> rows) {
        int h = rows.size();
        int w = rows.get(0).length();
        boolean[][] bits = new boolean[h][w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                bits[y][x] = rows.get(y).charAt(x) == '#';
            }
        }
        return new Glyph(ch, bits);
    }

    /** Ink where R+G+B is below the threshold (mean channel value under 200). */
    static boolean[][] inkMask(int rows, int cols, int samplesPerPixel, byte[] pixels) {
        boolean[][] ink = new boolean[rows][cols];
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < cols; x++) {
                int i = (y * cols + x) * samplesPerPixel;
                int sum = (pixels[i] & 0xFF) + (pixels[i + 1] & 0xFF) + (pixels[i + 2] & 0xFF);
                ink[y][x] = sum < INK_SUM_BELOW;
            }
        }
        return ink;
    }

    /** Horizontal text bands (rows containing ink) inside the box. */
    static List<Band> textBands(boolean[][] ink, int x0, int y0, int x1, int y1) {
        List<Band> bands = new ArrayList<>();
        int y = y0;
        while (y < y1) {
            if (rowHasInk(ink, y, x0, x1)) {
                int start = y;
                while (y < y1 && rowHasInk(ink, y, x0, x1)) y++;
                bands.add(new Band(start, y));
            } else {
                y++;
            }
        }
        return bands;
    }

    private static boolean rowHasInk(boolean[][] ink, int y, int x0, int x1) {
        for (int x = x0; x < x1; x++) if (ink[y][x]) return true;
        return false;
    }

    /**
     * Splits a band into value tokens. Each token is a horizontal run of ink; blank gaps of at least
     * TOKEN_GAP columns separate tokens. Returns [start, end) column pairs relative to x0.
     */
    static List<int[]> tokens(boolean[][] ink, Band band, int x0, int x1) {
        int w = x1 - x0;
        boolean[] colInk = new boolean[w];
        for (int x = 0; x < w; x++) {
            for (int y = band.y0(); y < band.y1(); y++) {
                if (ink[y][x0 + x]) {
                    colInk[x] = true;
                    break;
                }
            }
        }
        List<int[]> out = new ArrayList<>();
        int x = 0;
        while (x < w) {
            if (colInk[x]) {
                int s = x;
                int e = x;
                while (x < w) {
                    if (colInk[x]) {
                        e = x;
                        x++;
                    } else if (x - e < TOKEN_GAP) {
                        x++;
                    } else {
                        break;
                    }
                }
                out.add(new int[]{s, e + 1});
            } else {
                x++;
            }
        }
        return out;
    }

    /** Cell bitmap for one token, restricted to the band's rows. */
    static boolean[][] crop(boolean[][] ink, Band band, int x0, int s, int e) {
        int h = band.height();
        boolean[][] tok = new boolean[h][e - s];
        for (int y = 0; y < h; y++) {
            for (int x = s; x < e; x++) {
                tok[y][x - s] = ink[band.y0() + y][x0 + x];
            }
        }
        return tok;
    }

    /** Decodes a token into characters, or null if the glyphs cannot rebuild it exactly. */
    String decode(boolean[][] tok) {
        int h = tok.length;
        int w = tok[0].length;
        return search(tok, new boolean[h][w], 0, "");
    }

    private String search(boolean[][] tok, boolean[][] canvas, int x, String out) {
        int h = tok.length;
        int w = tok[0].length;
        while (x < w && !uncoveredInColumn(tok, canvas, x)) x++;
        if (x >= w) return sameBitmap(canvas, tok) ? out : null;

        for (Glyph g : glyphs) {
            int gh = g.bits().length;
            int gw = g.bits()[0].length;
            for (int x0 : new int[]{x, x - 1}) {
                if (x0 < 0 || x0 + gw > w || x - x0 >= gw) continue;
                for (int dy = 0; dy <= h - gh; dy++) {
                    if (!fitsInside(tok, g, dy, x0) || !addsInkAt(tok, canvas, g, dy, x0, x)) continue;
                    boolean[][] next = copy(canvas);
                    stamp(next, g, dy, x0);
                    if (columnsMatch(next, tok, x0 + 1)) {
                        String r = search(tok, next, x0 + 1, out + g.ch());
                        if (r != null) return r;
                    }
                }
            }
        }
        return null;
    }

    private static boolean uncoveredInColumn(boolean[][] tok, boolean[][] canvas, int x) {
        for (int y = 0; y < tok.length; y++) {
            if (tok[y][x] && !canvas[y][x]) return true;
        }
        return false;
    }

    private static boolean fitsInside(boolean[][] tok, Glyph g, int dy, int x0) {
        boolean[][] bits = g.bits();
        for (int ty = 0; ty < bits.length; ty++) {
            for (int tx = 0; tx < bits[0].length; tx++) {
                if (bits[ty][tx] && !tok[dy + ty][x0 + tx]) return false;
            }
        }
        return true;
    }

    private static boolean addsInkAt(boolean[][] tok, boolean[][] canvas, Glyph g, int dy, int x0, int x) {
        boolean[][] bits = g.bits();
        for (int ty = 0; ty < bits.length; ty++) {
            if (bits[ty][x - x0] && tok[dy + ty][x] && !canvas[dy + ty][x]) return true;
        }
        return false;
    }

    private static void stamp(boolean[][] canvas, Glyph g, int dy, int x0) {
        boolean[][] bits = g.bits();
        for (int ty = 0; ty < bits.length; ty++) {
            for (int tx = 0; tx < bits[0].length; tx++) {
                if (bits[ty][tx]) canvas[dy + ty][x0 + tx] = true;
            }
        }
    }

    private static boolean columnsMatch(boolean[][] a, boolean[][] b, int cols) {
        for (int y = 0; y < a.length; y++) {
            for (int x = 0; x < cols; x++) {
                if (a[y][x] != b[y][x]) return false;
            }
        }
        return true;
    }

    private static boolean sameBitmap(boolean[][] a, boolean[][] b) {
        return columnsMatch(a, b, a[0].length);
    }

    private static boolean[][] copy(boolean[][] src) {
        boolean[][] dst = new boolean[src.length][];
        for (int y = 0; y < src.length; y++) dst[y] = src[y].clone();
        return dst;
    }
}
