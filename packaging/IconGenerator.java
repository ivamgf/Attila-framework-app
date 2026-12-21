import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Gera o ícone do Attila Framework App (ferramenta de desenvolvimento, não faz parte do app).
 *
 * <p>Uso, na raiz do projeto: {@code java packaging/IconGenerator.java}</p>
 *
 * <p>Saídas: {@code src/main/packaging/windows/attila.ico} (instalador e atalhos) e
 * {@code src/main/resources/br/ufsc/egc/attila/icons/attila-N.png} (ícone da janela).</p>
 */
public class IconGenerator {

    private static final Color BLUE_TOP = new Color(0x0B4DB8);
    private static final Color BLUE_BOTTOM = new Color(0x00206B);
    private static final Color YELLOW = new Color(0xFFD400);
    private static final int[] ICO_SIZES = {16, 24, 32, 48, 64, 128, 256};
    private static final int[] PNG_SIZES = {16, 32, 48, 64, 128, 256};

    public static void main(String[] args) throws IOException {
        Path ico = Path.of("src/main/packaging/windows/attila.ico");
        Path pngDir = Path.of("src/main/resources/br/ufsc/egc/attila/icons");
        Files.createDirectories(ico.getParent());
        Files.createDirectories(pngDir);

        List<byte[]> pngs = new ArrayList<>();
        for (int size : ICO_SIZES) {
            pngs.add(png(draw(size)));
        }
        writeIco(ico, ICO_SIZES, pngs);
        for (int size : PNG_SIZES) {
            ImageIO.write(draw(size), "png", pngDir.resolve("attila-" + size + ".png").toFile());
        }
        System.out.println("Ícones gerados: " + ico + " e " + pngDir);
    }

    /** Desenha o ícone: "A" amarelo com um olho, sobre quadrado azul arredondado. */
    static BufferedImage draw(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(size / 256.0, size / 256.0);

        // Fundo
        g.setPaint(new GradientPaint(0, 0, BLUE_TOP, 0, 256, BLUE_BOTTOM));
        g.fill(new RoundRectangle2D.Double(8, 8, 240, 240, 56, 56));

        // Letra "A" (geométrica, legível mesmo em 16 px)
        Path2D a = new Path2D.Double();
        a.moveTo(128, 34);
        a.lineTo(214, 222);
        a.lineTo(172, 222);
        a.lineTo(128, 118);
        a.lineTo(84, 222);
        a.lineTo(42, 222);
        a.closePath();
        g.setColor(YELLOW);
        g.fill(a);

        if (size >= 32) {
            // Olho no lugar da barra do "A": acessibilidade visual
            Path2D eye = new Path2D.Double();
            eye.moveTo(70, 180);
            eye.quadTo(128, 128, 186, 180);
            eye.quadTo(128, 232, 70, 180);
            eye.closePath();
            g.setColor(Color.WHITE);
            g.fill(eye);
            g.setColor(BLUE_BOTTOM);
            g.setStroke(new BasicStroke(6f));
            g.draw(eye);
            g.fill(new Ellipse2D.Double(108, 160, 40, 40));
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(130, 166, 11, 11));
        } else {
            // Em 16/24 px, uma barra simples mantém o "A" nítido
            g.setColor(YELLOW);
            g.fillRect(84, 160, 88, 30);
        }
        g.dispose();
        return img;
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
