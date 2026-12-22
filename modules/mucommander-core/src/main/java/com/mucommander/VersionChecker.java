/*
 * Modified for AmberCommander in 2026.
 *
 * This file is part of muCommander, http://www.mucommander.com
 *
 * muCommander is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * muCommander is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.mucommander;

import com.mucommander.commons.io.StreamUtils;
import net.minidev.json.JSONValue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.math.BigInteger;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Checks GitHub for AmberCommander releases. Stable releases are compared by version number,
 * while nightly builds are compared by commit and build date.
 *
 * @author Maxence Bernard, Nicolas Rinaudo, Arik Hadas
 */
public class VersionChecker {
    private static final Logger LOGGER = LoggerFactory.getLogger(VersionChecker.class);
    public static final String RELEASES_URL = RuntimeConstants.GITHUB_URL + "/releases";
    private static final String LATEST_RELEASE_PAGE = RELEASES_URL + "/latest";
    private static final String RELEASE_TAG_PREFIX = RELEASES_URL + "/tag/";
    private static final Pattern STABLE_VERSION = Pattern.compile("v?([0-9]+)\\.([0-9]+)\\.([0-9]+)");
    private static final int TIMEOUT_MILLIS = 5_000;

    // - Constants --------------------------------------------------------------
    // --------------------------------------------------------------------------
    /** GitHub API URL for latest stable release. */
    private static final String GITHUB_LATEST_RELEASE_URL = "https://api.github.com/repos/mdraminski/ambercommander/releases/latest";
    /** GitHub API URL for nightly release by tag. */
    private static final String GITHUB_NIGHTLY_RELEASE_URL = "https://api.github.com/repos/mdraminski/ambercommander/releases/tags/nightly";
    /** GitHub API URL for getting tag reference. */
    private static final String GITHUB_TAG_REF_URL =
            "https://api.github.com/repos/mdraminski/ambercommander/git/ref/tags/nightly";

    // - Instance fields --------------------------------------------------------
    // --------------------------------------------------------------------------
    /** Tag name of the latest release. */
    private String tagName;
    /** Commit SHA of the latest release. */
    private String commitSha;
    /** Download URL for the release page. */
    private String htmlUrl;
    /** Date of the release in YYYYMMDD format. */
    private String releaseDate;

    @FunctionalInterface
    interface ReadFromURL {

        /**
         * Reads content from a URL.
         *
         * @param url
         *         the URL to read from
         * @return the response body as a string
         * @throws IOException
         *         if there was an error fetching the URL
         */
        String apply(String url) throws IOException;
    }

    public static class NoPublishedReleaseException extends Exception {
    }

    // - Initialisation ---------------------------------------------------------
    // --------------------------------------------------------------------------

    /**
     * Creates a new version checker instance.
     */
    private VersionChecker() {
    }

    /**
     * Checks if the current build is a nightly build based on the {@link RuntimeConstants#BUILD_NUMBER}.
     *
     * @return true if this is a nightly build (snapshot), false if it's a stable build
     */
    private static boolean isNightlyBuild() {
        return "snapshot".equals(RuntimeConstants.BUILD_NUMBER);
    }

    /**
     * Retrieves information about the latest release from GitHub using the REST API.
     * For nightly builds, checks for the latest nightly pre-release.
     * For stable builds, checks for the latest stable release.
     *
     * @return a description of the latest release of AmberCommander.
     * @throws IOException if the remote version could not be retrieved
     * @throws NoPublishedReleaseException if no release is published
     */
    public static VersionChecker getInstance() throws IOException, NoPublishedReleaseException {
        return getInstance(isNightlyBuild(), VersionChecker::readApiResponse, VersionChecker::readReleaseRedirect);
    }

    private static String readApiResponse(String url) throws IOException {
        var connection = openConnection(url);
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        try {
            int status = connection.getResponseCode();
            if (status == HttpURLConnection.HTTP_NOT_FOUND)
                throw new FileNotFoundException(url);
            if (status != HttpURLConnection.HTTP_OK)
                throw new IOException("Unexpected HTTP status " + status + " from " + url);

            try (var input = connection.getInputStream()) {
                return StreamUtils.readAsString(input);
            }
        } finally {
            connection.disconnect();
        }
    }

