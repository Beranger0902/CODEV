package com.novacore.feed.application;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;

/**
 * Protection SSRF (complément §25) : le serveur ne va chercher l'aperçu d'un lien que sur une adresse
 * publique d'Internet, jamais sur le réseau interne, la machine elle-même ou le service de métadonnées
 * d'un hébergeur cloud (169.254.169.254).
 */
final class PublicAddresses {

	private PublicAddresses() {
	}

	static boolean isPublic(InetAddress address) {
		if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
				|| address.isSiteLocalAddress() || address.isMulticastAddress()) {
			return false;
		}
		byte[] b = address.getAddress();
		if (address instanceof Inet4Address) {
			return isPublicV4(b);
		}
		if (address instanceof Inet6Address) {
			// Adresse IPv4 encapsulée (::ffff:a.b.c.d) : on juge l'IPv4.
			boolean mapped = true;
			for (int i = 0; i < 10; i++) {
				mapped &= b[i] == 0;
			}
			if (mapped && (b[10] & 0xFF) == 0xFF && (b[11] & 0xFF) == 0xFF) {
				return isPublicV4(new byte[] { b[12], b[13], b[14], b[15] });
			}
			int first = b[0] & 0xFF;
			// fc00::/7 adresses locales uniques ; 2001:db8::/32 documentation.
			if ((first & 0xFE) == 0xFC) {
				return false;
			}
			return !(first == 0x20 && (b[1] & 0xFF) == 0x01 && (b[2] & 0xFF) == 0x0D && (b[3] & 0xFF) == 0xB8);
		}
		return false;
	}

	private static boolean isPublicV4(byte[] b) {
		int a = b[0] & 0xFF;
		int c = b[1] & 0xFF;
		return !(a == 0 // « ce réseau »
				|| a == 10 || a == 127 // privé, boucle locale
				|| (a == 100 && c >= 64 && c <= 127) // CGNAT 100.64/10
				|| (a == 169 && c == 254) // lien local, métadonnées cloud
				|| (a == 172 && c >= 16 && c <= 31) || (a == 192 && c == 168) // privé
				|| (a == 192 && c == 0 && (b[2] & 0xFF) == 0) // 192.0.0/24 IETF
				|| (a == 198 && (c == 18 || c == 19)) // bancs de test
				|| a >= 224); // multicast et réservé
	}

}
