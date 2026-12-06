package com.example.pdf2img;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Locale;

/**
 * 将一个多页 PDF 的全部页面按顺序纵向拼接成一张图片。
 *
 * <p>两个参数：
 * <ol>
 *   <li>{@code pdfPath}   PDF 输入路径</li>
 *   <li>{@code imagePath} 图片输出路径，扩展名支持 jpg / jpeg / png</li>
 * </ol>
 *
 * <p>渲染分辨率见常量 {@code RENDER_DPI}，JPEG 画质见常量 {@code QUALITY}。
 */
public final class PdfToImage {

    /** 每页渲染分辨率（DPI）；页数很多时可调低以降低内存占用和输出体积，建议范围 72 ~ 300 */
    private static final int RENDER_DPI = 300;

    /** JPEG 压缩强度，[0~1]：1 = 最高质量（仍有损），0 = 最大压缩；PNG 为无损格式，忽略该参数 */
    private static final float QUALITY = 1.0f;

    private PdfToImage() {
    }

    public static void convert(Path pdfPath, Path imagePath) throws IOException {
        if (!Files.isRegularFile(pdfPath)) {
            throw new IOException("PDF 文件不存在: " + pdfPath);
        }

        BufferedImage merged;
        try (PDDocument document = Loader.loadPDF(pdfPath.toFile())) {
            merged = renderAllPages(document);
        }

        Path parent = imagePath.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        writeImage(merged, imagePath);
    }

    private static BufferedImage renderAllPages(PDDocument document) throws IOException {
        int pageCount = document.getNumberOfPages();
        PDFRenderer renderer = new PDFRenderer(document);
        BufferedImage[] pages = new BufferedImage[pageCount];

        int width = 0;
        long height = 0;
        for (int i = 0; i < pageCount; i++) {
            BufferedImage page = renderer.renderImageWithDPI(i, RENDER_DPI, ImageType.RGB);
            pages[i] = page;
            width = Math.max(width, page.getWidth());
            height += page.getHeight();
        }
        if (height > Integer.MAX_VALUE || width * height > Integer.MAX_VALUE) {
            throw new IOException("合并后的图片过大（" + width + "x" + height + "），请降低 RENDER_DPI 或拆分 PDF");
        }

        BufferedImage merged = new BufferedImage(width, (int) height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = merged.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, (int) height);
        int y = 0;
        for (BufferedImage page : pages) {
            g.drawImage(page, (width - page.getWidth()) / 2, y, null);
            y += page.getHeight();
        }
        g.dispose();
        return merged;
    }

    private static void writeImage(BufferedImage image, Path path) throws IOException {
        String format = extensionOf(path);
        if (format.equalsIgnoreCase("jpg") || format.equalsIgnoreCase("jpeg")) {
            writeJpeg(image, path);
        } else if (format.equalsIgnoreCase("png")) {
            try (OutputStream out = Files.newOutputStream(path)) {
                if (!ImageIO.write(image, "png", out)) {
                    throw new IOException("无法写出图片: " + path);
                }
            }
        } else {
            throw new IllegalArgumentException("不支持的图片格式: " + format + "，请使用 jpg/jpeg/png");
        }
    }

    private static void writeJpeg(BufferedImage image, Path path) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IOException("当前 JDK 不支持 JPEG 编码");
        }
        ImageWriter writer = writers.next();
        try (OutputStream out = Files.newOutputStream(path);
             ImageOutputStream imageOut = ImageIO.createImageOutputStream(out)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(QUALITY);
            writer.setOutput(imageOut);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
    }

    private static String extensionOf(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public static void main(String[] args) {
        if (args.length != 2) {
            System.err.println("用法: java -jar pdf-to-image.jar <pdf输入路径> <图片输出路径>");
            System.err.println("示例: java -jar pdf-to-image.jar in.pdf out.jpg");
            System.exit(1);
        }

        Path pdfPath = Path.of(args[0]);
        Path imagePath = Path.of(args[1]);

        try {
            convert(pdfPath, imagePath);
            System.out.printf("已生成: %s (%d 字节)%n", imagePath.toAbsolutePath(), Files.size(imagePath));
        } catch (Exception e) {
            System.err.println("转换失败: " + e.getMessage());
            System.exit(1);
        }
    }
}
