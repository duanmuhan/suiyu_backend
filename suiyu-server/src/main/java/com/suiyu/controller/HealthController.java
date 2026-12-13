package com.suiyu.controller;

import com.suiyu.vo.HealthVO;

import io.swagger.v3.oas.annotations.Operation;
import java.sql.SQLException;
import org.springframework.http.ResponseEntity;
import javax.sql.DataSource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {
    private final DataSource datasource;

    public HealthController(DataSource datasource) {
        this.datasource = datasource;
    }

    @Operation(summary = "检查 MySQL 连接")
    @GetMapping("/api/health")
    public ResponseEntity<HealthVO> health() {
        try (var connection = datasource.getConnection()) {
            if (!connection.isValid(2)) return ResponseEntity.status(503).body(new HealthVO("DOWN"));
            return ResponseEntity.ok(new HealthVO("UP"));
        } catch (SQLException ex) {
            return ResponseEntity.status(503).body(new HealthVO("DOWN"));
        }
    }


}
