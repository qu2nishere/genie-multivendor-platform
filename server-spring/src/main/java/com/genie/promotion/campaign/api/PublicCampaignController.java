package com.genie.promotion.campaign.api;

import com.genie.common.api.ApiResponse;
import com.genie.common.api.ApiResponseFactory;
import com.genie.promotion.campaign.application.CampaignService;
import io.swagger.v3.oas.annotations.Operation;
import java.time.Duration;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Trang chiến dịch {@code /campaign/{slug}} (API_SPEC 5.18). Cache ngắn vì voucher có thể hết lượt giữa chừng. */
@RestController
@RequestMapping("/api/v1/public/campaigns")
public class PublicCampaignController {

    private static final CacheControl CACHE = CacheControl.maxAge(Duration.ofSeconds(60)).cachePublic();

    private final CampaignService campaigns;
    private final ApiResponseFactory responses;

    public PublicCampaignController(CampaignService campaigns, ApiResponseFactory responses) {
        this.campaigns = campaigns;
        this.responses = responses;
    }

    @Operation(summary = "UC-ADM-12 — Slug các chiến dịch đang chạy (sitemap)")
    @GetMapping("/slugs")
    public ResponseEntity<ApiResponse<List<String>>> slugs() {
        return ResponseEntity.ok().cacheControl(CACHE).body(responses.body(campaigns.runningSlugs()));
    }

    @Operation(summary = "UC-ADM-12 — Nội dung trang chiến dịch đang chạy")
    @GetMapping("/{slug}")
    public ResponseEntity<ApiResponse<CampaignService.CampaignView>> get(@PathVariable String slug) {
        return ResponseEntity.ok().cacheControl(CACHE).body(responses.body(campaigns.get(slug)));
    }
}
