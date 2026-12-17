package com.nexuscode.ai;

import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.json.JSONObject;

/**
 * GitHub AI Repo Controller & Remote Build Trigger.
 *
 * Pushes generated project files to a GitHub repository via the Contents API
 * (PUT /repos/{owner}/{repo}/contents/{path}) and triggers GitHub Actions builds
 * remotely from the phone (POST
 * /repos/{owner}/{repo}/actions/workflows/{workflow_id}/dispatches).
 *
 * Requires a GitHub Personal Access Token (PAT) with `repo` and
 * `actions:write` scopes, entered by the user in the Server/API tab.
 */
public class GitHubController {

    private static final String TAG = "GitHubController";
    private static final String API_BASE = "https://api.github.com";

    private final Context context;

    public GitHubController(Context context) {
        this.context = context.getApplicationContext();
    }

    /**
     * Push a single file to the repo.
     * If the file already exists, its current SHA is fetched first so the PUT
     * can replace it (GitHub requires the sha for updates).
     *
     * @return true on HTTP 200/201.
     */
    public boolean putFile(String pat, String owner, String repo, String path,
                           String content, String branch, String commitMessage) {
        if (pat == null || pat.isEmpty() || owner == null || repo == null || path == null) {
            Log.w(TAG, "putFile: missing credentials");
            return false;
        }
        String encodedPath;
        try {
            encodedPath = URLEncoder.encode(path, StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            encodedPath = path;
        }

        try {
            // Fetch existing SHA (needed to overwrite an existing file).
            String sha = null;
            String getUrl = API_BASE + "/repos/" + owner + "/" + repo + "/contents/"
                + encodedPath + "?ref=" + URLEncoder.encode(branch, StandardCharsets.UTF_8.name());
            HttpURLConnection getConn = (HttpURLConnection) new URL(getUrl).openConnection();
            getConn.setRequestMethod("GET");
            getConn.setConnectTimeout(15000);
            getConn.setReadTimeout(15000);
            getConn.setRequestProperty("Authorization", "token " + pat);
            getConn.setRequestProperty("Accept", "application/vnd.github+json");
            getConn.setRequestProperty("User-Agent", "NexusCodeAI/4.0");
            int gcode = getConn.getResponseCode();
            if (gcode == 200) {
                try (InputStream is = getConn.getInputStream();
                     BufferedReader r = new BufferedReader(
                         new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line);
                    JSONObject obj = new JSONObject(sb.toString());
                    sha = obj.optString("sha", null);
                }
            }
            getConn.disconnect();

            // PUT the file (create or update).
            String putUrl = API_BASE + "/repos/" + owner + "/" + repo + "/contents/"
                + encodedPath + "?ref=" + URLEncoder.encode(branch, StandardCharsets.UTF_8.name());
            HttpURLConnection conn = (HttpURLConnection) new URL(putUrl).openConnection();
            conn.setRequestMethod("PUT");
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(30000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Authorization", "token " + pat);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "NexusCodeAI/4.0");
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

            JSONObject body = new JSONObject();
            body.put("message", commitMessage != null ? commitMessage : "Add " + path + " via NEXUS CODE AI v4.0");
            body.put("content", Base64.getEncoder().encodeToString(
                content.getBytes(StandardCharsets.UTF_8)));
            body.put("branch", branch);
            if (sha != null) body.put("sha", sha);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            try (InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream()) {
                drain(is);
            }
            conn.disconnect();
            return code == 200 || code == 201;
        } catch (Exception e) {
            Log.e(TAG, "putFile failed: " + path, e);
            return false;
        }
    }

    /**
     * Trigger a GitHub Actions workflow run via repository_dispatch (workflow_dispatch).
     * {@code workflowId} can be the workflow filename (e.g. build.yml) or numeric id.
     */
    public boolean triggerBuild(String pat, String owner, String repo, String workflowId, String ref) {
        if (pat == null || pat.isEmpty() || owner == null || repo == null || workflowId == null) {
            Log.w(TAG, "triggerBuild: missing credentials");
            return false;
        }
        try {
            String urlStr = API_BASE + "/repos/" + owner + "/" + repo
                + "/actions/workflows/" + URLEncoder.encode(workflowId, StandardCharsets.UTF_8.name())
                + "/dispatches";
            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Authorization", "token " + pat);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "NexusCodeAI/4.0");
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

            String targetRef = ref != null ? ref : "main";
            String json = "{\"ref\":\"" + escapeJson(targetRef) + "\"}";

            try (OutputStream os = conn.getOutputStream()) {
                os.write(json.getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            try (InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream()) {
                drain(is);
            }
            conn.disconnect();
            // workflow_dispatch returns 204 No Content on success.
            return code == 200 || code == 201 || code == 204;
        } catch (Exception e) {
            Log.e(TAG, "triggerBuild failed", e);
            return false;
        }
    }

    // -------------------------- internals --------------------------

    private static void drain(InputStream is) throws Exception {
        if (is == null) return;
        try (InputStreamReader isr = new InputStreamReader(is, StandardCharsets.UTF_8);
             BufferedReader r = new BufferedReader(isr)) {
            while (r.readLine() != null) {
                // drain
            }
        }
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
}
