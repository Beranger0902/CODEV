package com.novacore.feed.application;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.novacore.feed.domain.Post.LinkPreview;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Récupère le titre et la description d'une page pour l'aperçu d'un lien. Toute erreur donne simplement
 * « pas d'aperçu ». Garde-fous contre la SSRF et les abus : http(s) sur les ports standard, adresses
 * publiques uniquement (vérifiées à chaque redirection, suivie à la main, 3 au plus), délais courts,
 * 512 Ko lus au maximum, pages HTML seulement. On ne garde pas l'image de l'aperçu : l'afficher
 * ferait charger une ressource externe chez chaque lecteur.
 */
@Component
class LinkPreviewer {

	private static final Logger log = LoggerFactory.getLogger(LinkPreviewer.class);

	private static final int MAX_BYTES = 512 * 1024;

	private static final int MAX_REDIRECTS = 3;

	private static final Pattern META = Pattern.compile("<meta\\s+[^>]*>", Pattern.CASE_INSENSITIVE);

	private static final Pattern ATTR = Pattern
		.compile("(property|name|content)\\s*=\\s*(\"([^\"]*)\"|'([^']*)')", Pattern.CASE_INSENSITIVE);

	private static final Pattern TITLE = Pattern.compile("<title[^>]*>([^<]{1,500})</title>",
			Pattern.CASE_INSENSITIVE);

	private final HttpClient client;

	private final FeedProperties properties;

	LinkPreviewer(FeedProperties properties) {
		this.properties = properties;
		this.client = HttpClient.newBuilder()
			.followRedirects(HttpClient.Redirect.NEVER)
			.connectTimeout(Duration.ofSeconds(3))
			.build();
	}

	Optional<LinkPreview> preview(String url) {
		if (!properties.linkPreviewEnabled()) {
			return Optional.empty();
		}
		try {
			URI uri = URI.create(url);
			for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
				if (!isAllowed(uri)) {
					return Optional.empty();
				}
				HttpRequest request = HttpRequest.newBuilder(uri)
					.timeout(Duration.ofSeconds(4))
					.header("User-Agent", "CODEV-LinkPreview/1.0")
					.header("Accept", "text/html")
					.GET()
					.build();
				HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
				try (InputStream body = response.body()) {
					int status = response.statusCode();
					if (status >= 300 && status < 400) {
						Optional<String> location = response.headers().firstValue("Location");
						if (location.isEmpty()) {
							return Optional.empty();
						}
						uri = uri.resolve(location.get());
						continue;
					}
					String type = response.headers().firstValue("Content-Type").orElse("").toLowerCase(Locale.ROOT);
					if (status != 200 || !type.startsWith("text/html")) {
						return Optional.empty();
					}
					return parse(new String(body.readNBytes(MAX_BYTES), StandardCharsets.UTF_8));
				}
			}
		}
		catch (IOException | IllegalArgumentException ex) {
			log.debug("Aperçu impossible pour {} : {}", url, ex.getMessage());
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
		return Optional.empty();
	}

	/** http(s), port standard, et toutes les adresses du nom sont publiques. */
	static boolean isAllowed(URI uri) {
		String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
		if (!scheme.equals("http") && !scheme.equals("https")) {
			return false;
		}
		int port = uri.getPort();
		if (uri.getHost() == null || (port != -1 && port != 80 && port != 443) || uri.getUserInfo() != null) {
			return false;
		}
		try {
			InetAddress[] addresses = InetAddress.getAllByName(uri.getHost());
			return addresses.length > 0 && Arrays.stream(addresses).allMatch(PublicAddresses::isPublic);
		}
		catch (IOException ex) {
			return false;
		}
	}

	static Optional<LinkPreview> parse(String html) {
		String title = null;
		String description = null;
		String siteName = null;
		String metaDescription = null;
		Matcher meta = META.matcher(html);
		while (meta.find()) {
			String key = null;
			String content = null;
			Matcher attr = ATTR.matcher(meta.group());
			while (attr.find()) {
				String value = attr.group(3) != null ? attr.group(3) : attr.group(4);
				if (attr.group(1).equalsIgnoreCase("content")) {
					content = value;
				}
				else {
					key = value.toLowerCase(Locale.ROOT);
				}
			}
			if (key == null || content == null) {
				continue;
			}
			switch (key) {
				case "og:title" -> title = content;
				case "og:description" -> description = content;
				case "og:site_name" -> siteName = content;
				case "description" -> metaDescription = content;
				default -> {
				}
			}
		}
		if (title == null) {
			Matcher t = TITLE.matcher(html);
			if (t.find()) {
				title = t.group(1);
			}
		}
		if (description == null) {
			description = metaDescription;
		}
		LinkPreview preview = new LinkPreview(clean(title, 300), clean(description, 500), clean(siteName, 120));
		return preview.title() == null && preview.description() == null ? Optional.empty() : Optional.of(preview);
	}

	/** Décode les entités courantes, normalise les espaces et tronque ; l'affichage reste à échapper. */
	private static String clean(String value, int max) {
		if (value == null) {
			return null;
		}
		String text = value.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'")
			.replace("&#x27;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
			.replaceAll("\\s+", " ").strip();
		if (text.isEmpty()) {
			return null;
		}
		return text.length() <= max ? text : text.substring(0, max - 1) + "…";
	}

}
