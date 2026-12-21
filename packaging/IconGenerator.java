import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Gera o ícone do Attila Framework App a partir do pássaro do design system (Figma "Design System
 * Attila", página Brand Icons). Ferramenta de desenvolvimento; não faz parte do app.
 *
 * <p>Uso, na raiz do projeto: {@code java packaging/IconGenerator.java}</p>
 *
 * <p>Entrada: {@code packaging/attila-bird-source.jpeg} (imagem original do design system).
 * O fundo cinza é removido (transparente), o pássaro é recortado, centralizado e redimensionado.</p>
 *
 * <p>Saídas: {@code src/main/packaging/windows/attila.ico} (instalador e atalhos) e
 * {@code src/main/resources/br/ufsc/egc/attila/icons/attila-N.png} (ícone da janela).</p>
 */
public class IconGenerator {

    private static final Path SOURCE = Path.of("packaging/attila-bird-source.jpeg");
    private static final int[] ICO_SIZES = {16, 24, 32, 48, 64, 128, 256};
    private static final int[] PNG_SIZES = {16, 32, 48, 64, 128, 256};
    /** Distância de cor até a qual o pixel é considerado fundo. */
    private static final double BG_TOLERANCE = 70;
    /** Faixa de transição (borda suavizada) acima da tolerância. */
    private static final double EDGE = 90;
    /** Margem em volta do pássaro, em fração do lado do ícone. */
    private static final double PADDING = 0.04;

    public static void main(String[] args) throws IOException {
        BufferedImage bird = extractBird(ImageIO.read(SOURCE.toFile()));
        Path ico = Path.of("src/main/packaging/windows/attila.ico");
        Path pngDir = Path.of("src/main/resources/br/ufsc/egc/attila/icons");
        Files.createDirectories(ico.getParent());
        Files.createDirectories(pngDir);

        List<byte[]> pngs = new ArrayList<>();
        for (int size : ICO_SIZES) {
            pngs.add(png(icon(bird, size)));
        }
        writeIco(ico, ICO_SIZES, pngs);
        for (int size : PNG_SIZES) {
            ImageIO.write(icon(bird, size), "png", pngDir.resolve("attila-" + size + ".png").toFile());
        }
        System.out.println("Ícones gerados: " + ico + " e " + pngDir);
    }

    /**
     * Remove o fundo e devolve só o pássaro, recortado. O fundo é o que se alcança a partir das
     * bordas com cor próxima à do canto; do que sobra, fica o maior componente (o pássaro), o que
     * descarta o filete laranja da borda da imagem original. O olho branco, cercado de preto, é
     * preservado.
     */
    static BufferedImage extractBird(BufferedImage src) {
        int w = src.getWidth();
        int h = src.getHeight();
        int bg = src.getRGB(w / 2, 5);

        // 1. Fundo: preenchimento a partir das bordas
        boolean[] background = new boolean[w * h];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int x = 0; x < w; x++) {
            seed(src, bg, background, queue, x, 0);
            seed(src, bg, background, queue, x, h - 1);
        }
        for (int y = 0; y < h; y++) {
            seed(src, bg, background, queue, 0, y);
            seed(src, bg, background, queue, w - 1, y);
        }
        while (!queue.isEmpty()) {
            int p = queue.poll();
            int x = p % w;
            int y = p / w;
            seed(src, bg, background, queue, x + 1, y);
            seed(src, bg, background, queue, x - 1, y);
            seed(src, bg, background, queue, x, y + 1);
            seed(src, bg, background, queue, x, y - 1);
        }

        // 2. Maior componente que não é fundo = pássaro
        int[] label = new int[w * h];
        int best = 0;
        int bestSize = 0;
        int next = 0;
        for (int i = 0; i < w * h; i++) {
            if (background[i] || label[i] != 0) {
                continue;
            }
            next++;
            int size = 0;
            queue.add(i);
            label[i] = next;
            while (!queue.isEmpty()) {
                int p = queue.poll();
                size++;
                int x = p % w;
                int y = p / w;
                int[][] nb = {{x + 1, y}, {x - 1, y}, {x, y + 1}, {x, y - 1}};
                for (int[] n : nb) {
                    if (n[0] >= 0 && n[1] >= 0 && n[0] < w && n[1] < h) {
                        int j = n[1] * w + n[0];
                        if (!background[j] && label[j] == 0) {
                            label[j] = next;
                            queue.add(j);
                        }
                    }
                }
            }
            if (size > bestSize) {
                bestSize = size;
                best = next;
            }
        }

        // 3. Recorte com borda suavizada (retira a mistura com o fundo cinza)
        int minX = w, minY = h, maxX = 0, maxY = 0;
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int br = (bg >> 16) & 0xFF, bgG = (bg >> 8) & 0xFF, bb = bg & 0xFF;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                if (label[i] != best) {
                    continue;
                }
                int c = src.getRGB(x, y);
                double d = distance(c, bg);
                boolean edge = touchesBackground(background, w, h, x, y);
                double a = edge ? Math.min(1, Math.max(0, (d - BG_TOLERANCE) / EDGE)) : 1;
                if (a <= 0.02) {
                    continue;
                }
                int r = unblend((c >> 16) & 0xFF, br, a);
                int g = unblend((c >> 8) & 0xFF, bgG, a);
                int b = unblend(c & 0xFF, bb, a);
                out.setRGB(x, y, ((int) Math.round(a * 255) << 24) | (r << 16) | (g << 8) | b);
                minX = Math.min(minX, x);
                minY = Math.min(minY, y);
                maxX = Math.max(maxX, x);
                maxY = Math.max(maxY, y);
            }
        }
        return out.getSubimage(minX, minY, maxX - minX + 1, maxY - minY + 1);
    }

    private static void seed(BufferedImage src, int bg, boolean[] background, ArrayDeque<Integer> queue, int x, int y) {
        int w = src.getWidth();
        if (x < 0 || y < 0 || x >= w || y >= src.getHeight()) {
            return;
        }
        int i = y * w + x;
        if (!background[i] && distance(src.getRGB(x, y), bg) <= BG_TOLERANCE) {
            background[i] = true;
            queue.add(i);
        }
    }

    private static boolean touchesBackground(boolean[] background, int w, int h, int x, int y) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                int nx = x + dx;
                int ny = y + dy;
                if (nx >= 0 && ny >= 0 && nx < w && ny < h && background[ny * w + nx]) {
                    return true;
                }
            }
        }
        return false;
    }

    private static double distance(int c1, int c2) {
        int dr = ((c1 >> 16) & 0xFF) - ((c2 >> 16) & 0xFF);
        int dg = ((c1 >> 8) & 0xFF) - ((c2 >> 8) & 0xFF);
        int db = (c1 & 0xFF) - (c2 & 0xFF);
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }

    /** Cor original de um pixel que foi misturado ao fundo com opacidade {@code a}. */
    private static int unblend(int c, int bg, double a) {
        return (int) Math.max(0, Math.min(255, Math.round((c - (1 - a) * bg) / a)));
    }

    /** Ícone quadrado com o pássaro centralizado, em fundo transparente. */
    static BufferedImage icon(BufferedImage bird, int size) {
        double avail = size * (1 - 2 * PADDING);
        double scale = Math.min(avail / bird.getWidth(), avail / bird.getHeight());
        int tw = Math.max(1, (int) Math.round(bird.getWidth() * scale));
        int th = Math.max(1, (int) Math.round(bird.getHeight() * scale));
        BufferedImage scaled = resize(bird, tw, th);
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.drawImage(scaled, (size - tw) / 2, (size - th) / 2, null);
        g.dispose();
        return img;
    }

    /** Redução em etapas (metade por vez) para manter a nitidez nos tamanhos pequenos. */
    private static BufferedImage resize(BufferedImage src, int tw, int th) {
        BufferedImage cur = src;
        int w = src.getWidth();
        int h = src.getHeight();
        do {
            w = Math.max(tw, w / 2);
            h = Math.max(th, h / 2);
            if (tw > cur.getWidth()) {
                w = tw;
                h = th;
            }
            BufferedImage step = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = step.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(cur, 0, 0, w, h, null);
            g.dispose();
            cur = step;
        } while (w != tw || h != th);
        return cur;
    }

    private static byte[] png(BufferedImage img) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    /** Arquivo ICO com imagens PNG embutidas (aceito pelo Windows Vista ou mais novo). */
    private static void writeIco(Path file, int[] sizes, List<byte[]> pngs) throws IOException {
        try (OutputStream os = Files.newOutputStream(file); DataOutputStream out = new DataOutputStream(os)) {
            writeShort(out, 0);
            writeShort(out, 1);
            writeShort(out, sizes.length);
            int offset = 6 + 16 * sizes.length;
            for (int i = 0; i < sizes.length; i++) {
                int s = sizes[i] >= 256 ? 0 : sizes[i];
                out.writeByte(s);
                out.writeByte(s);
                out.writeByte(0);
                out.writeByte(0);
                writeShort(out, 1);
                writeShort(out, 32);
                writeInt(out, pngs.get(i).length);
                writeInt(out, offset);
                offset += pngs.get(i).length;
            }
            for (byte[] p : pngs) {
                out.write(p);
            }
        }
    }

    private static void writeShort(DataOutputStream out, int v) throws IOException {
        out.writeByte(v & 0xFF);
        out.writeByte((v >> 8) & 0xFF);
    }

    private static void writeInt(DataOutputStream out, int v) throws IOException {
        writeShort(out, v & 0xFFFF);
        writeShort(out, (v >> 16) & 0xFFFF);
    }
}
