package com.suiyu.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 数据库连接健康检查结果。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HealthVO {
    /** UP 表示数据库可用，DOWN 表示连接异常。 */
    private String status;
}
