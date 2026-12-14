package com.suiyu.request;

import com.suiyu.match.MatchType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class MatchRequest {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "VOICE")
    private MatchType matchType;
    @Schema(description = "PHOTO 必填，JPEG data URL", maxLength = 1000000)
    private String image;
    @Schema(description = "照片说明", maxLength = 120)
    private String caption;
}