    private static String readReleaseRedirect(String url) throws IOException {
        var connection = openConnection(url);
        connection.setInstanceFollowRedirects(false);
        try {
            int status = connection.getResponseCode();
            if (status == HttpURLConnection.HTTP_NOT_FOUND)
                throw new FileNotFoundException(url);
            String location = connection.getHeaderField("Location");
            if (status < 300 || status >= 400 || location == null)
                throw new IOException("Expected a release redirect from " + url + ", got HTTP " + status);
            return location;
        } finally {
            connection.disconnect();
        }
    }

    private static HttpURLConnection openConnection(String url) throws IOException {
        var connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
        connection.setConnectTimeout(TIMEOUT_MILLIS);
        connection.setReadTimeout(TIMEOUT_MILLIS);
        return connection;
    }

    static VersionChecker getInstance(boolean nightly, ReadFromURL api, ReadFromURL releases)
            throws IOException, NoPublishedReleaseException {
        try {
            return getInstance(nightly, api);
        } catch (IOException | NoPublishedReleaseException apiFailure) {
            LOGGER.debug("GitHub API check failed, trying the public release page", apiFailure);
            try {
                return fromReleaseRedirect(releases.apply(LATEST_RELEASE_PAGE));
            } catch (IOException fallbackFailure) {
                if (apiFailure instanceof NoPublishedReleaseException && fallbackFailure instanceof FileNotFoundException)
                    throw (NoPublishedReleaseException) apiFailure;
                fallbackFailure.addSuppressed(apiFailure);
                throw fallbackFailure;
            }
        }
    }

    private static VersionChecker fromReleaseRedirect(String location) throws IOException {
        String target;
        try {
            target = URI.create(LATEST_RELEASE_PAGE).resolve(location).toString();
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid GitHub release redirect", e);
        }
        if (RELEASES_URL.equals(target))
            throw new FileNotFoundException("No latest release on GitHub");
        if (!target.startsWith(RELEASE_TAG_PREFIX))
            throw new IOException("Unexpected GitHub release redirect");

        String tag = target.substring(RELEASE_TAG_PREFIX.length());
        if (!STABLE_VERSION.matcher(tag).matches())
            throw new IOException("Unexpected version in GitHub release redirect");

        var version = new VersionChecker();
        version.tagName = tag;
        version.htmlUrl = target;
        return version;
    }

    /**
     * Retrieves information about the latest release from GitHub using the REST API.
     * Package-private method that allows injection of a custom {@link ReadFromURL} for testing.
     *
     * @param urlReader the reader to use for fetching release information
     * @return a description of the latest release of AmberCommander.
     * @throws IOException if the remote version could not be retrieved
     * @throws NoPublishedReleaseException if no release is published
     */
    static VersionChecker getInstance(boolean nightly, ReadFromURL urlReader)
            throws IOException, NoPublishedReleaseException {
        LOGGER.debug("Connecting to GitHub API to check for latest {} release", nightly ? "nightly" : "stable");

        try {
            if (nightly) {
                try {
                    var tag = readObject(urlReader.apply(GITHUB_TAG_REF_URL));
                    var object = tag.get("object");
                    var tagCommitSha = object instanceof Map<?, ?> ? readString((Map<?, ?>) object, "sha") : null;
                    if (tagCommitSha == null || tagCommitSha.isBlank()) {
                        throw new IOException("Could not extract commit SHA from nightly tag");
                    }

                    VersionChecker instance = new VersionChecker();
                    instance.parseRelease(urlReader.apply(GITHUB_NIGHTLY_RELEASE_URL));
                    instance.commitSha = tagCommitSha;
                    return instance;
                } catch (FileNotFoundException e) {
                    LOGGER.debug("No nightly release found. Checking published releases.");
                }
            }

            VersionChecker instance = new VersionChecker();
            instance.parseRelease(urlReader.apply(GITHUB_LATEST_RELEASE_URL));
            return instance;
        } catch (FileNotFoundException e) {
            throw new NoPublishedReleaseException();
        }
    }

