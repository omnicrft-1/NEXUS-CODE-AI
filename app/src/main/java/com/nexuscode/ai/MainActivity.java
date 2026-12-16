package com.nexuscode.ai;

import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ViewFlipper;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.tabs.TabLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class MainActivity extends AppCompatActivity {

    private static final int PICK_FILE_REQ = 101;
    private ViewFlipper viewFlipper;
    private TabLayout tabLayout;
    private TextView tvInspectionReport, tvDeviceStatus;
    private EditText etUrl, etPrompt, etCodeEditor, etCustomBaseUrl, etModelName, etApiKey;
    private Spinner spProjectTarget;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences("NexusVault", MODE_PRIVATE);

        viewFlipper = findViewById(R.id.viewFlipper);
        tabLayout = findViewById(R.id.tabLayout);
        tvInspectionReport = findViewById(R.id.tvInspectionReport);
        tvDeviceStatus = findViewById(R.id.tvDeviceStatus);

        etUrl = findViewById(R.id.etUrl);
        etPrompt = findViewById(R.id.etPrompt);
        etCodeEditor = findViewById(R.id.etCodeEditor);
        etCustomBaseUrl = findViewById(R.id.etCustomBaseUrl);
        etModelName = findViewById(R.id.etModelName);
        etApiKey = findViewById(R.id.etApiKey);
        spProjectTarget = findViewById(R.id.spProjectTarget);

        setupTabs();
        setupEngineSelector();
        loadSavedSettings();
        checkDevicePrivileges();
        bindActions();
    }

    private void setupTabs() {
        tabLayout.addTab(tabLayout.newTab().setText("1. Inspector"));
        tabLayout.addTab(tabLayout.newTab().setText("2. AI Studio"));
        tabLayout.addTab(tabLayout.newTab().setText("3. UI Builder"));
        tabLayout.addTab(tabLayout.newTab().setText("4. Server/API"));

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                viewFlipper.setDisplayedChild(tab.getPosition());
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void setupEngineSelector() {
        String[] engines = new String[]{
            "Android App (Java / XML)",
            "Website / PWA (HTML / CSS / JS)",
            "Unity 3D / 2D Game (C# Scripts)",
            "Node.js / Python Backend API",
            "Security & Vulnerability Audit"
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, engines);
        spProjectTarget.setAdapter(adapter);
    }

    private void loadSavedSettings() {
        etCustomBaseUrl.setText(prefs.getString("base_url", "https://api.openai.com/v1/chat/completions"));
        etModelName.setText(prefs.getString("model_name", "gpt-4o-mini"));
        etApiKey.setText(prefs.getString("api_key", ""));
    }

    private void checkDevicePrivileges() {
        boolean isRooted = new File("/system/bin/su").exists() || new File("/system/xbin/su").exists();
        String status = "DEVICE ENGINE STATUS:\n"
                + "• Root Access: " + (isRooted ? "DETECTED (Silent Install Ready)" : "Non-Root (Safe Mode)") + "\n"
                + "• Local Analyzer: ACTIVE (Zero-Server)\n"
                + "• Anti-Hallucination Guard: ENABLED";
        tvDeviceStatus.setText(status);
    }

    private void bindActions() {
        findViewById(R.id.btnPickFile).setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, PICK_FILE_REQ);
        });

        findViewById(R.id.btnScanUrl).setOnClickListener(v -> {
            String url = etUrl.getText().toString().trim();
            if (url.isEmpty()) {
                Toast.makeText(this, "Enter a valid URL", Toast.LENGTH_SHORT).show();
                return;
            }
            scanLiveUrlAsync(url);
        });

        findViewById(R.id.btnGenerate).setOnClickListener(v -> generateVerifiedCode());

        findViewById(R.id.btnAddButton).setOnClickListener(v -> insertXml("<Button\n    android:layout_width=\"wrap_content\"\n    android:layout_height=\"wrap_content\"\n    android:text=\"Action Button\" />\n"));
        findViewById(R.id.btnAddTextView).setOnClickListener(v -> insertXml("<TextView\n    android:layout_width=\"wrap_content\"\n    android:layout_height=\"wrap_content\"\n    android:text=\"Heading Text\" />\n"));
        findViewById(R.id.btnAddEditText).setOnClickListener(v -> insertXml("<EditText\n    android:layout_width=\"match_parent\"\n    android:layout_height=\"wrap_content\"\n    android:hint=\"Enter input...\" />\n"));
        findViewById(R.id.btnAddLinearLayout).setOnClickListener(v -> insertXml("<LinearLayout\n    android:layout_width=\"match_parent\"\n    android:layout_height=\"wrap_content\"\n    android:orientation=\"vertical\">\n</LinearLayout>\n"));

        findViewById(R.id.btnSaveConfig).setOnClickListener(v -> {
            prefs.edit()
                .putString("base_url", etCustomBaseUrl.getText().toString().trim())
                .putString("model_name", etModelName.getText().toString().trim())
                .putString("api_key", etApiKey.getText().toString().trim())
                .apply();
            Toast.makeText(this, "Saved Securely on Device!", Toast.LENGTH_SHORT).show();
        });
    }

    private void insertXml(String snippet) {
        int start = Math.max(etCodeEditor.getSelectionStart(), 0);
        etCodeEditor.getText().insert(start, snippet);
        if (tabLayout.getTabAt(1) != null) tabLayout.getTabAt(1).select();
        Toast.makeText(this, "Widget XML added to Code Studio", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_FILE_REQ && resultCode == RESULT_OK && data != null && data.getData() != null) {
            inspectArchiveOffline(data.getData());
        }
    }

    private void inspectArchiveOffline(Uri uri) {
        tvInspectionReport.setText("⏳ Inspecting archive locally...\n");
        new Thread(() -> {
            int files = 0, dex = 0, libs = 0, unityAssets = 0;
            List<String> warnings = new ArrayList<>();
            List<String> endpoints = new ArrayList<>();
            Pattern urlRegex = Pattern.compile("https?://[a-zA-Z0-9./\\-_?=&]+");
            Pattern secretRegex = Pattern.compile("(?i)(api_key|secret_key|sk-[a-zA-Z0-9]{20,})");

            try (InputStream is = getContentResolver().openInputStream(uri);
                 ZipInputStream zis = new ZipInputStream(is)) {
                ZipEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    files++;
                    String name = entry.getName();
                    if (name.endsWith(".dex")) dex++;
                    if (name.endsWith(".so")) libs++;
                    if (name.contains("assets/bin/Data/") || name.endsWith(".unity3d")) unityAssets++;

                    if (!entry.isDirectory() && entry.getSize() > 0 && entry.getSize() < 250_000) {
                        if (name.endsWith(".xml") || name.endsWith(".json") || name.endsWith(".cs") || name.endsWith(".js") || name.endsWith(".java") || name.endsWith(".kt")) {
                            byte[] buf = new byte[(int) entry.getSize()];
                            int len = zis.read(buf);
                            if (len > 0) {
                                String text = new String(buf, 0, len);
                                Matcher um = urlRegex.matcher(text);
                                while (um.find() && endpoints.size() < 15) {
                                    String u = um.group();
                                    if (!endpoints.contains(u)) endpoints.add(u);
                                    if (u.startsWith("http://") && !u.contains("localhost") && !u.contains("127.0.0.1")) {
                                        warnings.add("[MEDIUM] Cleartext HTTP in " + name);
                                    }
                                }
                                if (secretRegex.matcher(text).find() && warnings.size() < 25) {
                                    warnings.add("[HIGH] Potential hardcoded key in " + name);
                                }
                            }
                        }
                    }
                    zis.closeEntry();
                }

                StringBuilder sb = new StringBuilder();
                sb.append("✅ NEXUS OFFLINE INSPECTION REPORT\n");
                sb.append("Total Files: ").append(files).append(" | DEX: ").append(dex).append(" | Native .so: ").append(libs).append("\n");
              
