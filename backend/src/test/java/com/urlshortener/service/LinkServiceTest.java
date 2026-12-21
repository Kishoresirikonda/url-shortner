package com.urlshortener.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.urlshortener.dto.CreateLinkRequest;
import com.urlshortener.exception.LinkExpiredException;
import com.urlshortener.exception.LinkNotFoundException;
import com.urlshortener.model.Link;
import com.urlshortener.repository.LinkRepository;
import com.urlshortener.service.LinkCache.CachedLink;
import com.urlshortener.util.Base62;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class LinkServiceTest {

    private static final long OFFSET = 1_000_000_000L;

    @Mock LinkRepository repository;
    @Mock UrlValidator urlValidator;
    @Mock LinkCache cache;
    @Mock ClickCounter clickCounter;

    LinkService service;

    @BeforeEach
    void setUp() {
        service = new LinkService(repository, urlValidator, cache, clickCounter, OFFSET);
    }

    @Test
    void cacheHitSkipsDatabaseAndRecordsClick() {
        when(cache.get("abc")).thenReturn(Optional.of(new CachedLink("https://example.com", null)));

        assertEquals("https://example.com", service.resolve("abc"));

        verify(clickCounter).record("abc");
        verifyNoInteractions(repository);
    }

    @Test
    void cacheMissLoadsFromDatabaseAndPopulatesCache() {
        Link link = new Link(1L, "abc", "https://example.com", null);
        when(cache.get("abc")).thenReturn(Optional.empty());
        when(repository.findByCode("abc")).thenReturn(Optional.of(link));

        assertEquals("https://example.com", service.resolve("abc"));

        verify(cache).put(link);
        verify(clickCounter).record("abc");
    }

    @Test
    void unknownCodeIsNegativelyCached() {
        when(cache.get("zzz")).thenReturn(Optional.empty());
        when(repository.findByCode("zzz")).thenReturn(Optional.empty());

        assertThrows(LinkNotFoundException.class, () -> service.resolve("zzz"));

        verify(cache).putNotFound("zzz");
        verify(clickCounter, never()).record(any());
    }

    @Test
    void cachedNotFoundSkipsDatabase() {
        when(cache.get("zzz")).thenReturn(Optional.of(new CachedLink(null, null)));

        assertThrows(LinkNotFoundException.class, () -> service.resolve("zzz"));

        verifyNoInteractions(repository);
        verify(clickCounter, never()).record(any());
    }

    @Test
    void expiredLinkInDatabaseIsNotCachedOrCounted() {
        Link expired = new Link(1L, "old", "https://example.com", Instant.now().minusSeconds(60));
        when(cache.get("old")).thenReturn(Optional.empty());
        when(repository.findByCode("old")).thenReturn(Optional.of(expired));

        assertThrows(LinkExpiredException.class, () -> service.resolve("old"));

        verify(cache, never()).put(any());
        verify(clickCounter, never()).record(any());
    }

    @Test
    void expiredCacheEntryIsEvicted() {
        when(cache.get("old")).thenReturn(
                Optional.of(new CachedLink("https://example.com", Instant.now().minusSeconds(5))));

        assertThrows(LinkExpiredException.class, () -> service.resolve("old"));

        verify(cache).evict("old");
        verify(clickCounter, never()).record(any());
    }

    @Test
    void createWarmsTheCache() {
        when(repository.nextId()).thenReturn(1L);
        when(repository.saveAndFlush(any(Link.class))).thenAnswer(inv -> inv.getArgument(0));

        Link link = service.create(new CreateLinkRequest("https://example.com", null, null));

        assertEquals(Base62.encode(1L + OFFSET), link.getCode());
        verify(cache).put(link);
    }

    @Test
    void totalClicksAddsBufferedClicksToPersistedOnes() {
        Link link = new Link(1L, "abc", "https://example.com", null);
        when(clickCounter.pending("abc")).thenReturn(3L);

        assertEquals(3L, service.totalClicks(link));
    }

    @Test
    void deleteRemovesLinkAndEvictsCache() {
        when(repository.deleteByCode("abc")).thenReturn(1);

        service.delete("abc");

        verify(cache).evict("abc");
    }

    @Test
    void deleteUnknownCodeThrowsButStillEvicts() {
        when(repository.deleteByCode("zzz")).thenReturn(0);

        assertThrows(LinkNotFoundException.class, () -> service.delete("zzz"));

        verify(cache).evict("zzz");
    }

    @Test
    void listReturnsRequestedPage() {
        Link link = new Link(1L, "abc", "https://example.com", null);
        Page<Link> page = new PageImpl<>(List.of(link), PageRequest.of(0, 20), 1);
        when(repository.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(0, 20))).thenReturn(page);

        Page<Link> result = service.list(0, 20);

        assertEquals(1, result.getTotalElements());
        assertEquals("abc", result.getContent().get(0).getCode());
    }
}
