package com.trippilot.papers;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.trippilot.papers.TripFileService.Content;
import com.trippilot.papers.TripFileService.TripFile;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/files")
class TripFileController {

    record Added(Long id) { }

    private final TripFileService files;

    TripFileController(TripFileService files) {
        this.files = files;
    }

    @GetMapping
    List<TripFile> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId) {
        return files.list(jwt.getSubject(), tripId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Added add(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId, @RequestParam MultipartFile file,
            @RequestParam(required = false) Long bookingId) throws IOException {
        return new Added(files.add(jwt.getSubject(), tripId, bookingId, file.getOriginalFilename(), file.getBytes()));
    }

    @GetMapping("/{fileId}")
    ResponseEntity<byte[]> open(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId,
            @PathVariable Long fileId) {
        Content content = files.open(jwt.getSubject(), tripId, fileId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(content.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(content.name(), StandardCharsets.UTF_8).build().toString())
                .body(content.bytes());
    }

    @DeleteMapping("/{fileId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId, @PathVariable Long fileId) {
        files.delete(jwt.getSubject(), tripId, fileId);
    }
}
