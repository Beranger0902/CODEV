package com.novacore.feed.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;

import com.novacore.feed.domain.Post.LinkPreview;
import org.junit.jupiter.api.Test;

class LinkSafetyTest {

	private static boolean isPublic(String ip) throws UnknownHostException {
		return PublicAddresses.isPublic(InetAddress.getByName(ip));
	}

	@Test
	void internalAddressesAreRefused() throws UnknownHostException {
		for (String ip : new String[] { "127.0.0.1", "10.1.2.3", "172.16.0.1", "172.31.255.255", "192.168.1.10",
				"169.254.169.254", "100.64.0.1", "0.0.0.0", "224.0.0.1", "::1", "fe80::1", "fd00::1",
				"::ffff:127.0.0.1", "::ffff:10.0.0.1", "2001:db8::1" }) {
			assertThat(isPublic(ip)).as(ip).isFalse();
		}
	}

	@Test
	void publicAddressesAreAllowed() throws UnknownHostException {
		for (String ip : new String[] { "93.184.216.34", "8.8.8.8", "172.32.0.1", "2606:4700:4700::1111",
				"::ffff:8.8.8.8" }) {
			assertThat(isPublic(ip)).as(ip).isTrue();
		}
	}

	@Test
	void onlyStandardWebUrlsAreFetched() {
		assertThat(LinkPreviewer.isAllowed(URI.create("http://127.0.0.1/actuator"))).isFalse();
		assertThat(LinkPreviewer.isAllowed(URI.create("http://localhost:8080/"))).isFalse();
		assertThat(LinkPreviewer.isAllowed(URI.create("http://169.254.169.254/latest/meta-data/"))).isFalse();
		assertThat(LinkPreviewer.isAllowed(URI.create("https://8.8.8.8:8443/"))).isFalse();
		assertThat(LinkPreviewer.isAllowed(URI.create("ftp://8.8.8.8/"))).isFalse();
		assertThat(LinkPreviewer.isAllowed(URI.create("https://user:pass@8.8.8.8/"))).isFalse();
		assertThat(LinkPreviewer.isAllowed(URI.create("https://8.8.8.8/"))).isTrue();
	}

	@Test
	void previewPrefersOpenGraphAndDecodesEntities() {
		String html = """
				<html><head><title>Titre de repli</title>
				<meta property="og:title" content="Spring Boot &amp; Modulith">
				<meta name='description' content='Description classique'>
				<meta content="Guide   complet" property="og:description">
				<meta property="og:site_name" content="Blog CODEV"></head></html>""";
		LinkPreview preview = LinkPreviewer.parse(html).orElseThrow();
		assertThat(preview.title()).isEqualTo("Spring Boot & Modulith");
		assertThat(preview.description()).isEqualTo("Guide complet");
		assertThat(preview.siteName()).isEqualTo("Blog CODEV");
	}

	@Test
	void previewFallsBackToTitleAndDescriptionTags() {
		LinkPreview preview = LinkPreviewer
			.parse("<title>Page simple</title><meta name=\"description\" content=\"Résumé\">")
			.orElseThrow();
		assertThat(preview.title()).isEqualTo("Page simple");
		assertThat(preview.description()).isEqualTo("Résumé");
		assertThat(LinkPreviewer.parse("<html><body>rien</body></html>")).isEmpty();
	}

}
