package com.fitraa.application.exercise.port;

import java.util.Optional;

public interface MediaDownloaderPort {

    Optional<DownloadedMedia> download(String sourceUrl);

    record DownloadedMedia(
            byte[] bytes,
            String contentType,
            String extension
    ) {
    }
}
