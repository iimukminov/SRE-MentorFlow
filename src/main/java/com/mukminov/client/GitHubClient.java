package com.mukminov.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mukminov.properties.GitHubClientProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
public class GitHubClient {

    private static final int DEFAULT_PER_PAGE = 100;

    private final OkHttpClient okHttpClient;
    private final ObjectMapper objectMapper;
    private final GitHubClientProperties properties;

    @Cacheable(
            value = "githubCommits",
            key = "#owner + ':' + #repo + ':' + #githubUsername + ':' + #sinceIso",
            unless = "#result == null"
    )
    public Integer getCommitsCount(String owner, String repo, String githubUsername, String sinceIso) {
        HttpUrl url = new HttpUrl.Builder()
                .scheme("https")
                .host("api.github.com")
                .addPathSegment("repos")
                .addPathSegment(owner)
                .addPathSegment(repo)
                .addPathSegment("commits")
                .addQueryParameter("since", sinceIso)
                .addQueryParameter("author", githubUsername)
                .addQueryParameter("per_page", String.valueOf(DEFAULT_PER_PAGE))
                .build();

        log.debug("Sending request to GitHub API: {}", url);

        Request.Builder requestBuilder = new Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "MentorFlow-App");

        if (properties.getToken() != null && !properties.getToken().isBlank()) {
            requestBuilder.header("Authorization", "Bearer " + properties.getToken());
        }

        try (Response response = okHttpClient.newCall(requestBuilder.build()).execute()) {
            if (!response.isSuccessful()) {
                log.warn("GitHub API returned status {} for repository {}/{}", response.code(), owner, repo);
                return null;
            }

            String responseBody = response.body() != null ? response.body().string() : "[]";
            JsonNode rootArray = objectMapper.readTree(responseBody);

            if (rootArray.isArray()) {
                int count = rootArray.size();
                log.debug("Found {} commits for user {} since {}", count, githubUsername, sinceIso);
                return count;
            }

            log.warn("Unexpected non-array response from GitHub API for repository {}/{}", owner, repo);
            return null;
        } catch (IOException e) {
            log.error("Network error while calling GitHub API for {}/{}", owner, repo, e);
            return null;
        }
    }
}