package com.urlshortener.service;

import com.urlshortener.exception.InvalidUrlException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class UrlValidator {

    private static final int MAX_LENGTH = 2048;

    private final String ownHost;
    private final List<String> blockedDomains;
    private final boolean blockPrivateHosts;

    public UrlValidator(@Value("${app.base-url}") String baseUrl,
                        @Value("${app.blocklist.domains:}") String blockedDomainsCsv,
                        @Value("${app.blocklist.block-private-hosts:true}") boolean blockPrivateHosts) {
        this.ownHost = URI.create(baseUrl).getHost();
        this.blockedDomains = Arrays.stream(blockedDomainsCsv.split(","))
                .map(d -> d.trim().toLowerCase())
                .filter(d -> !d.isEmpty())
                .toList();
        this.blockPrivateHosts = blockPrivateHosts;
    }

    public void validate(String url) {
        if (url == null || url.isBlank() || url.length() > MAX_LENGTH) {
            throw new InvalidUrlException("URL must be between 1 and " + MAX_LENGTH + " characters");
        }
        URI uri;
        try {
            uri = new URI(url.trim());
        } catch (URISyntaxException e) {
            throw new InvalidUrlException("URL is not well-formed");
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw new InvalidUrlException("Only http and https URLs are allowed");
        }
        String rawHost = uri.getHost();
        if (rawHost == null || rawHost.isBlank()) {
            throw new InvalidUrlException("URL must include a host");
        }
        if (uri.getUserInfo() != null) {
            // https://trusted.com@evil.com style links are a common phishing trick
            throw new InvalidUrlException("URLs with embedded credentials are not allowed");
        }
        String host = rawHost.toLowerCase();
        if (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        if (ownHost != null && host.equalsIgnoreCase(ownHost)) {
            throw new InvalidUrlException("Shortening links to this service is not allowed");
        }
        if (blockPrivateHosts && isPrivateOrLocal(host)) {
            throw new InvalidUrlException("Links to private or local addresses are not allowed");
        }
        for (String blocked : blockedDomains) {
            if (host.equals(blocked) || host.endsWith("." + blocked)) {
                throw new InvalidUrlException("This domain is not allowed");
            }
        }
    }

    /** Literal-address checks only; no DNS lookups happen during validation. */
    private static boolean isPrivateOrLocal(String host) {
        if (host.equals("localhost") || host.endsWith(".localhost")
                || host.endsWith(".local") || host.endsWith(".internal")) {
            return true;
        }
        if (host.startsWith("[")) {
            String v6 = host.substring(1, host.length() - 1);
            return v6.equals("::1") || v6.equals("::") || v6.startsWith("fc") || v6.startsWith("fd")
                    || v6.startsWith("fe80") || v6.startsWith("::ffff:");
        }
        if (host.matches("[0-9.]+")) {
            return isPrivateIpv4(host);
        }
        return host.matches("(?i)0x[0-9a-f]+(\\..*)?"); // hex-encoded IPv4 tricks
    }

    private static boolean isPrivateIpv4(String host) {
        String[] parts = host.split("\\.");
        if (parts.length != 4) {
            return true; // unusual numeric forms (e.g. 2130706433) are treated as unsafe
        }
        int[] o = new int[4];
        for (int i = 0; i < 4; i++) {
            try {
                o[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException e) {
                return true;
            }
            if (o[i] < 0 || o[i] > 255) {
                return true;
            }
        }
        return o[0] == 0 || o[0] == 10 || o[0] == 127
                || (o[0] == 169 && o[1] == 254)
                || (o[0] == 172 && o[1] >= 16 && o[1] <= 31)
                || (o[0] == 192 && o[1] == 168)
                || (o[0] == 100 && o[1] >= 64 && o[1] <= 127);
    }
}
