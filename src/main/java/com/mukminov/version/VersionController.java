package com.mukminov.version;

import io.swagger.v3.oas.annotations.Hidden;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@Hidden
@RestController
public class VersionController {

    private final String appVersion;
    private final String podName;

    public VersionController(
            @Value("${app.version:v1.0.0}") String appVersion,
            @Value("${HOSTNAME:local}") String podName) {
        this.appVersion = appVersion;
        this.podName = podName;
    }

    @GetMapping("/api/v1/version")
    public ResponseEntity<VersionResponse> getVersion(
            @RequestHeader(value = "x-user-group", required = false, defaultValue = "default") String userGroup) {

        log.info("Version endpoint called | version={} | pod={} | userGroup={}", appVersion, podName, userGroup);

        VersionResponse body = new VersionResponse(
                "sre-mentorflow",
                appVersion,
                podName,
                userGroup
        );
        return ResponseEntity.ok(body);
    }
}