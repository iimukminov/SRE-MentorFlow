package com.mukminov;

import com.mukminov.util.GitHubUrlParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GitHubUrlParserTest {

    @Test
    void extractOwnerAndRepo_ShouldParseStandardGitHubUrl() {
        String[] result = GitHubUrlParser.extractOwnerAndRepo("https://github.com/octocat/hello-world");

        assertNotNull(result);
        assertArrayEquals(new String[]{"octocat", "hello-world"}, result);
    }

    @Test
    void extractOwnerAndRepo_ShouldStripTrailingGitSuffixOnly() {
        String[] result = GitHubUrlParser.extractOwnerAndRepo("https://github.com/octocat/my.github.repo.git");

        assertNotNull(result);
        assertArrayEquals(new String[]{"octocat", "my.github.repo"}, result);
    }

    @Test
    void extractOwnerAndRepo_ShouldRejectNonGitHubHost() {
        assertNull(GitHubUrlParser.extractOwnerAndRepo("https://evilgithub.com/octocat/repo"));
        assertNull(GitHubUrlParser.extractOwnerAndRepo("https://gitlab.com/octocat/repo"));
    }

    @Test
    void extractOwnerAndRepo_ShouldReturnNullForBlankOrInvalidUrls() {
        assertNull(GitHubUrlParser.extractOwnerAndRepo(null));
        assertNull(GitHubUrlParser.extractOwnerAndRepo("   "));
        assertNull(GitHubUrlParser.extractOwnerAndRepo("https://github.com/only-owner"));
    }
}
