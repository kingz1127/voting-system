package com.votingapp.voter.selfie;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * Stores face photos in a PRIVATE Supabase Storage bucket using the service key.
 * The service key must live only on the backend (Render env vars), never in the apps.
 */
@Service
public class SelfieStorageService {

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final String baseUrl;
    private final String serviceKey;
    private final String bucket;

    public SelfieStorageService(
            @Value("${supabase.url}") String baseUrl,
            @Value("${supabase.service-key}") String serviceKey,
            @Value("${supabase.selfie-bucket:voter-selfies}") String bucket) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.serviceKey = serviceKey;
        this.bucket = bucket;
    }

    /** Saves (or replaces) the photo and returns the object path to persist on the voter row. */
    public String store(UUID voterId, byte[] bytes, String contentType) {
        String path = "voters/" + voterId + "/selfie" + ("image/png".equals(contentType) ? ".png" : ".jpg");
        HttpRequest req = base(path)
                .header("Content-Type", contentType)
                .header("x-upsert", "true")
                .POST(HttpRequest.BodyPublishers.ofByteArray(bytes))
                .build();
        HttpResponse<String> res = send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 != 2) {
            throw new IllegalStateException("Selfie upload failed: HTTP " + res.statusCode());
        }
        return path;
    }

    public Optional<byte[]> load(String path) {
        HttpResponse<byte[]> res = send(base(path).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
        if (res.statusCode() == 404 || res.statusCode() == 400) return Optional.empty();
        if (res.statusCode() / 100 != 2) {
            throw new IllegalStateException("Selfie download failed: HTTP " + res.statusCode());
        }
        return Optional.of(res.body());
    }

    public void delete(String path) {
        HttpResponse<String> res = send(base(path).DELETE().build(), HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 != 2 && res.statusCode() != 404) {
            throw new IllegalStateException("Selfie delete failed: HTTP " + res.statusCode());
        }
    }

    private HttpRequest.Builder base(String path) {
        return HttpRequest.newBuilder(URI.create(baseUrl + "/storage/v1/object/" + bucket + "/" + path))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + serviceKey)
                .header("apikey", serviceKey);
    }

    private <T> HttpResponse<T> send(HttpRequest req, HttpResponse.BodyHandler<T> handler) {
        try {
            return http.send(req, handler);
        } catch (IOException e) {
            throw new IllegalStateException("Storage unreachable", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Storage call interrupted", e);
        }
    }
}