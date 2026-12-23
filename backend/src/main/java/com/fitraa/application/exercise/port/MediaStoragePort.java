package com.fitraa.application.exercise.port;

import java.util.Optional;

public interface MediaStoragePort {

    void upload(String objectKey, byte[] content, String contentType);

    boolean exists(String objectKey);

    Optional<StoredMedia> download(String objectKey);

    void delete(String objectKey);

    String resolveUrl(String objectKey);

    record StoredMedia(
            byte[] content,
            String contentType,
            String eTag
    ) {
    }
}