    /**
     * Parses the JSON response from GitHub API to extract release information. Uses json-smart library for JSON
     * parsing. This method expects a single release object from either the /releases/latest or /releases/tags/{tag} endpoint.
     */
    private void parseRelease(String json) throws IOException {
        var release = readObject(json);
        String tag = readString(release, "tag_name");
        String url = readString(release, "html_url");
        if (tag == null || tag.isBlank() || url == null || url.isBlank()) {
            throw new IOException("GitHub did not return valid release information");
        }

        this.tagName = tag;
        this.htmlUrl = url;
        this.commitSha = readString(release, "target_commitish");

        LOGGER.debug("Found release: {}", this.tagName);
        LOGGER.debug("Commit SHA: {}", this.commitSha);
        LOGGER.debug("htmlUrl: {}", this.htmlUrl);

        // Extract published_at and format as YYYYMMDD
        String publishedAt = readString(release, "published_at");
        if (publishedAt != null && publishedAt.length() >= 10) {
            // Format: 2024-03-28T12:34:56Z -> 20240328
            this.releaseDate =
                    publishedAt.substring(0, 4) + publishedAt.substring(5, 7) + publishedAt.substring(8, 10);
        }
    }

    private static Map<?, ?> readObject(String json) throws IOException {
        Object value = JSONValue.parse(json);
        if (!(value instanceof Map<?, ?>))
            throw new IOException("GitHub did not return a JSON object");
        return (Map<?, ?>) value;
    }

    private static String readString(Map<?, ?> object, String key) {
        Object value = object.get(key);
        return value instanceof String ? (String) value : null;
    }

    // - Remote version information ---------------------------------------------
    // --------------------------------------------------------------------------

    /**
     * Checks whether a new version is available.
     * Compares stable tags numerically and uses commit hashes and build dates for nightlies.
     *
     * @return <code>true</code> if a newer version is available, <code>false</code> otherwise.
     */
    public boolean isNewVersionAvailable() {
        return isNewVersionAvailable(RuntimeConstants.VERSION, RuntimeConstants.GIT_HASH, RuntimeConstants.BUILD_DATE);
    }

    boolean isNewVersionAvailable(String currentVersion, String currentGitHash, String currentBuildDate) {
        var remote = STABLE_VERSION.matcher(tagName);
        var local = STABLE_VERSION.matcher(currentVersion);
        if (!remote.matches() || !local.matches())
            return isNewVersionAvailable(currentGitHash, currentBuildDate);

        for (int i = 1; i <= remote.groupCount(); i++) {
            int comparison = new BigInteger(remote.group(i)).compareTo(new BigInteger(local.group(i)));
            if (comparison != 0)
                return comparison > 0;
        }
        return false;
    }

    boolean isNewVersionAvailable(String currentGitHash, String currentBuildDate) {
        if (currentGitHash == null || currentGitHash.equals("?")) {
            LOGGER.debug("Current build number is unknown, cannot determine if new version is available");
            return false;
        }

        if (commitSha == null) {
            LOGGER.debug("Latest commit SHA is null, cannot determine if new version is available");
            return false;
        }

        // Normalize commit SHAs to compare (use first 7 characters if available)
        String normalizedLatest = commitSha.length() >= 7 ? commitSha.substring(0, 7) : commitSha;
        String normalizedCurrent = currentGitHash.length() >= 7 ? currentGitHash.substring(0, 7) : currentGitHash;

        boolean sameCommit = normalizedLatest.equalsIgnoreCase(normalizedCurrent);

        LOGGER.debug("Current commit: {}, Latest commit: {}, Same commit: {}", normalizedCurrent, normalizedLatest, sameCommit);

        // If commits are the same, we're up to date
        if (sameCommit) {
            return false;
        }

        // Commits are different - compare build dates to determine which is newer
        if (releaseDate == null || releaseDate.isEmpty()) {
            LOGGER.debug("Latest release date is unknown, cannot determine if new version is available");
            return false;
        }

        if (currentBuildDate == null || currentBuildDate.equals("?")) {
            LOGGER.debug("Current build date is unknown, cannot determine if new version is available");
            return false;
        }

        // Compare dates (format: YYYYMMDD) as strings - lexicographic comparison works for this format
        int dateComparison = releaseDate.compareTo(currentBuildDate);

        LOGGER.debug("Current build date: {}, Latest release date: {}, Comparison: {}", currentBuildDate,  releaseDate, dateComparison);

        // Return true if the latest release date is newer than current build date
        return dateComparison > 0;
    }

    /** Returns the numeric release version, or null for a non-versioned tag such as nightly. */
    public String getReleaseVersion() {
        return STABLE_VERSION.matcher(tagName).matches() ? tagName.replaceFirst("^v", "") : null;
    }

    /**
     * Returns the URL at which the latest release can be viewed on GitHub.
     *
     * @return the URL to the latest release page.
     */
    public String getDownloadURL() {
        return htmlUrl;
    }
}
