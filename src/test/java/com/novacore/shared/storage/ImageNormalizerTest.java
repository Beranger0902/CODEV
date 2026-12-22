package com.novacore.shared.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

class ImageNormalizerTest {

	private static ImageNormalizer.Normalized normalize(byte[] input) {
		return ImageNormalizer.normalize(input, 512);
	}

	private static byte[] image(int width, int height, int type, String format) throws IOException {
		BufferedImage img = new BufferedImage(width, height, type);
		Graphics2D g = img.createGraphics();
		g.setColor(Color.ORANGE);
		g.fillRect(0, 0, width, height);
		g.dispose();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(img, format, out);
		return out.toByteArray();
	}

	@Test
	void largeJpegIsResizedAndStaysJpeg() throws IOException {
		ImageNormalizer.Normalized result = normalize(image(1600, 1200, BufferedImage.TYPE_INT_RGB, "jpeg"));
		BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(result.content()));
		assertThat(result.extension()).isEqualTo("jpg");
		assertThat(result.width()).isEqualTo(512);
		assertThat(decoded.getWidth()).isEqualTo(512);
		assertThat(decoded.getHeight()).isEqualTo(384);
	}

	@Test
	void transparentPngStaysPngAndSmallImagesAreNotEnlarged() throws IOException {
		ImageNormalizer.Normalized result = normalize(image(200, 100, BufferedImage.TYPE_INT_ARGB, "png"));
		BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(result.content()));
		assertThat(result.extension()).isEqualTo("png");
		assertThat(decoded.getWidth()).isEqualTo(200);
		assertThat(decoded.getColorModel().hasAlpha()).isTrue();
	}

	@Test
	void typeIsCheckedOnContentNotOnName() {
		byte[] svg = "<svg xmlns='http://www.w3.org/2000/svg'><script>alert(1)</script></svg>"
			.getBytes(StandardCharsets.UTF_8);
		assertThatThrownBy(() -> normalize(svg)).hasFieldOrPropertyWithValue("code", "UNSUPPORTED_IMAGE");
	}

	@Test
	void corruptedImageIsRejected() {
		byte[] fakeJpeg = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x01, 0x02, 0x03, 0x04 };
		assertThatThrownBy(() -> normalize(fakeJpeg)).hasFieldOrPropertyWithValue("code", "INVALID_IMAGE");
	}

	@Test
	void tinyEmptyAndOversizedFilesAreRejected() throws IOException {
		assertThatThrownBy(() -> normalize(image(16, 16, BufferedImage.TYPE_INT_RGB, "png")))
			.hasFieldOrPropertyWithValue("code", "IMAGE_TOO_SMALL");
		assertThatThrownBy(() -> normalize(new byte[0])).hasFieldOrPropertyWithValue("code", "INVALID_IMAGE");
		assertThatThrownBy(() -> normalize(new byte[ImageNormalizer.MAX_BYTES + 1]))
			.hasFieldOrPropertyWithValue("code", "FILE_TOO_LARGE");
	}

}
