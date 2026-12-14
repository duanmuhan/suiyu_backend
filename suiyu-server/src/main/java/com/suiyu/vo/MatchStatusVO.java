package com.suiyu.vo;

import com.suiyu.match.MatchType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

/** 当前登录用户的实时匹配进度。 */
@Data
@AllArgsConstructor
public class MatchStatusVO {
    /** IDLE 空闲，WAITING 排队中，PAIRED 已配对，CONFIRMED 已确认，STARTED 双方已进入。 */
    @Schema(allowableValues = {"IDLE", "WAITING", "PAIRED", "CONFIRMED", "STARTED"})
    private String status;
    /** 当前匹配模式，空闲时为空。 */
    private MatchType matchType;
}
