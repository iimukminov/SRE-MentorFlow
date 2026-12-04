package com.mukminov.util;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;

import java.net.URI;

@Slf4j
@UtilityClass
public class GitHubUrlParser {

    public static String[] extractOwnerAndRepo(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        try {
            URI uri = URI.create(url.trim());
            String host = uri.getHost();
            if (host == null || (!host.equalsIgnoreCase("github.com") && !host.equalsIgnoreCase("www.github.com"))) {
                return null;
            }

            String path = uri.getPath();
            if (path == null) {
                return null;
            }

            String[] parts = path.split("/");
            if (parts.length >= 3 && !parts[1].isBlank() && !parts[2].isBlank()) {
                String owner = parts[1];
                String repo = parts[2].endsWith(".git")
                        ? parts[2].substring(0, parts[2].length() - 4)
                        : parts[2];
                if (!repo.isBlank()) {
                    return new String[]{owner, repo};
                }
            }
        } catch (Exception e) {
            log.error("Error parsing GitHub URL: {}", url, e);
        }
        return null;
    }
}