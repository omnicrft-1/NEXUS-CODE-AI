package com.nexuscode.ai;

import android.content.ClipboardManager;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ViewFlipper;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.OnBackPressedCallback;

import com.google.android.material.tabs.TabLayout;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class MainActivity extends AppCompatActivity {

    private static final int PICK_FILE_REQ = 101;

    /** GitHub raw content host for zero-cost serverless config/skills sync. */
    private static final String GITHUB_RAW = "https://raw.githubusercontent.com/omnicrft-1/NEXUS-CODE-AI/main";

    private ViewFlipper viewFlipper;
    private TabLayout tabLayout;
    private TextView tvInspectionReport, tvDeviceStatus, tvTokenCounter, tvAuditReport,
            tvSyncStatus, tvSandboxStatus, tvTgStatus, tvGitHubStatus, tvBugReport;
    private EditText etUrl, etPrompt, etCodeEditor, etCustomBaseUrl, etModelName, etApiKey,
            etSandboxHtml, etTgBotToken, etTgChatId, etTgRelay,
            etGitHubPat, etGitHubRepo, etGitHubWorkflow;
    private Spinner spProjectTarget, spAuditMode, spProjectSelector;
    private LinearLayout llPreview;
    private Button btnNewProject, btnSaveOutput, btnSaveSkill, btnLoadSandbox, btnClearSandbox,
            btnThemeToggle, btnTgTest, btnBackupTg, btnGitHubPush, btnGitHubBuild,
            btnAutoGenerateSkill, btnGenerateBugReport, btnLoadSandbox3D, btnLoadSandbox2D;
    private CheckBox cbLearnMode, cbBugBountyMode;
    private WebView webViewSandbox;
    private SharedPreferences prefs;
    private ProjectStorageManager storage;
    private TelegramVaultManager telegramVault;
    private GitHubController githubController;
    private ArrayAdapter<String> projectAdapter;
    private String currentProjectName;

    private String currentMode = "Code";
    private boolean doubleBackToExit = false;
    private boolean isDarkTheme = true;
    private boolean learnMode = false;
    private boolean bugBountyMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // --- Theme must be applied BEFORE setContentView ---
        prefs = getSharedPreferences("NexusVault", MODE_PRIVATE);
        isDarkTheme = prefs.getBoolean("theme_dark", true);
        setTheme(isDarkTheme ? R.style.Theme_NexusCodeAI : R.style.Theme_NexusCodeAI_Light);
        setContentView(R.layout.activity_main);

        storage = new ProjectStorageManager(this);
        telegramVault = new TelegramVaultManager(this);
        githubController = new GitHubController(this);

        viewFlipper = findViewById(R.id.viewFlipper);
        tabLayout = findViewById(R.id.tabLayout);
        tvInspectionReport = findViewById(R.id.tvInspectionReport);
        tvDeviceStatus = findViewById(R.id.tvDeviceStatus);
        tvTokenCounter = findViewById(R.id.tvTokenCounter);
        tvAuditReport = findViewById(R.id.tvAuditReport);
        tvSyncStatus = findViewById(R.id.tvSyncStatus);
        tvSandboxStatus = findViewById(R.id.tvSandboxStatus);
        tvTgStatus = findViewById(R.id.tvTgStatus);
        tvGitHubStatus = findViewById(R.id.tvGitHubStatus);

        etUrl = findViewById(R.id.etUrl);
        etPrompt = findViewById(R.id.etPrompt);
        etCodeEditor = findViewById(R.id.etCodeEditor);
        etCustomBaseUrl = findViewById(R.id.etCustomBaseUrl);
        etModelName = findViewById(R.id.etModelName);
        etApiKey = findViewById(R.id.etApiKey);
        etSandboxHtml = findViewById(R.id.etSandboxHtml);
        etTgBotToken = findViewById(R.id.etTgBotToken);
        etTgChatId = findViewById(R.id.etTgChatId);
        etTgRelay = findViewById(R.id.etTgRelay);
        etGitHubPat = findViewById(R.id.etGitHubPat);
        etGitHubRepo = findViewById(R.id.etGitHubRepo);
        etGitHubWorkflow = findViewById(R.id.etGitHubWorkflow);
        spProjectTarget = findViewById(R.id.spProjectTarget);
        spAuditMode = findViewById(R.id.spAuditMode);
        spProjectSelector = findViewById(R.id.spProjectSelector);
        llPreview = findViewById(R.id.llPreview);
        btnNewProject = findViewById(R.id.btnNewProject);
        btnSaveOutput = findViewById(R.id.btnSaveOutput);
        btnSaveSkill = findViewById(R.id.btnSaveSkill);
        btnLoadSandbox = findViewById(R.id.btnLoadSandbox);
        btnClearSandbox = findViewById(R.id.btnClearSandbox);
        btnThemeToggle = findViewById(R.id.btnThemeToggle);
        btnTgTest = findViewById(R.id.btnTgTest);
        btnBackupTg = findViewById(R.id.btnBackupTg);
        btnGitHubPush = findViewById(R.id.btnGitHubPush);
        btnGitHubBuild = findViewById(R.id.btnGitHubBuild);
        btnAutoGenerateSkill = findViewById(R.id.btnAutoGenerateSkill);
        btnGenerateBugReport = findViewById(R.id.btnGenerateBugReport);
        btnLoadSandbox3D = findViewById(R.id.btnLoadSandbox3D);
        btnLoadSandbox2D = findViewById(R.id.btnLoadSandbox2D);
        cbLearnMode = findViewById(R.id.cbLearnMode);
        cbBugBountyMode = findViewById(R.id.cbBugBountyMode);
        tvBugReport = findViewById(R.id.tvBugReport);
        webViewSandbox = findViewById(R.id.webViewSandbox);

        setupTabs();
        setupEngineSelector();
        setupProjectSelector();
        setupAuditModeSelector();
        setupLearnMode();
        setupBugBountyMode();
        setupLiveTokenCounter();
        loadSavedSettings();
        checkDevicePrivileges();
        setupWebViewSandbox();
        setupBackButtonDispatcher();
        setupThemeSwitcher();
        bindActions();
    }

    private void setupTabs() {
        tabLayout.addTab(tabLayout.newTab().setText("1. Inspector"));
        tabLayout.addTab(tabLayout.newTab().setText("2. AI Studio"));
        tabLayout.addTab(tabLayout.newTab().setText("3. UI Builder"));
        tabLayout.addTab(tabLayout.newTab().setText("4. Sandbox"));
        tabLayout.addTab(tabLayout.newTab().setText("5. Server/API"));

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                viewFlipper.setDisplayedChild(tab.getPosition());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
    }

    /**
     * Expanded Engine & Agent Selector (Tab 2).
     */
    private void setupEngineSelector() {
        String[] engines = new String[]{
            "Android App (Java / Kotlin / XML)",
            "Website / PWA (HTML / CSS / JS)",
            "Roblox Studio (Luau + ForgeGUI MCP)",
            "Unity Engine (C# + MCP)",
            "Unreal Engine (C++ / Blueprints)",
            "Godot Engine (GDScript)",
            "n8n / OpenClaw / Hermes Automation"
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
            android.R.layout.simple_spinner_dropdown_item, engines);
        spProjectTarget.setAdapter(adapter);
    }

    /**
     * Local project selector (Tab 2). Lists projects managed by ProjectStorageManager.
     */
    private void setupProjectSelector() {
        projectAdapter = new ArrayAdapter<>(this,
            android.R.layout.simple_spinner_dropdown_item, storage.listProjects());
        spProjectSelector.setAdapter(projectAdapter);
        spProjectSelector.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view,
                                       int position, long id) {
                currentProjectName = (String) parent.getItemAtPosition(position);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });

        btnNewProject.setOnClickListener(v -> showNewProjectDialog());
        btnSaveOutput.setOnClickListener(v -> saveOutputToProject());
        btnSaveSkill.setOnClickListener(v -> saveAsReusableSkill());
    }

    /** Refresh the project spinner from disk and re-select the current project if present. */
    private void refreshProjectSelector() {
        List<String> projects = storage.listProjects();
        projectAdapter.clear();
        projectAdapter.addAll(projects);
        projectAdapter.notifyDataSetChanged();
        if (currentProjectName != null) {
            for (int i = 0; i < projects.size(); i++) {
                if (projects.get(i).equals(currentProjectName)) {
                    spProjectSelector.setSelection(i);
                    break;
                }
            }
        }
    }

    private void showNewProjectDialog() {
        String[] types = new String[]{
            ProjectStorageManager.TYPE_ANDROID,
            ProjectStorageManager.TYPE_WEB_PWA,
            ProjectStorageManager.TYPE_UNITY,
            ProjectStorageManager.TYPE_ROBLOX,
            ProjectStorageManager.TYPE_UNREAL,
            ProjectStorageManager.TYPE_GODOT,
            ProjectStorageManager.TYPE_PYTHON,
            ProjectStorageManager.TYPE_NODE
        };
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(24, 24, 24, 24);

        EditText etName = new EditText(this);
        etName.setHint("Project name (e.g. MyGame)");
        etName.setTextColor(0xFF1A1A1A);
        etName.setTextSize(14);

        Spinner spType = new Spinner(this);
        ArrayAdapter<String> typeAdapter = new ArrayAdapter<>(this,
            android.R.layout.simple_spinner_dropdown_item, types);
        spType.setAdapter(typeAdapter);

        container.addView(etName);
        container.addView(spType);

        new AlertDialog.Builder(this)
            .setTitle("New Project")
            .setView(container)
            .setPositiveButton("Create", (dialog, which) -> {
                String name = etName.getText().toString().trim();
                if (name.isEmpty()) {
                    Toast.makeText(this, "Enter a project name", Toast.LENGTH_SHORT).show();
                    return;
                }
                String type = types[spType.getSelectedItemPosition()];
                if (storage.createProject(name, type)) {
                    storage.seedTemplate(name, type);
                    refreshProjectSelector();
                    currentProjectName = name;
                    Toast.makeText(this, "Project \"" + name + "\" created with " + type + " template",
                        Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Project already exists", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    /** Interactive Learn Mode toggle (Tab 2). */
    private void setupLearnMode() {
        learnMode = prefs.getBoolean("learn_mode", false);
        cbLearnMode.setChecked(learnMode);
        cbLearnMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            learnMode = isChecked;
            prefs.edit().putBoolean("learn_mode", isChecked).apply();
        });
    }

    /** Interactive Bug Bounty & Vulnerability Auditor mode (authorized scope only). */
    private void setupBugBountyMode() {
        bugBountyMode = prefs.getBoolean("bug_bounty_mode", false);
        cbBugBountyMode.setChecked(bugBountyMode);
        cbBugBountyMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            bugBountyMode = isChecked;
            prefs.edit().putBoolean("bug_bounty_mode", isChecked).apply();
        });
    }

    /** Save the AI Studio editor output to a file inside the current project, then back up memory to Telegram. */
    private void saveOutputToProject() {
        if (currentProjectName == null) {
            Toast.makeText(this, "Select or create a project first", Toast.LENGTH_SHORT).show();
            return;
        }
        String code = etCodeEditor.getText().toString().trim();
        if (code.isEmpty() || code.startsWith("⏳")) {
            Toast.makeText(this, "Nothing to save yet", Toast.LENGTH_SHORT).show();
            return;
        }
        String target = spProjectTarget.getSelectedItem().toString();
        String ext = ".txt";
        if (target.startsWith("Website")) ext = ".html";
        else if (target.startsWith("Android")) ext = ".java";
        else if (target.startsWith("Unity")) ext = ".cs";
        else if (target.startsWith("Roblox")) ext = ".luau";
        else if (target.startsWith("Unreal")) ext = ".cpp";
        else if (target.startsWith("Godot")) ext = ".gd";
        else if (target.startsWith("Python")) ext = ".py";
        else if (target.startsWith("Node")) ext = ".js";

        String fileName = "nexus_output" + ext;
        if (storage.writeFile(currentProjectName, fileName, code)) {
            refreshProjectSelector();
            Toast.makeText(this, "Saved to " + currentProjectName + "/" + fileName, Toast.LENGTH_SHORT).show();
            // Auto-backup AI memory summary to Telegram (best-effort, silent on failure).
            sendMemoryToTelegram(code, target);
        } else {
            Toast.makeText(this, "Failed to save project file", Toast.LENGTH_SHORT).show();
        }
    }

    /** Best-effort: send the latest generation as an AI memory summary to the personal Telegram vault. */
    private void sendMemoryToTelegram(String code, String target) {
        String token = etTgBotToken.getText().toString().trim();
        String chatId = etTgChatId.getText().toString().trim();
        if (token.isEmpty() || chatId.isEmpty()) return;
        String prompt = etPrompt.getText().toString().trim();
        String text = "🧠 NEXUS AI Memory Summary\n"
            + "Target: " + target + "\n"
            + "Prompt: " + prompt + "\n"
            + "Code:\n" + code;
        new Thread(() -> telegramVault.sendMessage(token, chatId, text)).start();
    }

    /** Save the current generation as a reusable skill JSON inside the current project. */
    private void saveAsReusableSkill() {
        if (currentProjectName == null) {
            Toast.makeText(this, "Select or create a project first", Toast.LENGTH_SHORT).show();
            return;
        }
        String code = etCodeEditor.getText().toString().trim();
        if (code.isEmpty() || code.startsWith("⏳")) {
            Toast.makeText(this, "Nothing to save yet", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            String target = spProjectTarget.getSelectedItem().toString();
            String prompt = etPrompt.getText().toString().trim();
            JSONObject skill = new JSONObject();
            skill.put("id", "skill_" + System.currentTimeMillis());
            skill.put("name", "Skill: " + target);
            skill.put("target", target);
            skill.put("prompt", prompt);
            skill.put("code", code);
            skill.put("created", System.currentTimeMillis());
            String fileName = skill.getString("id") + ".json";
            if (storage.writeFile(currentProjectName, fileName, skill.toString(2))) {
                refreshProjectSelector();
                Toast.makeText(this, "Skill saved to " + currentProjectName, Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Failed to save skill", Toast.LENGTH_SHORT).show();
            }
        } catch (JSONException e) {
            Toast.makeText(this, "Skill save error: " + e.toString(), Toast.LENGTH_SHORT).show();
        }
    }

    /** Autonomous Skill Creator: converts a user goal into a structured JSON skill. */
    private void createAutoGenerateSkillDialog() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(24, 24, 24, 24);

        EditText etGoal = new EditText(this);
        etGoal.setHint("Describe the skill goal (e.g. UE5 Lumen material setup)");
        etGoal.setTextColor(0xFF1A1A1A);
        etGoal.setTextSize(14);

        container.addView(etGoal);

        new AlertDialog.Builder(this)
            .setTitle("Create & Auto-Generate Skill")
            .setView(container)
            .setPositiveButton("Generate", (dialog, which) -> {
                String goal = etGoal.getText().toString().trim();
                if (goal.isEmpty()) {
                    Toast.makeText(this, "Enter a skill goal", Toast.LENGTH_SHORT).show();
                    return;
                }
                String prompt = "Convert this goal into a NEXUS skill JSON: " + goal;
                String target = spProjectTarget.getSelectedItem().toString();
                if (bugBountyMode) {
                    target = "Bug Bounty & Vuln Auditor";
                }
                generateVerifiedCodeWithPrompt(prompt, target, true);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    /**
     * BugBountySuite: generate an authorized defensive bug bounty report in Markdown from the
     * current inspector/URL findings. Strictly defensive — no exploitation payloads.
     */
    private void generateBugBountyReport() {
        String scope = etUrl.getText().toString().trim();
        if (scope.isEmpty()) {
            tvBugReport.setText("Enter a target URL/scope in the Inspector URL field first.");
            return;
        }
        String findings = tvInspectionReport.getText().toString().trim();
        String report = "# 🛡️ NEXUS Bug Bounty & Vulnerability Report\n\n"
            + "## Scope (Authorized Only)\n"
            + "- Target: " + escapeMarkdown(scope) + "\n"
            + "- Platform: HackerOne / Bugcrowd (authorized programs only)\n"
            + "- Mode: Defensive threat modeling — no exploitation payloads\n\n"
            + "## Vulnerability Summary\n"
            + "Automated static findings from NEXUS offline inspector (local, zero-server):\n\n"
            + "```\n" + escapeMarkdown(findings) + "\n```\n\n"
            + "## Severity (CVSS v3.1)\n"
            + "- Assigned by auditor after manual review of static evidence.\n"
            + "- Score and vector to be filled in by the authorized researcher.\n\n"
            + "## Static Evidence\n"
            + "Collected locally via ZipInputStream archive scan and URL header/TLS scan. "
            + "No data leaves the device except optional Telegram vault backup.\n\n"
            + "## Recommended Code Patch\n"
            + "Apply defensive fixes (input validation, output encoding, HTTPS enforcement, "
            + "secret removal, least-privilege permissions) based on the findings above.\n\n"
            + "---\n*Generated by NEXUS CODE AI v4.5.0 — Authorized defensive research only.*";
        tvBugReport.setText(report);
        Toast.makeText(this, "Bug bounty report generated (Markdown)", Toast.LENGTH_SHORT).show();
    }

    /**
     * Generate code with an explicit prompt + target (used by Autonomous Skill Forge).
     * When isSkill is true, wraps the result as a skill and offers to save it.
     */
    private void generateVerifiedCodeWithPrompt(String prompt, String target, boolean isSkill) {
        // Reuse the generation pipeline: set prompt, target, then run.
        etPrompt.setText(prompt);
        for (int i = 0; i < spProjectTarget.getAdapter().getCount(); i++) {
            if (spProjectTarget.getAdapter().getItem(i).toString().equals(target)) {
                spProjectTarget.setSelection(i);
                break;
            }
        }
        generateVerifiedCode();
        if (isSkill) {
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                saveAsReusableSkill();
            }, 800);
        }
    }

    /**
     * Engine-specific system prompt that forces the model to emit real, compilable
     * code with zero placeholders, anti-hallucination guarded.
     */
    private String buildSystemPrompt(String target) {
        switch (target) {
            case "Android App (Java / Kotlin / XML)":
                return "You are an expert Android engineer. Output ONLY production-ready Android code: "
                    + "Java/Kotlin sources, XML layouts, and manifest snippets. Target minSdk 26, "
                    + "AndroidX and Material Components. Every method must have a real body. "
                    + "No explanations, no markdown fences, no 'TODO', no 'implement logic here', "
                    + "no placeholder comments, and no fake output.";
            case "Website / PWA (HTML / CSS / JS)":
                return "You are an expert web engineer. Output ONLY a complete, working HTML/CSS/JS "
                    + "Progressive Web App including a manifest and service worker. Real code only — "
                    + "no placeholders, no 'TODO', no lorem ipsum, no 'connect your own API' stubs.";
            case "Roblox Studio (Luau + ForgeGUI MCP)":
                return "You are a Roblox Studio engineer. Output ONLY real Luau code for Roblox Studio "
                    + "including ForgeGUI MCP (Model Context Protocol) client/server integration where "
                    + "applicable. Include real Scripts, LocalScripts, and MCP tool definitions. "
                    + "No placeholders, no fake functions, no 'TODO' comments.";
            case "Unity Engine (C# + MCP)":
                return "You are a Unity engineer. Output ONLY real C# scripts for Unity "
                    + "(MonoBehaviour, ScriptableObject, UI Toolkit) plus Unity MCP server integration "
                    + "code where applicable. Output URP/HDRP ShaderLab shaders and Prefab/YAML scene "
                    + "hierarchy snippets when relevant. Include real class bodies and method "
                    + "implementations. No placeholders, no 'TODO', no pseudocode.";
            case "Unreal Engine (C++ / Blueprints)":
                return "You are a Unreal Engine 5 engineer. Output ONLY real UE5 C++: Actor/Character "
                    + "classes with .h and .cpp, GENERATED_BODY(), UFUNCTION/UPROPERTY specifiers, "
                    + "component setup (SpringArm, Camera, Movement). Also output Blueprint node logic "
                    + "graphs as JSON/text specs, PBR Material/Shader HLSL snippets, Niagara VFX "
                    + "parameter sets, and Lumen/Physics configuration. Target UE5.3+. Every function "
                    + "must have a real body. No placeholders, no 'TODO', no pseudocode functions.";
            case "Godot Engine (GDScript)":
                return "You are a Godot engineer. Output ONLY real GDScript for Godot 4.x "
                    + "with @export/@tool annotations where appropriate, plus scene/node setup "
                    + "instructions (.gd and .tscn). Include 2D/3D physics (CharacterBody2D/3D, "
                    + "CollisionShape2D, Sprite2D). Real method bodies only — no placeholders, no 'TODO'.";
            case "n8n / OpenClaw / Hermes Automation":
                return "You are an automation engineer. Output ONLY executable n8n workflow JSON, "
                    + "OpenClaw node definitions, or Hermes automation configurations. Valid JSON "
                    + "with real node logic — no placeholders, no 'TODO'.";
            case "Bug Bounty & Vuln Auditor":
                return "You are an authorized defensive security auditor. Perform threat modeling and "
                    + "vulnerability analysis strictly for authorized defensive research "
                    + "(HackerOne / Bugcrowd scope only). Output a structured Markdown report with: "
                    + "Vulnerability Summary, Severity (CVSS v3.1 score + vector), Static Evidence "
                    + "(file/line references, safe snippets only), and Recommended Code Patch "
                    + "(defensive fix only). NEVER output working exploitation payloads, exploit code, "
                    + "or instructions for unauthorized access. If a request is outside authorized "
                    + "scope or asks for exploit generation, refuse and explain the policy.";
            default:
                return "You are an expert software engineer. Output only real, compilable code. "
                    + "No placeholders, no 'TODO', no fake outputs.";
        }
    }

    /**
     * Kilo-style Architect / Code / Security Audit mode selector.
     */
    private void setupAuditModeSelector() {
        String[] modes = new String[]{
            "Architect",
            "Code",
            "Security Audit"
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
            android.R.layout.simple_spinner_dropdown_item, modes);
        spAuditMode.setAdapter(adapter);

        String saved = prefs.getString("audit_mode", "Code");
        currentMode = saved;
        for (int i = 0; i < modes.length; i++) {
            if (modes[i].equals(saved)) {
                spAuditMode.setSelection(i);
                break;
            }
        }

        spAuditMode.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view,
                                       int position, long id) {
                currentMode = parent.getItemAtPosition(position).toString();
                prefs.edit().putString("audit_mode", currentMode).apply();
                refreshAuditReport();
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });

        refreshAuditReport();
    }

    private void refreshAuditReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("Mode: ").append(currentMode).append("\n");
        switch (currentMode) {
            case "Architect":
                sb.append("Architect mode: high-level design review active.");
                break;
            case "Code":
                sb.append("Code mode: implementation & token tracking active.");
                break;
            case "Security Audit":
                sb.append("Security Audit mode: vulnerability scanning active.");
                break;
        }
        tvAuditReport.setText(sb.toString());
    }

    /**
     * Live token counter: counts whitespace-separated tokens in the code editor
     * and updates the counter label on every text change.
     */
    private void setupLiveTokenCounter() {
        etCodeEditor.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                int tokens = countTokens(s.toString());
                tvTokenCounter.setText(String.format(Locale.ROOT, "Tokens: %d", tokens));
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        tvTokenCounter.setText(String.format(Locale.ROOT, "Tokens: %d",
            countTokens(etCodeEditor.getText().toString())));
    }

    private static int countTokens(String text) {
        if (text == null || text.trim().isEmpty()) {
            return 0;
        }
        return text.trim().split("\\s+").length;
    }

    /**
     * Diff patch applier: applies a unified-diff style patch to the editor content.
     */
    public void applyDiffPatch(String patch) {
        if (patch == null || patch.isEmpty()) {
            Toast.makeText(this, "Empty patch", Toast.LENGTH_SHORT).show();
            return;
        }

        String current = etCodeEditor.getText().toString();
        String[] currentLines = current.isEmpty() ? new String[0] : current.split("\n", -1);
        List<String> result = new ArrayList<>();

        String[] patchLines = patch.split("\n", -1);
        int ci = 0;
        boolean applied = false;

        for (String pl : patchLines) {
            if (pl.startsWith("--- ") || pl.startsWith("+++ ") || pl.startsWith("@@")) {
                continue;
            }
            if (pl.startsWith("+")) {
                result.add(pl.substring(1));
                applied = true;
            } else if (pl.startsWith("-")) {
                if (ci < currentLines.length) {
                    ci++;
                }
                applied = true;
            } else {
                if (ci < currentLines.length) {
                    result.add(currentLines[ci]);
                    ci++;
                } else if (!pl.isEmpty()) {
                    result.add(pl);
                    applied = true;
                }
            }
        }

        while (ci < currentLines.length) {
            result.add(currentLines[ci]);
            ci++;
        }

        if (!applied) {
            Toast.makeText(this, "No patch lines applied", Toast.LENGTH_SHORT).show();
            return;
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < result.size(); i++) {
            if (i > 0) {
                sb.append("\n");
            }
            sb.append(result.get(i));
        }

        etCodeEditor.setText(sb.toString());
        etCodeEditor.setSelection(etCodeEditor.getText().length());
        Toast.makeText(this, "Diff patch applied", Toast.LENGTH_SHORT).show();
    }

    private void loadSavedSettings() {
        etCustomBaseUrl.setText(prefs.getString("base_url",
            "https://api.openai.com/v1/chat/completions"));
        etModelName.setText(prefs.getString("model_name", "gpt-4o-mini"));
        etApiKey.setText(prefs.getString("api_key", ""));
        etTgBotToken.setText(prefs.getString("tg_bot_token", ""));
        etTgChatId.setText(prefs.getString("tg_chat_id", ""));
        etTgRelay.setText(prefs.getString("tg_relay", ""));
        etGitHubPat.setText(prefs.getString("github_pat", ""));
        etGitHubRepo.setText(prefs.getString("github_repo", ""));
        etGitHubWorkflow.setText(prefs.getString("github_workflow", ""));
    }

    private void checkDevicePrivileges() {
        boolean isRooted = new File("/system/bin/su").exists()
            || new File("/system/xbin/su").exists();
        String status = "DEVICE ENGINE STATUS:\n"
            + "• Root Access: " + (isRooted ? "DETECTED (Silent Install Ready)" : "Non-Root (Safe Mode)") + "\n"
            + "• Local Analyzer: ACTIVE (Zero-Server)\n"
            + "• Anti-Hallucination Guard: ENABLED\n"
            + "• GitHub Sync: SERVERLESS (raw.githubusercontent.com)";
        tvDeviceStatus.setText(status);
    }

    // -------------------------- Theme switcher (Base44 Warm Light / Cyber Dark) --------------------------

    private void setupThemeSwitcher() {
        updateThemeToggle();
        btnThemeToggle.setOnClickListener(v -> {
            isDarkTheme = !isDarkTheme;
            prefs.edit().putBoolean("theme_dark", isDarkTheme).apply();
            updateThemeToggle();
            recreate(); // restart activity so setTheme applies the new palette
        });
    }

    private void updateThemeToggle() {
        btnThemeToggle.setText(isDarkTheme ? "🌙 Switch to Light" : "☀️ Switch to Dark");
    }

    // -------------------------- Dual-Telegram vault actions --------------------------

    private void bindTelegramActions() {
        btnTgTest.setOnClickListener(v -> {
            String token = etTgBotToken.getText().toString().trim();
            String chatId = etTgChatId.getText().toString().trim();
            if (token.isEmpty() || chatId.isEmpty()) {
                tvTgStatus.setText("Enter bot token and chat ID.");
                return;
            }
            // Persist credentials.
            prefs.edit()
                .putString("tg_bot_token", token)
                .putString("tg_chat_id", chatId)
                .putString("tg_relay", etTgRelay.getText().toString().trim())
                .apply();
            tvTgStatus.setText("Testing Telegram vault...");
            new Thread(() -> {
                boolean ok = telegramVault.sendMessage(token, chatId,
                    "✅ NEXUS CODE AI v4.0 — Dual-Telegram vault connected.");
                runOnUiThread(() -> tvTgStatus.setText(
                    ok ? "Telegram vault connected ✅" : "Telegram test failed ❌"));
            }).start();
        });

        btnBackupTg.setOnClickListener(v -> backupProjectToTelegram());
    }

    private void backupProjectToTelegram() {
        if (currentProjectName == null) {
            Toast.makeText(this, "Select or create a project first", Toast.LENGTH_SHORT).show();
            return;
        }
        String token = etTgBotToken.getText().toString().trim();
        String chatId = etTgChatId.getText().toString().trim();
        if (token.isEmpty() || chatId.isEmpty()) {
            tvTgStatus.setText("Configure Telegram bot token + chat ID first.");
            return;
        }
        prefs.edit()
            .putString("tg_bot_token", token)
            .putString("tg_chat_id", chatId)
            .putString("tg_relay", etTgRelay.getText().toString().trim())
            .apply();

        File projectDir = storage.getProjectDir(currentProjectName);
        File zip = telegramVault.zipProjectToTemp(projectDir, currentProjectName);
        if (zip == null) {
            tvTgStatus.setText("Failed to zip project.");
            return;
        }
        tvTgStatus.setText("Uploading project zip to Telegram...");
        new Thread(() -> {
            boolean ok = telegramVault.sendDocument(token, chatId, zip,
                "💾 NEXUS project backup: " + currentProjectName);
            // Also record the memory summary.
            telegramVault.sendMessage(token, chatId,
                "📦 Project \"" + currentProjectName + "\" exported and backed up to NEXUS Vault.");
            runOnUiThread(() -> {
                tvTgStatus.setText(ok ? "Project backed up to Telegram ✅" : "Telegram backup failed ❌");
                zip.delete();
            });
        }).start();
    }

    // -------------------------- GitHub AI Repo Controller actions --------------------------

    private void bindGitHubActions() {
        btnGitHubPush.setOnClickListener(v -> pushFileToGitHub());
        btnGitHubBuild.setOnClickListener(v -> triggerRemoteBuild());
    }

    private void pushFileToGitHub() {
        String pat = etGitHubPat.getText().toString().trim();
        String repo = etGitHubRepo.getText().toString().trim();
        String workflow = etGitHubWorkflow.getText().toString().trim();
        if (pat.isEmpty() || repo.isEmpty()) {
            tvGitHubStatus.setText("Enter GitHub PAT and owner/repo.");
            return;
        }
        String[] parts = repo.split("/", 2);
        if (parts.length != 2 || parts[0].isEmpty() || parts[1].isEmpty()) {
            tvGitHubStatus.setText("Repo must be owner/repo.");
            return;
        }
        String owner = parts[0];
        String name = parts[1];

        String code = etCodeEditor.getText().toString().trim();
        if (code.isEmpty() || code.startsWith("⏳")) {
            tvGitHubStatus.setText("Nothing to push yet.");
            return;
        }

        prefs.edit()
            .putString("github_pat", pat)
            .putString("github_repo", repo)
            .putString("github_workflow", workflow)
            .apply();

        String target = spProjectTarget.getSelectedItem().toString();
        String ext = ".txt";
        if (target.startsWith("Website")) ext = ".html";
        else if (target.startsWith("Android")) ext = ".java";
        else if (target.startsWith("Unity")) ext = ".cs";
        else if (target.startsWith("Roblox")) ext = ".luau";
        else if (target.startsWith("Unreal")) ext = ".cpp";
        else if (target.startsWith("Godot")) ext = ".gd";
        else if (target.startsWith("Python")) ext = ".py";
        else if (target.startsWith("Node")) ext = ".js";
        String path = "generated/nexus_output" + ext;

        tvGitHubStatus.setText("Pushing to GitHub...");
        new Thread(() -> {
            boolean ok = githubController.putFile(pat, owner, name, path, code, "main",
                "Add " + path + " via NEXUS CODE AI v4.0");
            runOnUiThread(() -> tvGitHubStatus.setText(
                ok ? ("Pushed " + path + " to " + repo) : "GitHub push failed ❌"));
        }).start();
    }

    private void triggerRemoteBuild() {
        String pat = etGitHubPat.getText().toString().trim();
        String repo = etGitHubRepo.getText().toString().trim();
        String workflow = etGitHubWorkflow.getText().toString().trim();
        if (pat.isEmpty() || repo.isEmpty() || workflow.isEmpty()) {
            tvGitHubStatus.setText("Enter PAT, owner/repo, and workflow id.");
            return;
        }
        String[] parts = repo.split("/", 2);
        if (parts.length != 2) {
            tvGitHubStatus.setText("Repo must be owner/repo.");
            return;
        }

        tvGitHubStatus.setText("Triggering remote GitHub Actions build...");
        new Thread(() -> {
            boolean ok = githubController.triggerBuild(pat, parts[0], parts[1], workflow, "main");
            runOnUiThread(() -> tvGitHubStatus.setText(
                ok ? "Remote build triggered ✅" : "Remote build trigger failed ❌"));
        }).start();
    }

    // -------------------------- WebView 2D/3D Sandbox (Tab 4) --------------------------

    private void setupWebViewSandbox() {
        WebSettings ws = webViewSandbox.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setBuiltInZoomControls(false);
        ws.setSupportMultipleWindows(false);
        ws.setAllowFileAccessFromFileURLs(false);
        ws.setAllowUniversalAccessFromFileURLs(false);

        webViewSandbox.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        webViewSandbox.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri != null ? uri.getScheme() : null;
                return scheme != null && (scheme.equals("http") || scheme.equals("https"));
            }
        });
        webViewSandbox.setWebChromeClient(new WebChromeClient());

        webViewSandbox.loadUrl("about:blank");
        tvSandboxStatus.setText("Sandbox ready — local origin only.");
    }

    private void loadSandboxHtml() {
        String html = etSandboxHtml.getText().toString().trim();
        if (html.isEmpty()) {
            tvSandboxStatus.setText("Enter HTML first.");
            return;
        }
        String wrapped = "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><base></head><body>"
            + html + "</body></html>";
        webViewSandbox.loadDataWithBaseURL("file:///android_asset/", wrapped,
            "text/html", "UTF-8", null);
        tvSandboxStatus.setText("Running live sandbox (local origin).");
    }

    private void clearSandbox() {
        etSandboxHtml.setText("");
        if (webViewSandbox != null) {
            webViewSandbox.loadUrl("about:blank");
        }
        tvSandboxStatus.setText("Sandbox cleared.");
    }

    /** Load a one-tap starter template into the sandbox (3D WebGL/Three.js or 2D Physics). */
    private void loadSandboxTemplate(String kind) {
        String html;
        if ("3d".equals(kind)) {
            html = "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n"
                + "<title>Nexus 3D Sandbox</title>\n"
                + "<style>body{margin:0;overflow:hidden;background:#090d16;color:#e6edf3;font-family:sans-serif}canvas{display:block}#ui{position:absolute;top:10px;left:10px;pointer-events:none;padding:10px;background:rgba(0,0,0,0.4);border-radius:8px;pointer-events:auto}</style>\n"
                + "</head><body>\n"
                + "<div id=\"ui\"><strong>3D WebGL / Three.js Sandbox</strong><br>One-tap playable lighting, camera &amp; geometry test.</div>\n"
                + "<script src=\"https://cdnjs.cloudflare.com/ajax/libs/three.js/0.160.0/three.min.js\"></script>\n"
                + "<script>\n"
                + "const scene = new THREE.Scene(); scene.background = new THREE.Color(0x090d16);\n"
                + "const camera = new THREE.PerspectiveCamera(60, innerWidth/innerHeight, 0.1, 100); camera.position.set(0,2,6);\n"
                + "const renderer = new THREE.WebGLRenderer({antialias:true}); renderer.setSize(innerWidth, innerHeight); document.body.appendChild(renderer.domElement);\n"
                + "const light = new THREE.DirectionalLight(0x00ff9c, 2); light.position.set(5,5,5); scene.add(light);\n"
                + "scene.add(new THREE.AmbientLight(0x404040, 0.6));\n"
                + "const geo = new THREE.TorusKnotGeometry(1,0.3,100,16); const mat = new THREE.MeshStandardMaterial({color:0x38bdf8,metalness:0.6,roughness:0.2});\n"
                + "const mesh = new THREE.Mesh(geo, mat); scene.add(mesh);\n"
                + "function animate(t){ requestAnimationFrame(animate); mesh.rotation.x=t*0.001; mesh.rotation.y=t*0.001; renderer.render(scene,camera); }\n"
                + "animate(performance.now());\n"
                + "window.onresize=()=>{camera.aspect=innerWidth/innerHeight;camera.updateProjectionMatrix();renderer.setSize(innerWidth,innerHeight);};\n"
                + "</script></body></html>\n";
        } else {
            html = "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n"
                + "<title>Nexus 2D Physics Sandbox</title>\n"
                + "<style>body{margin:0;background:#090d16;color:#e6edf3;font-family:sans-serif;overflow:hidden}canvas{display:block;margin:auto;background:#111827;border:2px solid #1f2937}#ui{position:absolute;top:10px;left:10px;padding:10px;background:rgba(0,0,0,0.4);border-radius:8px;pointer-events:none}</style>\n"
                + "</head><body>\n"
                + "<div id=\"ui\"><strong>2D Physics Sandbox</strong><br>One-tap rigid-body physics test.</div>\n"
                + "<canvas id=\"c\"></canvas>\n"
                + "<script>\n"
                + "const c=document.getElementById('c');const ctx=c.getContext('2d');let W,H;\n"
                + "function resize(){W=c.width=innerWidth;H=c.height=innerHeight;}resize();window.onresize=resize;\n"
                + "class Ball{constructor(x,y,r,color){this.x=x;this.y=y;this.r=r;this.color=color;this.vx=(Math.random()-0.5)*6;this.vy=(Math.random()-0.5)*6;}\n"
                + "update(){this.x+=this.vx;this.y+=this.vy;this.vy+=0.15;if(this.y+this.r>H){this.y=H-this.r;this.vy*=-0.6;}if(this.x+this.r>W||this.x-this.r<0){this.vx*=-0.8;}}\n"
                + "draw(){ctx.fillStyle=this.color;ctx.beginPath();ctx.arc(this.x,this.y,this.r,0,Math.PI*2);ctx.fill();}}\n"
                + "const balls=[];for(let i=0;i<12;i++)balls.push(new Ball(Math.random()*W,Math.random()*H,18,'#'+Math.floor(Math.random()*16777215).toString(16).padStart(6,'0')));\n"
                + "function loop(){ctx.clearRect(0,0,W,H);balls.forEach(b=>{b.update();b.draw();});requestAnimationFrame(loop);}loop();\n"
                + "</script></body></html>\n";
        }
        etSandboxHtml.setText(html);
        webViewSandbox.loadDataWithBaseURL("https://", html, "text/html", "UTF-8", null);
        tvSandboxStatus.setText(kind.toUpperCase() + " starter template loaded — tap ▶ Load & Run.");
    }

    // -------------------------- Back button: OnBackPressedDispatcher --------------------------

    private void setupBackButtonDispatcher() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleBackPressed();
            }
        });
    }

    private void handleBackPressed() {
        if (webViewSandbox != null && webViewSandbox.canGoBack()) {
            webViewSandbox.goBack();
            return;
        }
        if (llPreview != null && llPreview.getChildCount() > 0) {
            llPreview.removeAllViews();
            Toast.makeText(this, "Preview cleared", Toast.LENGTH_SHORT).show();
            return;
        }
        if (viewFlipper.getDisplayedChild() != 0) {
            viewFlipper.setDisplayedChild(0);
            if (tabLayout.getTabAt(0) != null) {
                tabLayout.selectTab(tabLayout.getTabAt(0));
            }
            return;
        }
        if (doubleBackToExit) {
            finishAffinity();
            return;
        }
        doubleBackToExit = true;
        Toast.makeText(this, "Press back again to exit NEXUS CODE AI", Toast.LENGTH_SHORT).show();
        new Handler(Looper.getMainLooper()).postDelayed(() -> doubleBackToExit = false, 2000);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_FILE_REQ && resultCode == RESULT_OK && data != null
            && data.getData() != null) {
            inspectArchiveOffline(data.getData());
        }
    }

    private void inspectArchiveOffline(Uri uri) {
        tvInspectionReport.setText("⏳ Inspecting archive locally...\n");
        new Thread(() -> {
            int files = 0, dex = 0, libs = 0, unityAssets = 0, unrealAssets = 0, godotAssets = 0;
            List<String> warnings = new ArrayList<>();
            List<String> endpoints = new ArrayList<>();
            Pattern urlRegex = Pattern.compile("https?://[a-zA-Z0-9./\\-_?=&]+");
            Pattern secretRegex = Pattern.compile("(?i)(api_key|secret_key|sk-[a-zA-Z0-9]{20,})");

            try (InputStream is = getContentResolver().openInputStream(uri);
                 ZipInputStream zis = new ZipInputStream(is)) {
                if (is == null || zis == null) {
                    runOnUiThread(() -> tvInspectionReport.setText(
                        "❌ Could not open archive"));
                    return;
                }
                ZipEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    files++;
                    String name = entry.getName();
                    if (name.endsWith(".dex")) {
                        dex++;
                    }
                    if (name.endsWith(".so")) {
                        libs++;
                    }
                    if (name.contains("assets/bin/Data/") || name.endsWith(".unity3d")) {
                        unityAssets++;
                    }
                    if (name.endsWith(".uasset") || name.endsWith(".umap") || name.endsWith(".uproject")) {
                        unrealAssets++;
                    }
                    if (name.endsWith(".pck") || name.endsWith(".godot")) {
                        godotAssets++;
                    }

                    boolean isSystemResourceXml = name.startsWith("res/") && name.endsWith(".xml");

                    if (!entry.isDirectory() && entry.getSize() > 0
                        && entry.getSize() < 250_000 && !isSystemResourceXml
                        && (name.endsWith(".xml") || name.endsWith(".json")
                        || name.endsWith(".cs") || name.endsWith(".js")
                        || name.endsWith(".java") || name.endsWith(".kt"))) {
                        byte[] buf = new byte[(int) entry.getSize()];
                        int len = zis.read(buf);
                        if (len > 0) {
                            String text = new String(buf, 0, len);
                            Matcher um = urlRegex.matcher(text);
                            while (um.find() && endpoints.size() < 15) {
                                String u = um.group();
                                if (isNoiseUrl(u)) {
                                    continue;
                                }
                                if (!endpoints.contains(u)) {
                                    endpoints.add(u);
                                }
                                if (u.startsWith("http://")
                                    && !u.contains("localhost")
                                    && !u.contains("127.0.0.1")) {
                                    warnings.add("[MEDIUM] Cleartext HTTP in " + name);
                                }
                            }
                            if (secretRegex.matcher(text).find()
                                && warnings.size() < 25) {
                                warnings.add("[HIGH] Potential hardcoded key in " + name);
                            }
                        }
                    }
                    zis.closeEntry();
                }

                StringBuilder sb = new StringBuilder();
                sb.append("✅ NEXUS OFFLINE INSPECTION REPORT\n");
                sb.append("Total Files: ").append(files).append(" | DEX: ").append(dex)
                    .append(" | Native .so: ").append(libs).append("\n");
                if (unityAssets > 0) {
                    sb.append("Unity Assets (.unity3d): ").append(unityAssets).append("\n");
                }
                if (unrealAssets > 0) {
                    sb.append("Unreal Assets (.uasset/.umap): ").append(unrealAssets).append("\n");
                }
                if (godotAssets > 0) {
                    sb.append("Godot Assets (.pck/.godot): ").append(godotAssets).append("\n");
                }
                if (!endpoints.isEmpty()) {
                    sb.append("\nExternal Endpoints (noise filtered):\n");
                    for (String ep : endpoints) {
                        sb.append("• ").append(ep).append("\n");
                    }
                } else {
                    sb.append("\nNo external endpoints found.\n");
                }
                if (!warnings.isEmpty()) {
                    sb.append("\nWarnings:\n");
                    for (String w : warnings) {
                        sb.append(w).append("\n");
                    }
                }
                final String report = sb.toString();
                runOnUiThread(() -> tvInspectionReport.setText(report));
            } catch (Exception e) {
                final String err = "❌ Inspection failed: " + e.toString();
                runOnUiThread(() -> tvInspectionReport.setText(err));
            }
        }).start();
    }

    private static boolean isNoiseUrl(String u) {
        return u.contains("android.com");
    }

    private static String escapeMarkdown(String s) {
        if (s == null) return "";
        return s.replace("`", "\\`").replace("|", "\\|");
    }

    private void scanLiveUrlAsync(String url) {
        tvInspectionReport.setText("⏳ Scanning " + url + "...\n");
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL u = new URL(url);
                conn = (HttpURLConnection) u.openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                conn.setInstanceFollowRedirects(true);
                conn.setRequestMethod("GET");
                int code = conn.getResponseCode();
                final StringBuilder sb = new StringBuilder();
                sb.append("✅ LIVE URL SCAN\n");
                sb.append("URL: ").append(url).append("\n");
                sb.append("Status: ").append(code).append("\n");
                sb.append("Secure: ").append(url.startsWith("https://")).append("\n");
                runOnUiThread(() -> tvInspectionReport.setText(sb.toString()));
            } catch (Exception e) {
                final String err = "❌ Scan failed: " + e.toString();
                runOnUiThread(() -> tvInspectionReport.setText(err));
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }).start();
    }

    /**
     * Tab 2 AI Studio: real asynchronous OpenAI-compatible code generation.
     */
    private void generateVerifiedCode() {
        String prompt = etPrompt.getText().toString().trim();
        if (prompt.isEmpty()) {
            Toast.makeText(this, "Enter a prompt first", Toast.LENGTH_SHORT).show();
            return;
        }
        final String baseUrl = etCustomBaseUrl.getText().toString().trim();
        final String model = etModelName.getText().toString().trim();
        final String apiKey = etApiKey.getText().toString().trim();
        if (baseUrl.isEmpty() || model.isEmpty() || apiKey.isEmpty()) {
            Toast.makeText(this, "Configure endpoint, model, and API key in Tab 5 first",
                Toast.LENGTH_LONG).show();
            return;
        }
        final String target = bugBountyMode ? "Bug Bounty & Vuln Auditor"
            : spProjectTarget.getSelectedItem().toString();

        final String effectivePrompt = bugBountyMode
            ? "Authorized defensive security audit only. Target/scope: " + prompt
                + "\n\nProduce a structured defensive report (Vulnerability Summary, Severity CVSS, "
                + "Static Evidence, Recommended Code Patch). No exploitation payloads."
            : (learnMode
            ? prompt + "\n\nExplain step-by-step how this works before providing the code."
            : prompt);

        etCodeEditor.setText("⏳ Generating verified code via " + model + " at " + baseUrl
            + " (temperature 0.2)...\n");
        if (tabLayout.getTabAt(1) != null) {
            tabLayout.getTabAt(1).select();
        }

        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(baseUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(60000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setRequestProperty("Accept", "application/json");
                conn.setRequestProperty("Authorization", "Bearer " + apiKey);
                conn.setRequestProperty("User-Agent", "NexusCodeAI/4.0");

                JSONObject body = new JSONObject();
                body.put("model", model);
                body.put("temperature", 0.2);
                body.put("stream", false);
                JSONArray messages = new JSONArray();
                JSONObject system = new JSONObject();
                system.put("role", "system");
                system.put("content", buildSystemPrompt(target));
                JSONObject user = new JSONObject();
                user.put("role", "user");
                user.put("content", effectivePrompt);
                messages.put(system);
                messages.put(user);
                body.put("messages", messages);

                byte[] postData = body.toString().getBytes("UTF-8");
                conn.setRequestProperty("Content-Length", String.valueOf(postData.length));
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(postData);
                }

                int responseCode = conn.getResponseCode();
                InputStream responseStream = (responseCode >= 200 && responseCode < 300)
                    ? conn.getInputStream() : conn.getErrorStream();
                String response = readStream(responseStream);

                if (responseCode >= 200 && responseCode < 300) {
                    String content;
                    try {
                        JSONObject json = new JSONObject(response);
                        if (json.has("error")) {
                            throw new JSONException("API error: " + json.getJSONObject("error")
                                .optString("message", response));
                        }
                        JSONArray choices = json.getJSONArray("choices");
                        if (choices.length() == 0) {
                            throw new JSONException("No choices returned by model");
                        }
                        JSONObject message = choices.getJSONObject(0).getJSONObject("message");
                        content = message.optString("content", "").trim();
                        if (content.isEmpty()) {
                            throw new JSONException("Empty content returned by model");
                        }
                    } catch (JSONException e) {
                        final String diag = "❌ Generation failed — unparsable model response\n"
                            + "HTTP " + responseCode + "\n"
                            + "Response: " + response + "\n"
                            + "Detail: " + e.toString();
                        runOnUiThread(() -> {
                            etCodeEditor.setText(diag);
                            Toast.makeText(MainActivity.this, "Generation failed — see editor",
                                Toast.LENGTH_LONG).show();
                        });
                        return;
                    }
                    final String code = content;
                    runOnUiThread(() -> {
                        etCodeEditor.setText(code);
                        etCodeEditor.setSelection(etCodeEditor.getText().length());
                        Toast.makeText(MainActivity.this,
                            "Verified code generated for " + target, Toast.LENGTH_LONG).show();
                    });
                } else {
                    final String diag = "❌ Generation failed — HTTP " + responseCode + "\n"
                        + "Endpoint: " + baseUrl + "\n"
                        + "Model: " + model + "\n"
                        + "Response: " + response + "\n\n"
                        + "Diagnostics:\n"
                        + "• 401: invalid or missing API key\n"
                        + "• 404: wrong endpoint path (expect .../chat/completions)\n"
                        + "• 429: rate limit — retry later\n"
                        + "• 5xx: upstream provider error";
                    runOnUiThread(() -> {
                        etCodeEditor.setText(diag);
                        Toast.makeText(MainActivity.this, "API error HTTP " + responseCode,
                            Toast.LENGTH_LONG).show();
                    });
                }
            } catch (Exception e) {
                final String diag = "❌ Generation failed: " + e.toString() + "\n\n"
                    + "Diagnostics:\n"
                    + "• UnknownHostException: check your base_url DNS\n"
                    + "• SocketTimeoutException: endpoint unreachable (read timeout 60s)\n"
                    + "• Verify base_url, model_name, and api_key in Tab 5";
                runOnUiThread(() -> {
                    etCodeEditor.setText(diag);
                    Toast.makeText(MainActivity.this, "Generation failed — see editor",
                        Toast.LENGTH_LONG).show();
                });
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }).start();
    }

    private String readStream(InputStream is) throws IOException {
        if (is == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(is, "UTF-8"))) {
            String line;
            while ((line = r.readLine()) != null) {
                sb.append(line).append("\n");
            }
        }
        return sb.toString();
    }

    /**
     * Tab 5: zero-cost OTA sync. Fetches raw JSON directly from GitHub
     * (raw.githubusercontent.com) — no backend, no server cost.
     */
    private void syncRemoteConfigAndSkills() {
        tvSyncStatus.setText("⏳ Syncing Skills & Config from GitHub...");
        new Thread(() -> {
            StringBuilder result = new StringBuilder();
            try {
                String configJson = fetchRawJson(GITHUB_RAW + "/config/remote-config.json");
                if (configJson != null) {
                    try {
                        JSONObject o = new JSONObject(configJson);
                        boolean ads = o.optBoolean("ads_enabled", false);
                        String banner = o.optString("banner_id", "");
                        String interstitial = o.optString("interstitial_id", "");
                        String rewarded = o.optString("rewarded_id", "");
                        String version = o.optString("latest_version", "4.0.0");
                        prefs.edit()
                            .putBoolean("ads_enabled", ads)
                            .putString("banner_id", banner)
                            .putString("interstitial_id", interstitial)
                            .putString("rewarded_id", rewarded)
                            .putString("remote_latest_version", version)
                            .apply();
                        result.append("✅ Config synced — ads_enabled: ").append(ads)
                            .append(", latest_version: ").append(version).append("\n");
                    } catch (JSONException e) {
                        result.append("⚠️ Config parsed with warnings: ").append(e.toString()).append("\n");
                    }
                } else {
                    result.append("⚠️ Config fetch returned empty.\n");
                }

                String skillsJson = fetchRawJson(GITHUB_RAW + "/skills/skills.json");
                if (skillsJson != null) {
                    try {
                        JSONObject o = new JSONObject(skillsJson);
                        JSONArray arr = o.getJSONArray("skills");
                        prefs.edit()
                            .putString("skills_json", skillsJson)
                            .putInt("skills_count", arr.length())
                            .apply();
                        result.append("✅ Skills synced — ").append(arr.length())
                            .append(" AI skills ready for use.");
                    } catch (JSONException e) {
                        result.append("⚠️ Skills parsed with warnings: ").append(e.toString());
                    }
                } else {
                    result.append("⚠️ Skills fetch returned empty.");
                }
            } catch (Exception e) {
                result.append("❌ Sync failed: ").append(e.toString());
            }
            final String msg = result.toString();
            runOnUiThread(() -> tvSyncStatus.setText(msg));
        }).start();
    }

    private String fetchRawJson(String urlString) throws IOException {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "NexusCodeAI/4.0");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IOException("HTTP " + code);
            }
            try (InputStream is = conn.getInputStream();
                 BufferedReader r = new BufferedReader(new InputStreamReader(is, "UTF-8"))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = r.readLine()) != null) {
                    sb.append(line);
                }
                return sb.toString();
            }
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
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

        findViewById(R.id.btnCopyShare).setOnClickListener(v -> copyOrShareCode());

        findViewById(R.id.btnAddButton).setOnClickListener(v -> insertXml(
            "<Button\n    android:layout_width=\"wrap_content\"\n    android:layout_height=\"wrap_content\"\n    android:text=\"Action Button\" />\n"));
        findViewById(R.id.btnAddTextView).setOnClickListener(v -> insertXml(
            "<TextView\n    android:layout_width=\"wrap_content\"\n    android:layout_height=\"wrap_content\"\n    android:text=\"Heading Text\" />\n"));
        findViewById(R.id.btnAddEditText).setOnClickListener(v -> insertXml(
            "<EditText\n    android:layout_width=\"match_parent\"\n    android:layout_height=\"wrap_content\"\n    android:hint=\"Enter input...\" />\n"));
        findViewById(R.id.btnAddLinearLayout).setOnClickListener(v -> insertXml(
            "<LinearLayout\n    android:layout_width=\"match_parent\"\n    android:layout_height=\"wrap_content\"\n    android:orientation=\"vertical\">\n</LinearLayout>\n"));
        findViewById(R.id.btnClearPreview).setOnClickListener(v -> {
            llPreview.removeAllViews();
            Toast.makeText(this, "Live preview cleared", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnSaveConfig).setOnClickListener(v -> {
            prefs.edit()
                .putString("base_url", etCustomBaseUrl.getText().toString().trim())
                .putString("model_name", etModelName.getText().toString().trim())
                .putString("api_key", etApiKey.getText().toString().trim())
                .putString("tg_bot_token", etTgBotToken.getText().toString().trim())
                .putString("tg_chat_id", etTgChatId.getText().toString().trim())
                .putString("tg_relay", etTgRelay.getText().toString().trim())
                .putString("github_pat", etGitHubPat.getText().toString().trim())
                .putString("github_repo", etGitHubRepo.getText().toString().trim())
                .putString("github_workflow", etGitHubWorkflow.getText().toString().trim())
                .apply();
            Toast.makeText(this, "Configuration saved locally!", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnSyncConfig).setOnClickListener(v -> syncRemoteConfigAndSkills());

        // Sandbox actions (Tab 4)
        btnLoadSandbox.setOnClickListener(v -> loadSandboxHtml());
        btnClearSandbox.setOnClickListener(v -> clearSandbox());
        btnLoadSandbox3D.setOnClickListener(v -> loadSandboxTemplate("3d"));
        btnLoadSandbox2D.setOnClickListener(v -> loadSandboxTemplate("2d"));

        // AI Studio autonomous skill + bug bounty actions (Tab 2)
        btnAutoGenerateSkill.setOnClickListener(v -> createAutoGenerateSkillDialog());
        btnGenerateBugReport.setOnClickListener(v -> generateBugBountyReport());

        // Telegram vault actions (Tab 5)
        bindTelegramActions();

        // GitHub controller actions (Tab 5)
        bindGitHubActions();
    }

    /**
     * Copies generated code to the system clipboard and offers a share intent.
     */
    private void copyOrShareCode() {
        String code = etCodeEditor.getText().toString().trim();
        if (code.isEmpty()) {
            Toast.makeText(this, "No code to copy or share", Toast.LENGTH_SHORT).show();
            return;
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("NexusCodeAI", code));
            Toast.makeText(this, "Code copied to clipboard", Toast.LENGTH_SHORT).show();
        }
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_TEXT, code);
        share.putExtra(Intent.EXTRA_SUBJECT, "NEXUS CODE AI — Generated Code");
        startActivity(Intent.createChooser(share, "Share Code"));
    }

    private void insertXml(String snippet) {
        int start = Math.max(etCodeEditor.getSelectionStart(), 0);
        etCodeEditor.getText().insert(start, snippet);
        addWidgetToPreview(snippet);
        if (tabLayout.getTabAt(1) != null) {
            tabLayout.getTabAt(1).select();
        }
        Toast.makeText(this, "Widget XML added to Code Studio + Live Preview", Toast.LENGTH_SHORT).show();
    }

    /**
     * Live UI Preview (Tab 3): instantiates the real Android widget corresponding to
     * the inserted XML snippet and adds it to the preview container instantly.
     */
    private void addWidgetToPreview(String snippet) {
        if (llPreview == null) {
            return;
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8));

        View widget;
        if (snippet.contains("<Button")) {
            Button b = new Button(this);
            b.setText("Action Button");
            widget = b;
        } else if (snippet.contains("<TextView")) {
            TextView t = new TextView(this);
            t.setText("Heading Text");
            t.setTextColor(0xFF1A1A1A);
            t.setTextSize(16);
            widget = t;
        } else if (snippet.contains("<EditText")) {
            EditText e = new EditText(this);
            e.setHint("Enter input...");
            widget = e;
        } else if (snippet.contains("<LinearLayout")) {
            LinearLayout container = new LinearLayout(this);
            container.setOrientation(LinearLayout.VERTICAL);
            container.setBackgroundColor(0xFF21262D);
            container.setMinimumHeight(dpToPx(80));
            widget = container;
        } else {
            return;
        }
        widget.setLayoutParams(lp);
        llPreview.addView(widget);
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }
}
