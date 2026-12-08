# pdf-to-image

将多页 PDF 的所有页面按顺序纵向拼接成一张长图，基于 [Apache PDFBox](https://pdfbox.apache.org/) 渲染。

## 特性

- 逐页渲染后纵向拼接为一张图片，宽度取最宽页，窄页水平居中，空白处填充白色
- 支持输出 `jpg` / `jpeg`（有损，可调画质）与 `png`（无损）
- 自动创建输出目录
- 输出超大时给出明确错误，提示降低 DPI 或拆分 PDF
- 打包为可直接运行的 fat jar（`maven-shade-plugin` 内置主类与依赖）

## 环境要求

- JDK 25 及以上
- Maven 3.6+

## 构建

```bash
mvn clean package
```

产物位于 `target/pdf-to-image-1.0.0.jar`。

## 测试

```bash
mvn test
```

测试使用 JUnit 5，并借助 PDFBox 现场生成 PDF，无需外层输入文件。

## 使用

```bash
java -jar target/pdf-to-image-1.0.0.jar <pdf输入路径> <图片输出路径>
```

示例：

```bash
# 输出 JPEG
java -jar target/pdf-to-image-1.0.0.jar input.pdf output.jpg

# 输出 PNG
java -jar target/pdf-to-image-1.0.0.jar input.pdf output.png
```

参数说明：

| 参数 | 说明 |
| --- | --- |
| `pdf输入路径` | 待转换的 PDF 文件 |
| `图片输出路径` | 图片输出路径，扩展名决定格式，支持 `jpg` / `jpeg` / `png` |

## 在代码中调用

```java
import com.example.pdf2img.PdfToImage;
import java.nio.file.Path;

PdfToImage.convert(Path.of("input.pdf"), Path.of("output.jpg"));
```

`convert` 在失败时抛出 `IOException`；输出格式不支持时抛出 `IllegalArgumentException`。

## 可调参数

参数定义在 [PdfToImage.java](src/main/java/com/example/pdf2img/PdfToImage.java) 顶部的常量中：

| 常量 | 默认值 | 说明 |
| --- | --- | --- |
| `RENDER_DPI` | `300` | 每页渲染分辨率。页数较多时可调低以降低内存占用和输出体积，建议 72 ~ 300 |
| `QUALITY` | `1.0f` | JPEG 压缩质量，范围 0 ~ 1；`1` 为最高质量（仍有损），PNG 忽略此参数 |

## 注意事项

- 高 DPI + 多页 PDF 会产生较大的内存占用与输出文件，必要时通过 `-Xmx` 调整 JVM 堆大小
- 合并后的图片尺寸上限受 `Integer.MAX_VALUE` 约束，超出时会提示降低 `RENDER_DPI` 或拆分 PDF

## 许可证

本项目基于 [Apache License 2.0](LICENSE) 开源。
