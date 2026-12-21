package com.urlshortener.service;

import com.urlshortener.dto.CreateLinkRequest;
import com.urlshortener.exception.AliasTakenException;
import com.urlshortener.exception.LinkExpiredException;
import com.urlshortener.exception.LinkNotFoundException;
import com.urlshortener.model.Link;
import com.urlshortener.repository.LinkRepository;
import com.urlshortener.service.LinkCache.CachedLink;
import com.urlshortener.util.Base62;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LinkService {

    private static final int MAX_ATTEMPTS = 5;
    private static final Set<String> RESERVED =
            Set.of("api", "actuator", "health", "admin", "static", "assets", "favicon", "robots",
                   "swagger-ui", "docs", "v3");

    private final LinkRepository repository;
    private final UrlValidator urlValidator;
    private final LinkCache cache;
    private final ClickCounter clickCounter;
    private final long codeOffset;

    public LinkService(LinkRepository repository,
                       UrlValidator urlValidator,
                       LinkCache cache,
                       ClickCounter clickCounter,
                       @Value("${app.code-offset}") long codeOffset) {
        this.repository = repository;
        this.urlValidator = urlValidator;
        this.cache = cache;
        this.clickCounter = clickCounter;
        this.codeOffset = codeOffset;
    }

    /** Not @Transactional on purpose: saveAndFlush runs in its own tx so unique violations surface here. */
    public Link create(CreateLinkRequest request) {
        urlValidator.validate(request.url());
        Link link = request.alias() != null
                ? createWithAlias(request)
                : createWithGeneratedCode(request);
        cache.put(link); // warm the cache; also overwrites any cached "not found" for this code
        return link;
    }

    @Transactional(readOnly = true)
    public Link getByCode(String code) {
        return repository.findByCode(code).orElseThrow(() -> new LinkNotFoundException(code));
    }

    @Transactional(readOnly = true)
    public Page<Link> list(int page, int size) {
        return repository.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(page, size));
    }

    /** Deletes a link and drops it from the cache so the short URL stops working immediately. */
    public void delete(String code) {
        int removed = repository.deleteByCode(code);
        cache.evict(code); // evict even if nothing was removed, in case a stale entry exists
        if (removed == 0) {
            throw new LinkNotFoundException(code);
        }
    }

    /** Persisted clicks plus those still buffered in Redis. */
    public long totalClicks(Link link) {
        return link.getClickCount() + clickCounter.pending(link.getCode());
    }

    /** Hot path: cache-aside lookup, then record the click in Redis. */
    public String resolve(String code) {
        Optional<CachedLink> cached = cache.get(code);
        if (cached.isPresent()) {
            CachedLink entry = cached.get();
            if (entry.isNotFound()) {
                throw new LinkNotFoundException(code);
            }
            if (entry.isExpired()) {
                cache.evict(code);
                throw new LinkExpiredException(code);
            }
            clickCounter.record(code);
            return entry.url();
        }

        Link link = repository.findByCode(code).orElse(null);
        if (link == null) {
            cache.putNotFound(code);
            throw new LinkNotFoundException(code);
        }
        if (link.isExpired()) {
            throw new LinkExpiredException(code);
        }
        cache.put(link);
        clickCounter.record(code);
        return link.getOriginalUrl();
    }

    private Link createWithAlias(CreateLinkRequest request) {
        String alias = request.alias();
        if (RESERVED.contains(alias.toLowerCase()) || repository.existsByCode(alias)) {
            throw new AliasTakenException(alias);
        }
        try {
            return repository.saveAndFlush(newLink(repository.nextId(), alias, request));
        } catch (DataIntegrityViolationException e) {
            throw new AliasTakenException(alias); // lost a race on the unique index
        }
    }

    private Link createWithGeneratedCode(CreateLinkRequest request) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            long id = repository.nextId();
            String code = Base62.encode(id + codeOffset);
            if (repository.existsByCode(code)) {
                continue; // an alias happens to use this code
            }
            try {
                return repository.saveAndFlush(newLink(id, code, request));
            } catch (DataIntegrityViolationException e) {
                // collided with a concurrent alias; try the next id
            }
        }
        throw new IllegalStateException("Could not generate a unique short code");
    }

    private Link newLink(long id, String code, CreateLinkRequest request) {
        return new Link(id, code, request.url().trim(), request.expiresAt());
    }
}
