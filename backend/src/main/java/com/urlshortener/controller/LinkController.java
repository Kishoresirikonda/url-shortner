package com.urlshortener.controller;

import com.urlshortener.dto.CreateLinkRequest;
import com.urlshortener.dto.LinkResponse;
import com.urlshortener.dto.PageResponse;
import com.urlshortener.model.Link;
import com.urlshortener.service.LinkService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/links")
public class LinkController {

    private static final int MAX_PAGE_SIZE = 100;

    private final LinkService linkService;
    private final String baseUrl;

    public LinkController(LinkService linkService, @Value("${app.base-url}") String baseUrl) {
        this.linkService = linkService;
        this.baseUrl = baseUrl;
    }

    @Operation(summary = "Create a short link (optional custom alias and expiry)")
    @PostMapping
    public ResponseEntity<LinkResponse> create(@Valid @RequestBody CreateLinkRequest request) {
        Link link = linkService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(LinkResponse.from(link, baseUrl));
    }

    /** Newest first. Page and size are clamped to sane bounds. */
    @Operation(summary = "List links, newest first")
    @GetMapping
    public PageResponse<LinkResponse> list(@RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return PageResponse.from(linkService.list(safePage, safeSize)
                .map(link -> LinkResponse.from(link, baseUrl, linkService.totalClicks(link))));
    }

    @Operation(summary = "Get a link's details and click count")
    @GetMapping("/{code}")
    public LinkResponse get(@PathVariable String code) {
        Link link = linkService.getByCode(code);
        return LinkResponse.from(link, baseUrl, linkService.totalClicks(link));
    }

    @Operation(summary = "Delete a link")
    @DeleteMapping("/{code}")
    public ResponseEntity<Void> delete(@PathVariable String code) {
        linkService.delete(code);
        return ResponseEntity.noContent().build();
    }
}
