package com.mukminov.version;

public record VersionResponse(
        String service,
        String version,
        String pod,
        String userGroup
) {
}