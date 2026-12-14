package com.suiyu.request;

import com.suiyu.match.MatchType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/** 加入指定模式的随机匹配队列。 */
@Data
public class MatchRequest {
    /** 匹配模式，VOICE 语音、VIDEO 视频、PHOTO 照片。 */
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "VOICE")
    private MatchType matchType;
    /** 照片匹配必填，使用 JPEG 格式的 data URL，最多 100 万字符。 */
    @Schema(description = "PHOTO 必填，JPEG data URL", maxLength = 1000000)
    private String image;
    /** 照片说明，可省略，最多 120 个字符。 */
    @Schema(description = "照片说明", maxLength = 120)
    private String caption;
}
