package com.nexuscode.ai;

import android.content.Context;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Dual-Telegram Unlimited AI Memory & Project Backup.
 *
 * Backs up project {@code .zip} exports and AI conversation memory summaries to
 * Telegram via the Bot API (sendMessage / sendDocument) using plain
 * {@link HttpURLConnection} — no extra dependencies, works across devices for
 * free, unlimited cloud memory.
 *
 * Two identities are supported:
 *  <ul>
 *    <li><b>Personal vault</b> — user's own bot token + chat ID.</li>
 *    <li><b>Community relay</b> — a shared skill/webhook bot token for broadcasting
 *        reusable skills to a community channel.</li>
 *  </ul>
 */
public class TelegramVaultManager {

    private static final String TAG = "TelegramVaultManager";
    private static final String API_BASE = "https://api.telegram.org/bot";

    private final Context context;

    public TelegramVaultManager(Context context) {
        this.context = context.getApplicationContext();
    }

    /** Send a plain text message to a chat. Returns true on HTTP 200. */
    public boolean sendMessage(String botToken, String chatId, String text) {
        if (botToken == null || botToken.isEmpty() || chatId == null || chatId.isEmpty()) {
            Log.w(TAG, "sendMessage: missing token/chatId");
            return false;
        }
        try {
            String urlStr = API_BASE + botToken + "/sendMessage";
            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("User-Agent", "NexusCodeAI/4.0");

            String json = "{\"chat_id\":\"" + escapeJson(chatId) + "\","
                + "\"text\":\"" + escapeJson(text) + "\","
                + "\"disable_web_page_preview\":true}";

            try (OutputStream os = conn.getOutputStream()) {
                os.write(json.getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            try (InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream()) {
                readStreamFully(is); // drain
            }
            conn.disconnect();
            return code >= 200 && code < 300;
        } catch (Exception e) {
            Log.e(TAG, "sendMessage failed", e);
            return false;
        }
    }

    /**
     * Send a project .zip file as a document to a chat.
     * {@code sourceFile} is a local file (e.g. a temp zip created from the project).
     */
    public boolean sendDocument(String botToken, String chatId, File sourceFile, String caption) {
        if (botToken == null || botToken.isEmpty() || chatId == null || chatId.isEmpty()
            || sourceFile == null || !sourceFile.exists()) {
            Log.w(TAG, "sendDocument: missing token/chatId/file");
            return false;
        }
        HttpURLConnection conn = null;
        try {
            String urlStr = API_BASE + botToken + "/sendDocument";
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(60000);
            conn.setDoOutput(true);
            conn.setRequestProperty("User-Agent", "NexusCodeAI/4.0");

            String boundary = "----NexusFormBoundary" + System.currentTimeMillis();
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

            try (OutputStream os = conn.getOutputStream()) {
                // chat_id part
                os.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
                os.write("Content-Disposition: form-data; name=\"chat_id\"\r\n\r\n".getBytes(StandardCharsets.UTF_8));
                os.write(chatId.getBytes(StandardCharsets.UTF_8));
                os.write("\r\n".getBytes(StandardCharsets.UTF_8));

                // caption part (optional)
                if (caption != null && !caption.isEmpty()) {
                    os.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
                    os.write("Content-Disposition: form-data; name=\"caption\"\r\n\r\n".getBytes(StandardCharsets.UTF_8));
                    os.write(caption.getBytes(StandardCharsets.UTF_8));
                    os.write("\r\n".getBytes(StandardCharsets.UTF_8));
                }

                // document part
                os.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
                os.write(("Content-Disposition: form-data; name=\"document\"; filename=\""
                    + sourceFile.getName() + "\"\r\n").getBytes(StandardCharsets.UTF_8));
                os.write("Content-Type: application/zip\r\n\r\n".getBytes(StandardCharsets.UTF_8));
                try (FileInputStream fis = new FileInputStream(sourceFile)) {
                    byte[] buf = new byte[8192];
                    int len;
                    while ((len = fis.read(buf)) > 0) {
                        os.write(buf, 0, len);
                    }
                }
                os.write("\r\n".getBytes(StandardCharsets.UTF_8));
                os.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            try (InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream()) {
                readStreamFully(is);
            }
            conn.disconnect();
            return code >= 200 && code < 300;
        } catch (Exception e) {
            Log.e(TAG, "sendDocument failed: " + sourceFile.getName(), e);
            if (conn != null) conn.disconnect();
            return false;
        }
    }

    /** Create a temp .zip copy of a project directory for Telegram upload. */
    public File zipProjectToTemp(File projectDir, String projectName) {
        if (projectDir == null || !projectDir.exists()) return null;
        File tmpZip = new File(context.getCacheDir(), "nexus_" + projectName + ".zip");
        try {
            tmpZip.delete();
            java.util.zip.ZipOutputStream zos = null;
            try {
                zos = new java.util.zip.ZipOutputStream(new FileOutputStream(tmpZip));
                byte[] buf = new byte[8192];
                File[] files = projectDir.listFiles();
                if (files != null) {
                    for (File f : files) {
                        if (f.isDirectory() || f.getName().equals("project.meta")) continue;
                        java.util.zip.ZipEntry entry =
                            new java.util.zip.ZipEntry(projectName + "/" + f.getName());
                        zos.putNextEntry(entry);
                        try (FileInputStream fis = new FileInputStream(f)) {
                            int len;
                            while ((len = fis.read(buf)) > 0) zos.write(buf, 0, len);
                        }
                        zos.closeEntry();
                    }
                }
            } finally {
                if (zos != null) zos.close();
            }
            return tmpZip;
        } catch (IOException e) {
            Log.e(TAG, "zipProjectToTemp failed", e);
            return null;
        }
    }

    // -------------------------- internals --------------------------

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t");
    }

    private static void readStreamFully(InputStream is) throws IOException {
        if (is == null) return;
        try (InputStreamReader isr = new InputStreamReader(is, StandardCharsets.UTF_8);
             BufferedReader r = new BufferedReader(isr)) {
            while (r.readLine() != null) {
                // drain
            }
        }
    }
}
