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
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * PC-Style Local Project & File Storage Manager for NEXUS CODE AI v3.0.
 *
 * Manages a real local workspace directory inside app external files dir
 * ({@code getExternalFilesDir("NexusProjects")}). Users can create named
 * multi-file projects (Android, Web/PWA, Unity C#, Roblox Luau, Node/Python),
 * create/open/edit/delete files inside each project, switch between files, and
 * export any project as a .zip file (written to a Storage Access Framework URI
 * so it can be shared or saved anywhere without special storage permissions).
 */
public class ProjectStorageManager {

    private static final String TAG = "ProjectStorageManager";
    private static final String WORKSPACE_FOLDER = "NexusProjects";
    private static final String META_FILE = "project.meta";

    // Supported project types.
    public static final String TYPE_ANDROID = "Android";
    public static final String TYPE_WEB_PWA = "Web/PWA";
    public static final String TYPE_UNITY = "Unity C#";
    public static final String TYPE_ROBLOX = "Roblox Luau";
    public static final String TYPE_NODE_PYTHON = "Node/Python";
    public static final String TYPE_PYTHON = "Python";
    public static final String TYPE_NODE = "Node.js";

    private final Context context;
    private final File workspaceDir;

    public ProjectStorageManager(Context context) {
        this.context = context.getApplicationContext();
        this.workspaceDir = context.getExternalFilesDir(WORKSPACE_FOLDER);
        if (workspaceDir != null && !workspaceDir.exists()) {
            workspaceDir.mkdirs();
        }
    }

    /** Returns the workspace directory, or null if external files dir is unavailable. */
    public File getWorkspaceDir() {
        return workspaceDir;
    }

    public boolean isWorkspaceAvailable() {
        return workspaceDir != null && workspaceDir.exists();
    }

    /** Returns all project names sorted alphabetically. */
    public List<String> listProjects() {
        List<String> projects = new ArrayList<>();
        if (workspaceDir == null) return projects;
        File[] dirs = workspaceDir.listFiles(File::isDirectory);
        if (dirs != null) {
            for (File d : dirs) projects.add(d.getName());
        }
        Collections.sort(projects);
        return projects;
    }

    /**
     * Creates a named multi-file project directory with a {@code project.meta}
     * descriptor recording name, type, and creation timestamp.
     *
     * @return true if the project was created; false if it already exists or on error.
     */
    public boolean createProject(String projectName, String type) {
        if (workspaceDir == null || projectName == null || projectName.trim().isEmpty()) {
            return false;
        }
        String safe = sanitize(projectName);
        if (safe.isEmpty()) return false;
        File projectDir = new File(workspaceDir, safe);
        if (projectDir.exists()) return false;
        if (!projectDir.mkdirs()) return false;
        return writeMeta(projectDir, safe, type != null ? type : TYPE_WEB_PWA);
    }

    /**
     * Seeds a freshly created project with multi-language starter template files
     * so the user immediately has a compilable skeleton for the chosen engine.
     * Called right after {@link #createProject}.
     */
    public boolean seedTemplate(String projectName, String type) {
        File projectDir = getProjectDir(projectName);
        if (projectDir == null || !projectDir.exists()) return false;
        String[][] files = templateFiles(type);
        if (files == null) return true; // no template defined -> empty project is fine
        boolean ok = true;
        for (String[] entry : files) {
            if (!writeFile(projectName, entry[0], entry[1])) {
                ok = false;
            }
        }
        return ok;
    }

    /** Returns starter [filename, content] pairs for a project type, or null. */
    private static String[][] templateFiles(String type) {
        if (TYPE_ANDROID.equals(type)) {
            return new String[][]{
                {"MainActivity.java",
                    "package com.example.myapp;\n"
                    + "\n"
                    + "import android.os.Bundle;\n"
                    + "import androidx.appcompat.app.AppCompatActivity;\n"
                    + "\n"
                    + "public class MainActivity extends AppCompatActivity {\n"
                    + "    @Override\n"
                    + "    protected void onCreate(Bundle savedInstanceState) {\n"
                    + "        super.onCreate(savedInstanceState);\n"
                    + "        setContentView(R.layout.activity_main);\n"
                    + "    }\n"
                    + "}\n"},
                {"activity_main.xml",
                    "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                    + "<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
                    + "    android:layout_width=\"match_parent\"\n"
                    + "    android:layout_height=\"match_parent\"\n"
                    + "    android:orientation=\"vertical\">\n"
                    + "    <TextView\n"
                    + "        android:layout_width=\"wrap_content\"\n"
                    + "        android:layout_height=\"wrap_content\"\n"
                    + "        android:text=\"Hello, Nexus\"\n"
                    + "        android:textSize=\"20sp\"/>\n"
                    + "</LinearLayout>\n"},
                {"AndroidManifest.xml",
                    "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                    + "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
                    + "    package=\"com.example.myapp\">\n"
                    + "    <application\n"
                    + "        android:label=\"My App\"\n"
                    + "        android:theme=\"@style/Theme.AppCompat.Light\">\n"
                    + "        <activity android:name=\".MainActivity\" android:exported=\"true\">\n"
                    + "            <intent-filter>\n"
                    + "                <action android:name=\"android.intent.action.MAIN\"/>\n"
                    + "                <category android:name=\"android.intent.category.LAUNCHER\"/>\n"
                    + "            </intent-filter>\n"
                    + "        </activity>\n"
                    + "    </application>\n"
                    + "</manifest>\n"}
            };
        }
        if (TYPE_WEB_PWA.equals(type)) {
            return new String[][]{
                {"index.html",
                    "<!DOCTYPE html>\n"
                    + "<html lang=\"en\">\n"
                    + "<head><meta charset=\"UTF-8\"><title>Nexus PWA</title></head>\n"
                    + "<body><h1>Hello, Nexus PWA</h1><script src=\"app.js\"></script></body>\n"
                    + "</html>\n"},
                {"style.css",
                    "body { font-family: system-ui; background: #f7f5f0; color: #1a1a1a; padding: 2rem; }\n"
                    + "h1 { color: #ff5a1f; }\n"},
                {"app.js",
                    "console.log('Nexus PWA ready');\n"
                    + "document.querySelector('h1').textContent = 'PWA loaded ✅';\n"},
                {"manifest.json",
                    "{\"name\":\"Nexus PWA\",\"short_name\":\"Nexus\",\"start_url\":\"/index.html\",\"display\":\"standalone\"}\n"}
            };
        }
        if (TYPE_UNITY.equals(type)) {
            return new String[][]{
                {"Player.cs",
                    "using UnityEngine;\n"
                    + "\n"
                    + "public class Player : MonoBehaviour {\n"
                    + "    void Update() {\n"
                    + "        if (Input.GetKey(KeyCode.Space)) {\n"
                    + "            Debug.Log(\"Nexus Unity action\");\n"
                    + "        }\n"
                    + "    }\n"
                    + "}\n"},
                {"GameManager.cs",
                    "using UnityEngine;\n"
                    + "\n"
                    + "public class GameManager : MonoBehaviour {\n"
                    + "    void Start() { Debug.Log(\"Nexus Unity game started\"); }\n"
                    + "}\n"}
            };
        }
        if (TYPE_ROBLOX.equals(type)) {
            return new String[][]{
                {"ServerScript.lua",
                    "-- Nexus Roblox server script\n"
                    + "print(\"Nexus Roblox server running\")\n"},
                {"LocalScript.lua",
                    "-- Nexus Roblox local script\n"
                    + "print(\"Nexus Roblox client running\")\n"}
            };
        }
        if (TYPE_PYTHON.equals(type)) {
            return new String[][]{
                {"main.py",
                    "def main():\n"
                    + '    print("Hello, Nexus Python")\n'
                    + "\n"
                    + "if __name__ == \"__main__\":\n"
                    + "    main()\n"},
                {"requirements.txt", "\n"}
            };
        }
        if (TYPE_NODE.equals(type) || TYPE_NODE_PYTHON.equals(type)) {
            return new String[][]{
                {"index.js",
                    "console.log('Nexus Node.js ready');\n"
                    + "const http = require('http');\n"
                    + "http.createServer((req, res) => {\n"
                    + "    res.end('Hello, Nexus');\n"
                    + "}).listen(3000);\n"},
                {"package.json",
                    "{\"name\":\"nexus-app\",\"version\":\"1.0.0\",\"main\":\"index.js\"}\n"}
            };
        }
        return null;
    }

    /** Deletes a project directory and all of its files. */
    public boolean deleteProject(String projectName) {
        if (workspaceDir == null || projectName == null) return false;
        File projectDir = new File(workspaceDir, sanitize(projectName));
        if (!projectDir.exists()) return false;
        return deleteRecursive(projectDir);
    }

    /** Returns all files (non-meta) inside a project, sorted by name. */
    public List<String> listFiles(String projectName) {
        List<String> files = new ArrayList<>();
        File projectDir = getProjectDir(projectName);
        if (projectDir == null || !projectDir.exists()) return files;
        File[] list = projectDir.listFiles();
        if (list != null) {
            for (File f : list) {
                if (f.isFile() && !f.getName().equals(META_FILE)) {
                    files.add(f.getName());
                }
            }
        }
        Collections.sort(files);
        return files;
    }

    /** Returns the project directory for a given project name, or null if unavailable. */
    public File getProjectDir(String projectName) {
        if (workspaceDir == null || projectName == null) return null;
        return new File(workspaceDir, sanitize(projectName));
    }

    /** Returns the File for a specific file inside a project. */
    public File getProjectFile(String projectName, String fileName) {
        File dir = getProjectDir(projectName);
        if (dir == null) return null;
        return new File(dir, sanitize(fileName));
    }

    /** Reads a text file's full content from a project. Returns null on error. */
    public String readFile(String projectName, String fileName) {
        File file = getProjectFile(projectName, fileName);
        if (file == null || !file.exists()) return null;
        StringBuilder sb = new StringBuilder();
        try (InputStream is = new FileInputStream(file);
             InputStreamReader isr = new InputStreamReader(is, StandardCharsets.UTF_8);
             BufferedReader r = new BufferedReader(isr)) {
            String line;
            while ((line = r.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (IOException e) {
            Log.e(TAG, "readFile failed: " + fileName, e);
            return null;
        }
        return sb.toString();
    }

    /** Writes (creates or overwrites) a text file inside a project. */
    public boolean writeFile(String projectName, String fileName, String content) {
        File file = getProjectFile(projectName, fileName);
        if (file == null) return false;
        File dir = file.getParentFile();
        if (dir != null && !dir.exists() && !dir.mkdirs()) return false;
        try (OutputStream os = new FileOutputStream(file);
             OutputStreamWriter w = new OutputStreamWriter(os, StandardCharsets.UTF_8)) {
            w.write(content != null ? content : "");
            return true;
        } catch (IOException e) {
            Log.e(TAG, "writeFile failed: " + fileName, e);
            return false;
        }
    }

    /** Deletes a single file inside a project. */
    public boolean deleteFile(String projectName, String fileName) {
        File file = getProjectFile(projectName, fileName);
        if (file == null || !file.exists()) return false;
        return file.delete();
    }

    /**
     * Exports a project as a .zip file to a Storage Access Framework output URI
     * (obtained via {@code Intent.ACTION_CREATE_DOCUMENT}). All project files
     * (except project.meta) are zipped under a top-level folder named after the
     * project. The caller can share the same outputUri via {@code ACTION_SEND}.
     */
    public boolean exportProjectAsZip(String projectName, Uri outputUri) {
        File projectDir = getProjectDir(projectName);
        if (projectDir == null || !projectDir.exists() || outputUri == null) {
            return false;
        }
        ParcelFileDescriptor pfd = null;
        FileOutputStream fos = null;
        ZipOutputStream zos = null;
        try {
            pfd = context.getContentResolver().openFileDescriptor(outputUri, "w");
            if (pfd == null) return false;
            fos = new FileOutputStream(pfd.getFileDescriptor());
            zos = new ZipOutputStream(fos);
            byte[] buf = new byte[8192];
            File[] files = projectDir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f.isDirectory() || f.getName().equals(META_FILE)) continue;
                    String entryName = projectName + "/" + f.getName();
                    ZipEntry entry = new ZipEntry(entryName);
                    zos.putNextEntry(entry);
                    try (FileInputStream fis = new FileInputStream(f)) {
                        int len;
                        while ((len = fis.read(buf)) > 0) {
                            zos.write(buf, 0, len);
                        }
                    }
                    zos.closeEntry();
                }
            }
            return true;
        } catch (IOException e) {
            Log.e(TAG, "exportProjectAsZip failed: " + projectName, e);
            return false;
        } finally {
            try { if (zos != null) zos.close(); } catch (IOException ignored) {}
            try { if (fos != null) fos.close(); } catch (IOException ignored) {}
            try { if (pfd != null) pfd.close(); } catch (IOException ignored) {}
        }
    }

    /** Returns the project type stored in project.meta, or null if unknown. */
    public String getProjectType(String projectName) {
        File meta = new File(getProjectDir(projectName), META_FILE);
        if (meta == null || !meta.exists()) return null;
        String content = readRaw(meta);
        if (content == null) return null;
        for (String line : content.split("\n")) {
            if (line.startsWith("type=")) return line.substring(5).trim();
        }
        return null;
    }

    // -------------------------- internals --------------------------

    private boolean writeMeta(File projectDir, String name, String type) {
        File meta = new File(projectDir, META_FILE);
        String stamp = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT).format(new Date());
        StringBuilder sb = new StringBuilder();
        sb.append("name=").append(name).append('\n');
        sb.append("type=").append(type).append('\n');
        sb.append("created=").append(stamp).append('\n');
        try (OutputStream os = new FileOutputStream(meta);
             OutputStreamWriter w = new OutputStreamWriter(os, StandardCharsets.UTF_8)) {
            w.write(sb.toString());
            return true;
        } catch (IOException e) {
            Log.e(TAG, "writeMeta failed", e);
            return false;
        }
    }

    private String readRaw(File file) {
        StringBuilder sb = new StringBuilder();
        try (InputStream is = new FileInputStream(file);
             InputStreamReader isr = new InputStreamReader(is, StandardCharsets.UTF_8);
             BufferedReader r = new BufferedReader(isr)) {
            String line;
            while ((line = r.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (IOException e) {
            Log.e(TAG, "readRaw failed: " + file.getName(), e);
            return null;
        }
        return sb.toString();
    }

    private boolean deleteRecursive(File file) {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                if (child.isDirectory()) {
                    if (!deleteRecursive(child)) return false;
                } else if (!child.delete()) {
                    return false;
                }
            }
        }
        return file.delete();
    }

    /** Sanitizes a name to a safe filesystem segment (no path traversal). */
    private static String sanitize(String name) {
        String safe = name.trim().replace(File.separatorChar, '_');
        safe = safe.replace('/', '_').replace('\\', '_');
        // Guard against "." and ".."
        if (safe.equals(".") || safe.equals("..") || safe.isEmpty()) {
            safe = "project";
        }
        return safe;
    }
}
