package com.example.pdf2img;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link PdfToImage#convert(Path, Path)} 的单元测试。
 *
 * <p>测试用的 PDF 由 PDFBox 现场生成，不依赖任何外部资源文件。
 */
class PdfToImageTest {

    /** 300 DPI 下 1 pt 对应的像素数 */
    private static final double PIXELS_PER_POINT = 300.0 / 72.0;

    @TempDir
    Path tempDir;

    @Test
    void convertsMultiPagePdfToPng() throws IOException {
        // 两页：第一页 200x100，第二页 100x100，用于验证宽度取最大值与窄页居中留白
        Path pdf = createPdf("input.pdf", 200, 100, 100, 100);
        Path output = tempDir.resolve("output.png");

        PdfToImage.convert(pdf, output);

        assertTrue(Files.isRegularFile(output), "应生成 PNG 文件");
        try (InputStream in = Files.newInputStream(output)) {
            byte[] header = in.readNBytes(8);
            assertArrayEquals(
                    new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'},
                    header,
                    "输出应为合法 PNG");
        }

        BufferedImage image = ImageIO.read(output.toFile());
        assertNotNull(image);
        // 宽度取最宽页（200pt），高度为两页之和（100pt + 100pt）
        assertEquals(200 * PIXELS_PER_POINT, image.getWidth(), 3);
        assertEquals(200 * PIXELS_PER_POINT, image.getHeight(), 3);

        // 第一页铺满宽度，左上角为页面内容（黑色）
        assertColor(Color.BLACK, image.getRGB(0, 0));
        // 第二页较窄且水平居中，左下角应为白色填充
        assertColor(Color.WHITE, image.getRGB(0, image.getHeight() - 1));
        // 第二页中心位置为内容（黑色）
        assertColor(Color.BLACK, image.getRGB(image.getWidth() / 2, image.getHeight() - 1));
    }

    @Test
    void convertsSinglePagePdfToJpeg() throws IOException {
        Path pdf = createPdf("input.pdf", 120, 60);
        Path output = tempDir.resolve("output.jpg");

        PdfToImage.convert(pdf, output);

        assertTrue(Files.isRegularFile(output), "应生成 JPEG 文件");
        byte[] bytes = Files.readAllBytes(output);
        assertTrue(bytes.length > 2, "JPEG 文件不应为空");
        // JPEG 以 SOI 标记 0xFF 0xD8 开头
        assertEquals((byte) 0xFF, bytes[0]);
        assertEquals((byte) 0xD8, bytes[1]);

        BufferedImage image = ImageIO.read(output.toFile());
        assertNotNull(image);
        assertEquals(120 * PIXELS_PER_POINT, image.getWidth(), 3);
        assertEquals(60 * PIXELS_PER_POINT, image.getHeight(), 3);
    }

    @Test
    void acceptsJpegExtensionCaseInsensitively() throws IOException {
        Path pdf = createPdf("input.pdf", 50, 50);
        Path output = tempDir.resolve("output.JPEG");

        PdfToImage.convert(pdf, output);

        assertTrue(Files.isRegularFile(output));
    }

    @Test
    void createsMissingOutputDirectories() throws IOException {
        Path pdf = createPdf("input.pdf", 50, 50);
        Path output = tempDir.resolve("nested/deep/dir/output.png");
        assertFalse(Files.exists(output.getParent()));

        PdfToImage.convert(pdf, output);

        assertTrue(Files.isRegularFile(output), "应自动创建输出目录并写出文件");
    }

    @Test
    void throwsWhenPdfDoesNotExist() {
        Path missing = tempDir.resolve("missing.pdf");
        Path output = tempDir.resolve("output.png");

        IOException ex = assertThrows(IOException.class, () -> PdfToImage.convert(missing, output));
        assertTrue(ex.getMessage().contains("不存在"), "错误信息应说明文件不存在: " + ex.getMessage());
        assertFalse(Files.exists(output), "失败时不应产生输出文件");
    }

    @Test
    void throwsForUnsupportedOutputFormat() throws IOException {
        Path pdf = createPdf("input.pdf", 50, 50);
        Path output = tempDir.resolve("output.gif");

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class, () -> PdfToImage.convert(pdf, output));
        assertTrue(ex.getMessage().contains("gif"), "错误信息应包含不支持的格式: " + ex.getMessage());
    }

    @Test
    void throwsForOutputWithoutExtension() throws IOException {
        Path pdf = createPdf("input.pdf", 50, 50);
        Path output = tempDir.resolve("output");

        assertThrows(IllegalArgumentException.class, () -> PdfToImage.convert(pdf, output));
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    /** 生成一个纯黑色页面的 PDF；{@code sizes} 为每页的宽高（单位 pt），按 宽、高 成对传入。 */
    private Path createPdf(String fileName, int... sizes) throws IOException {
        Path path = tempDir.resolve(fileName);
        try (PDDocument document = new PDDocument()) {
            for (int i = 0; i < sizes.length; i += 2) {
                PDPage page = new PDPage(new PDRectangle(sizes[i], sizes[i + 1]));
                document.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    content.setNonStrokingColor(Color.BLACK);
                    content.addRect(0, 0, sizes[i], sizes[i + 1]);
                    content.fill();
                }
            }
            document.save(path.toFile());
        }
        return path;
    }

    private static void assertColor(Color expected, int actualRgb) {
        Color actual = new Color(actualRgb);
        // 允许少量渲染误差
        assertEquals(expected.getRed(), actual.getRed(), 8);
        assertEquals(expected.getGreen(), actual.getGreen(), 8);
        assertEquals(expected.getBlue(), actual.getBlue(), 8);
    }
}
