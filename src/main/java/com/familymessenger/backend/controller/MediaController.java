package com.familymessenger.backend.controller;

import com.familymessenger.backend.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.Duration;

/**
 * Отдаёт файлы по ссылкам /media/{folder}/{file} из сообщений: перенаправляет на
 * временную подписанную ссылку хранилища. Сам bucket остаётся закрытым, а трафик
 * фото и видео идёт мимо backend. Хранилище должно быть доступно клиенту (R2).
 * Serves the /media/{folder}/{file} links found in messages by redirecting to a
 * temporary signed storage link. The bucket itself stays private and photo/video
 * traffic bypasses the backend. Storage must be reachable by the client (R2).
 */
@RestController
@RequiredArgsConstructor
public class MediaController {

    private final FileService fileService;

    @GetMapping("/media/{folder:images|avatars|voice|videos|files}/{filename}")
    public ResponseEntity<Void> media(@PathVariable String folder, @PathVariable String filename) throws Exception {
        String url = fileService.presignedUrl(folder + "/" + filename);
        // Кэш редиректа короче срока ссылки, чтобы клиент не пошёл по истёкшей
        // The redirect is cached for less than the link lives, so a client never follows an expired one
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(url))
                .cacheControl(CacheControl.maxAge(Duration.ofSeconds(FileService.PRESIGNED_URL_TTL_SECONDS / 2)).cachePrivate())
                .build();
    }
}
