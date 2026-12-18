// Ảnh / video của đánh giá: khóa trong bucket review-media ⇄ URL công khai (plan 2026-11-28 C7 D4; API_SPEC 5.8 $Media)
package com.genie.social.review.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.storage.UploadPurpose;
import com.genie.common.storage.UploadService;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** {@code image_urls_json} lưu MẢNG KHÓA, {@code video_url} lưu khóa; đầu ra API ghép URL công khai. */
@Component
public class ReviewMedia {

    /** {@code $Media} — {@code type} ∈ {@code IMAGE, VIDEO}. */
    public record MediaView(String type, String url) {
    }

    private final UploadService uploads;
    private final ObjectMapper json;

    public ReviewMedia(UploadService uploads, ObjectMapper json) {
        this.uploads = uploads;
        this.json = json;
    }

    public List<String> imageKeys(String imageJson) {
        if (imageJson == null || imageJson.isBlank()) {
            return List.of();
        }
        try {
            List<String> keys = json.readValue(imageJson, new TypeReference<List<String>>() { });
            return keys == null ? List.of() : keys;
        } catch (Exception e) {
            return List.of();
        }
    }

    public String toJson(List<String> keys) {
        if (keys.isEmpty()) {
            return null;
        }
        try {
            return json.writeValueAsString(keys);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public List<MediaView> views(String imageJson, String videoKey) {
        List<MediaView> out = new ArrayList<>();
        for (String k : imageKeys(imageJson)) {
            out.add(new MediaView("IMAGE", url(UploadPurpose.REVIEW_IMAGE, k)));
        }
        if (videoKey != null && !videoKey.isBlank()) {
            out.add(new MediaView("VIDEO", url(UploadPurpose.REVIEW_VIDEO, videoKey)));
        }
        return out;
    }

    private String url(UploadPurpose purpose, String key) {
        return key.startsWith("http://") || key.startsWith("https://") ? key : uploads.publicUrl(purpose, key);
    }
}
