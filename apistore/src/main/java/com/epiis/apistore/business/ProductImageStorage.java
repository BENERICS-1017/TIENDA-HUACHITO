package com.epiis.apistore.business;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProductImageStorage {
  private static final long MAX_BYTES = 5 * 1024 * 1024;
  private static final long MAX_PIXELS = 20_000_000;
  private final Path directory;

  public ProductImageStorage(
      @Value("${PRODUCT_IMAGE_DIR:./data/product-images}") String directory) {
    this.directory = Path.of(directory).toAbsolutePath().normalize();
    try {
      Files.createDirectories(this.directory);
    } catch (IOException e) {
      throw new IllegalStateException("No se pudo preparar el almacenamiento de imágenes.", e);
    }
  }

  public String save(String productId, MultipartFile file) {
    if (file == null || file.isEmpty())
      throw new IllegalArgumentException("Selecciona una imagen.");
    if (file.getSize() > MAX_BYTES)
      throw new IllegalArgumentException("La imagen debe pesar como máximo 5 MB.");

    String filename;
    try {
      filename = UUID.fromString(productId) + ".jpg";
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException("Producto inválido.", e);
    }

    try (ImageInputStream input = ImageIO.createImageInputStream(file.getInputStream())) {
      if (input == null) throw new IllegalArgumentException("El archivo no es una imagen válida.");
      Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
      if (!readers.hasNext())
        throw new IllegalArgumentException("El archivo no es una imagen válida.");

      ImageReader reader = readers.next();
      try {
        reader.setInput(input, true, true);
        int width = reader.getWidth(0);
        int height = reader.getHeight(0);
        if (width <= 0 || height <= 0 || (long) width * height > MAX_PIXELS)
          throw new IllegalArgumentException("La imagen supera la resolución permitida.");

        String format = reader.getFormatName().toLowerCase(Locale.ROOT);
        if (!format.equals("png") && !format.equals("jpeg") && !format.equals("jpg"))
          throw new IllegalArgumentException("Solo se permiten imágenes PNG o JPG.");

        BufferedImage image = reader.read(0);
        if (image == null) throw new IllegalArgumentException("El archivo no es una imagen válida.");
        Path destination = directory.resolve(filename);
        BufferedImage normalized = toJpeg(image);
        Path temporary = directory.resolve(UUID.randomUUID() + ".tmp");
        try {
          if (!ImageIO.write(normalized, "jpg", temporary.toFile()))
            throw new IllegalStateException("No se pudo procesar la imagen.");
          Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
        } finally {
          Files.deleteIfExists(temporary);
        }
        return filename;
      } finally {
        reader.dispose();
      }
    } catch (IOException e) {
      throw new IllegalStateException("No se pudo guardar la imagen.", e);
    }
  }

  public String resourceLocation() {
    return directory.toUri().toString();
  }

  private BufferedImage toJpeg(BufferedImage source) {
    var jpeg = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
    Graphics2D graphics = jpeg.createGraphics();
    graphics.setColor(Color.WHITE);
    graphics.fillRect(0, 0, jpeg.getWidth(), jpeg.getHeight());
    graphics.drawImage(source, 0, 0, null);
    graphics.dispose();
    return jpeg;
  }
}
