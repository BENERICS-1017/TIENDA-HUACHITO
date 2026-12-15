package com.epiis.apistore.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import javax.imageio.ImageIO;
import java.nio.file.Path;

class ProductImageStorageTest {
  @TempDir Path directory;

  @Test
  void storesAValidatedPngAndReturnsItsSafeFilename() throws Exception {
    var bytes = new ByteArrayOutputStream();
    ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB), "png", bytes);
    var storage = new ProductImageStorage(directory.toString());
    String productId = "96cf3468-7f38-47f3-9155-e933b1b8c386";

    String filename =
        storage.save(
            productId,
            new MockMultipartFile("image", "product.png", "image/png", bytes.toByteArray()));

    assertEquals(productId + ".jpg", filename);
    assertTrue(Files.isRegularFile(directory.resolve(filename)));
  }

  @Test
  void rejectsUnsupportedImageFormats() throws Exception {
    var bytes = new ByteArrayOutputStream();
    ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "gif", bytes);
    var storage = new ProductImageStorage(directory.toString());
    String productId = "96cf3468-7f38-47f3-9155-e933b1b8c386";

    var error =
        assertThrows(
            IllegalArgumentException.class,
            () ->
                storage.save(
                    productId,
                    new MockMultipartFile(
                        "image", "product.gif", "image/gif", bytes.toByteArray())));

    assertEquals("Solo se permiten imágenes PNG o JPG.", error.getMessage());
  }
}
