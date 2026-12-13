package com.suiyu;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@OpenAPIDefinition(info = @Info(title = "随遇 API", version = "1.0"))
public class SuiyuApplication {
    public static void main(String[] args) {
        SpringApplication.run(SuiyuApplication.class, args);
    }
}
