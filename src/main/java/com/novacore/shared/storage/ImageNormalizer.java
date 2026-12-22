package com.novacore.shared.storage;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

import com.novacore.shared.error.ApiException;

/**
 * Contrôle et normalise une image téléversée (photo de profil, image d'une publication) — complément §25 :
 * type et taille des fichiers téléversés.
 * <ul>
 * <li>le type est reconnu aux premiers octets (PNG ou JPEG), jamais au nom ni à l'en-tête fourni ;</li>
 * <li>les dimensions sont lues avant le décodage, pour refuser les « bombes » de décompression ;</li>
 * <li>l'image est redessinée et réencodée : les métadonnées (position GPS, appareil) disparaissent et
 * tout contenu caché est éliminé ; elle est réduite à la taille demandée.</li>
 * </ul>
 */
public final class ImageNormalizer {

	public static final int MAX_BYTES = 2 * 1024 * 1024;

	private static final int MIN_SIDE = 32;

	private static final long MAX_PIXELS = 6000L * 6000L;

	private ImageNormalizer() {
	}

	/** Image réencodée : extension « png » (si transparente) ou « jpg », et dimensions finales. */
	public record Normalized(byte[] content, String extension, int width, int height) {
	}

	/** @param maxSide plus grand côté autorisé : l'image est réduite au besoin, jamais agrandie */
	public static Normalized normalize(byte[] input, int maxSide) {
		if (input == null || input.length == 0) {
			throw ApiException.badRequest("INVALID_IMAGE", "Aucun fichier reçu.");
		}
		if (input.length > MAX_BYTES) {
			throw ApiException.badRequest("FILE_TOO_LARGE", "L'image est trop volumineuse (2 Mo maximum).");
		}
		if (!isPng(input) && !isJpeg(input)) {
			throw ApiException.badRequest("UNSUPPORTED_IMAGE", "Formats acceptés : JPEG ou PNG.");
		}
		BufferedImage source = read(input);
		BufferedImage scaled = scale(source, maxSide);
		boolean alpha = source.getColorModel().hasAlpha();
		byte[] content = alpha ? writePng(scaled) : writeJpeg(scaled);
		return new Normalized(content, alpha ? "png" : "jpg", scaled.getWidth(), scaled.getHeight());
	}

	private static BufferedImage read(byte[] input) {
		try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(input))) {
			Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
			if (!readers.hasNext()) {
				throw invalid();
			}
			ImageReader reader = readers.next();
			try {
				reader.setInput(stream, true, true);
				int width = reader.getWidth(0);
				int height = reader.getHeight(0);
				if ((long) width * height > MAX_PIXELS) {
					throw ApiException.badRequest("IMAGE_TOO_LARGE", "Image trop grande (6000 × 6000 pixels au plus).");
				}
				if (width < MIN_SIDE || height < MIN_SIDE) {
					throw ApiException.badRequest("IMAGE_TOO_SMALL", "Image trop petite (32 × 32 pixels au moins).");
				}
				BufferedImage image = reader.read(0);
				if (image == null) {
					throw invalid();
				}
				return image;
			}
			finally {
				reader.dispose();
			}
		}
		catch (IOException | RuntimeException ex) {
			if (ex instanceof ApiException api) {
				throw api;
			}
			throw invalid();
		}
	}

	private static BufferedImage scale(BufferedImage source, int maxSide) {
		int width = source.getWidth();
		int height = source.getHeight();
		double ratio = Math.min(1.0, (double) maxSide / Math.max(width, height));
		int targetWidth = Math.max(1, (int) Math.round(width * ratio));
		int targetHeight = Math.max(1, (int) Math.round(height * ratio));
		boolean alpha = source.getColorModel().hasAlpha();
		BufferedImage target = new BufferedImage(targetWidth, targetHeight,
				alpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = target.createGraphics();
		try {
			graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
			graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			graphics.drawImage(source, 0, 0, targetWidth, targetHeight, null);
		}
		finally {
			graphics.dispose();
		}
		return target;
	}

	private static byte[] writePng(BufferedImage image) {
		try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			ImageIO.write(image, "png", out);
			return out.toByteArray();
		}
		catch (IOException ex) {
			throw invalid();
		}
	}

	private static byte[] writeJpeg(BufferedImage image) {
		ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
		try (ByteArrayOutputStream out = new ByteArrayOutputStream();
				ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
			ImageWriteParam param = writer.getDefaultWriteParam();
			param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			param.setCompressionQuality(0.85f);
			writer.setOutput(stream);
			writer.write(null, new IIOImage(image, null, null), param);
			stream.flush();
			return out.toByteArray();
		}
		catch (IOException ex) {
			throw invalid();
		}
		finally {
			writer.dispose();
		}
	}

	private static boolean isPng(byte[] b) {
		return b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
	}

	private static boolean isJpeg(byte[] b) {
		return b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
	}

	private static ApiException invalid() {
		return ApiException.badRequest("INVALID_IMAGE", "Ce fichier n'est pas une image lisible.");
	}

}
