package com.urlshortener.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.urlshortener.exception.InvalidUrlException;
import org.junit.jupiter.api.Test;

class UrlValidatorTest {

    private final UrlValidator validator = new UrlValidator("https://sho.rt", "bad.example, Phish.test", true);

    private void assertRejected(String url) {
        assertThrows(InvalidUrlException.class, () -> validator.validate(url), url);
    }

    @Test
    void acceptsHttpAndHttps() {
        assertDoesNotThrow(() -> validator.validate("https://example.com/path?q=1"));
        assertDoesNotThrow(() -> validator.validate("http://example.com"));
    }

    @Test
    void rejectsOtherSchemes() {
        assertRejected("ftp://example.com");
        assertRejected("javascript:alert(1)");
    }

    @Test
    void rejectsMissingHostBlankAndTooLong() {
        assertRejected("https://");
        assertRejected("   ");
        assertRejected("https://example.com/" + "a".repeat(2100));
    }

    @Test
    void rejectsOwnHost() {
        assertRejected("https://sho.rt/abc");
    }

    @Test
    void rejectsEmbeddedCredentials() {
        assertRejected("https://trusted.com@evil.example.org/login");
    }

    @Test
    void rejectsBlockedDomainsAndTheirSubdomains() {
        assertRejected("https://bad.example/x");
        assertRejected("https://www.bad.example/x");
        assertRejected("https://PHISH.test/");
        assertDoesNotThrow(() -> validator.validate("https://notbad.example/"));
    }

    @Test
    void rejectsPrivateAndLocalTargets() {
        assertRejected("http://localhost:3000");
        assertRejected("http://127.0.0.1/admin");
        assertRejected("http://10.0.0.5/");
        assertRejected("http://192.168.1.1/");
        assertRejected("http://172.16.0.1/");
        assertRejected("http://169.254.169.254/latest/meta-data");
        assertRejected("http://100.64.0.1/");
        assertRejected("http://[::1]/");
        assertRejected("http://intranet.local/");
        assertRejected("http://2130706433/");
        assertRejected("http://0x7f.0.0.1/");
    }

    @Test
    void allowsPublicAddressesNextToPrivateRanges() {
        assertDoesNotThrow(() -> validator.validate("http://8.8.8.8/"));
        assertDoesNotThrow(() -> validator.validate("http://172.15.0.1/"));
        assertDoesNotThrow(() -> validator.validate("http://172.32.0.1/"));
    }

    @Test
    void privateHostCheckCanBeDisabledForLocalDevelopment() {
        UrlValidator dev = new UrlValidator("https://sho.rt", "", false);
        assertDoesNotThrow(() -> dev.validate("http://localhost:3000/app"));
    }
}
