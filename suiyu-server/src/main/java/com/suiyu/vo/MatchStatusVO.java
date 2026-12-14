package com.suiyu.vo;

import com.suiyu.match.MatchType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class MatchStatusVO {
    @Schema(allowableValues = {"IDLE", "WAITING", "PAIRED", "CONFIRMED", "STARTED"})
    private String status;
    private MatchType matchType;
}
