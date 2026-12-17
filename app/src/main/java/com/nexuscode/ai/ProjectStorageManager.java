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
    public static final String TYPE_UNREAL = "Unreal Engine";
    public static final String TYPE_GODOT = "Godot Engine";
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
                    + "}\n"},
                {"PlayerStats.cs",
                    "using UnityEngine;\n"
                    + "\n"
                    + "[CreateAssetMenu(fileName = \"PlayerStats\", menuName = \"Nexus/Player Stats\")]\n"
                    + "public class PlayerStats : ScriptableObject {\n"
                    + "    [Header(\"Core Attributes\")]\n"
                    + "    public int maxHealth = 100;\n"
                    + "    public float moveSpeed = 5.0f;\n"
                    + "    public float jumpForce = 8.0f;\n"
                    + "    [Header(\"Combat\")]\n"
                    + "    public int attackDamage = 10;\n"
                    + "    public float attackCooldown = 1.0f;\n"
                    + "}\n"},
                {"StandardURP.shader",
                    "Shader \"Nexus/StandardURP\" {\n"
                    + "    Properties {\n"
                    + "        _BaseColor(\"Base Color\", Color) = (1,1,1,1)\n"
                    + "        _Metallic(\"Metallic\", Range(0,1)) = 0.0\n"
                    + "        _Smoothness(\"Smoothness\", Range(0,1)) = 0.5\n"
                    + "    }\n"
                    + "    SubShader {\n"
                    + "        Tags { \"RenderType\"=\"Opaque\" \"RenderPipeline\"=\"UniversalPipeline\" }\n"
                    + "        LOD 100\n"
                    + "        Pass {\n"
                    + "            HLSLPROGRAM\n"
                    + "            #pragma vertex vert\n"
                    + "            #pragma fragment frag\n"
                    + "            #include \"Packages/com.unity.render-pipelines.universal/ShaderLibrary/Core.hlsl\"\n"
                    + "            struct Attributes { float4 positionOS : POSITION; float3 normalOS : NORMAL; };\n"
                    + "            struct Varyings { float4 positionCS : SV_POSITION; float3 normalWS : TEXCOORD0; };\n"
                    + "            CBUFFER_START(UnityPerMaterial)\n"
                    + "            float4 _BaseColor;\n"
                    + "            float _Metallic;\n"
                    + "            float _Smoothness;\n"
                    + "            CBUFFER_END\n"
                    + "            Varyings vert(Attributes v) {\n"
                    + "                Varyings o;\n"
                    + "                o.positionCS = TransformObjectToHClip(v.positionOS.xyz);\n"
                    + "                o.normalWS = TransformObjectToWorldNormal(v.normalOS);\n"
                    + "                return o;\n"
                    + "            }\n"
                    + "            half4 frag(Varyings i) : SV_Target {\n"
                    + "                float3 N = normalize(i.normalWS);\n"
                    + "                float3 L = normalize(_MainLightPosition);\n"
                    + "                float diff = max(dot(N, L), 0.0);\n"
                    + "                half3 color = _BaseColor.rgb * diff;\n"
                    + "                return float4(color, _BaseColor.a);\n"
                    + "            }\n"
                    + "            ENDHLSL\n"
                    + "        }\n"
                    + "    }\n"
                    + "}\n"},
                {"SampleScene.unity",
                    "%YAML 1.1\n%TAG !u! tag:unity3d.com,2011:\n"
                    + "--- !u!29 &1\nScene:\n"
                    + "  m_Objects: []\n"
                    + "  m_PrefabInstances: []\n"
                    + "--- !u!1001 &2\nPrefabInstance:\n"
                    + "  m_ObjectHideFlags: 0\n"
                    + "  m_CorrespondingSourceObject: {fileID: 0}\n"
                    + "  m_PrefabAsset: {fileID: 0}\n"
                    + "  m_RootGameObject: {fileID: 4}\n"
                    + "--- !u!4 &4\nGameObject:\n"
                    + "  m_ObjectHideFlags: 0\n"
                    + "  m_CorrespondingSourceObject: {fileID: 0}\n"
                    + "  m_PrefabAsset: {fileID: 0}\n"
                    + "  m_PrefabInstance: {fileID: 2}\n"
                    + "  m_Name: \"Player\"\n"
                    + "  m_TagString: \"Player\"\n"
                    + "  m_Active: 1\n"
                    + "  m_Transform: {fileID: 5}\n"
                    + "--- !u!4 &6\nGameObject:\n"
                    + "  m_ObjectHideFlags: 0\n"
                    + "  m_CorrespondingSourceObject: {fileID: 0}\n"
                    + "  m_PrefabAsset: {fileID: 0}\n"
                    + "  m_PrefabInstance: {fileID: 2}\n"
                    + "  m_Name: \"Main Camera\"\n"
                    + "  m_Active: 1\n"
                    + "  m_Transform: {fileID: 7}\n"
                    + "--- !u!20 &5\nTransform:\n"
                    + "  m_ObjectHideFlags: 0\n"
                    + "  m_CorrespondingSourceObject: {fileID: 0}\n"
                    + "  m_PrefabAsset: {fileID: 0}\n"
                    + "  m_PrefabInstance: {fileID: 2}\n"
                    + "  m_LocalPosition: {x: 0, y: 1, z: -5}\n"
                    + "--- !u::20 &7\nTransform:\n"
                    + "  m_LocalPosition: {x: 0, y: 1, z: -10}\n"
                    + "\n"}
            };
        }
        if (TYPE_UNREAL.equals(type)) {
            return new String[][]{
                {"NexusActor.h",
                    "#pragma once\n"
                    + "\n"
                    + "#include \"CoreMinimal.h\"\n"
                    + "#include \"GameFramework/Actor.h\"\n"
                    + "#include \"NexusActor.generated.h\"\n"
                    + "\n"
                    + "UCLASS()\n"
                    + "class NEXUSGAME_API ANexusActor : public AActor {\n"
                    + "    GENERATED_BODY()\n"
                    + "\n"
                    + "public:\n"
                    + "    ANexusActor();\n"
                    + "\n"
                    + "    virtual void BeginPlay() override;\n"
                    + "    virtual void Tick(float DeltaTime) override;\n"
                    + "\n"
                    + "    UPROPERTY(EditAnywhere, BlueprintReadWrite, Category = \"Nexus\")\n"
                    + "    float Health = 100.0f;\n"
                    + "\n"
                    + "    UFUNCTION(BlueprintCallable, Category = \"Nexus\")\n"
                    + "    void ApplyDamage(float Amount);\n"
                    + "};\n"},
                {"NexusActor.cpp",
                    "#include \"NexusActor.h\"\n"
                    + "\n"
                    + "ANexusActor::ANexusActor() {\n"
                    + "    PrimaryActorTick.bCanEverTick = true;\n"
                    + "}\n"
                    + "\n"
                    + "void ANexusActor::BeginPlay() {\n"
                    + "    Super::BeginPlay();\n"
                    + "    UE_LOG(LogTemp, Log, TEXT(\"NexusActor BeginPlay\"));\n"
                    + "}\n"
                    + "\n"
                    + "void ANexusActor::Tick(float DeltaTime) {\n"
                    + "    Super::Tick(DeltaTime);\n"
                    + "}\n"
                    + "\n"
                    + "void ANexusActor::ApplyDamage(float Amount) {\n"
                    + "    Health -= Amount;\n"
                    + "    UE_LOG(LogTemp, Warning, TEXT(\"NexusActor took %f damage, Health=%f\"), Amount, Health);\n"
                    + "}\n"},
                {"NexusCharacter.h",
                    "#pragma once\n"
                    + "\n"
                    + "#include \"CoreMinimal.h\"\n"
                    + "#include \"GameFramework/Character.h\"\n"
                    + "#include \"NexusCharacter.generated.h\"\n"
                    + "\n"
                    + "UCLASS()\n"
                    + "class NEXUSGAME_API ANexusCharacter : public ACharacter {\n"
                    + "    GENERATED_BODY()\n"
                    + "\n"
                    + "public:\n"
                    + "    ANexusCharacter();\n"
                    + "    virtual void BeginPlay() override;\n"
                    + "    virtual void Tick(float DeltaTime) override;\n"
                    + "    virtual void SetupPlayerInputComponent(class UInputComponent* PlayerInputComponent) override;\n"
                    + "\n"
                    + "    UPROPERTY(EditAnywhere, BlueprintReadWrite, Category = \"Movement\")\n"
                    + "    float SprintSpeed = 600.0f;\n"
                    + "};\n"},
                {"NexusCharacter.cpp",
                    "#include \"NexusCharacter.h\"\n"
                    + "#include \"GameFramework/SpringArmComponent.h\"\n"
                    + "#include \"Camera/CameraComponent.h\"\n"
                    + "\n"
                    + "ANexusCharacter::ANexusCharacter() {\n"
                    + "    PrimaryActorTick.bCanEverTick = true;\n"
                    + "    bUseControllerRotationPitch = false;\n"
                    + "    bUseControllerRotationYaw = false;\n"
                    + "    bUseControllerRotationRoll = false;\n"
                    + "    GetCharacterMovement()->bOrientRotationToMovement = true;\n"
                    + "    GetCharacterMovement()->RotationRate = FRotator(0.0f, 540.0f, 0.0f);\n"
                    + "    GetCharacterMovement()->JumpZVelocity = 600.0f;\n"
                    + "    GetCharacterMovement()->AirControl = 0.2f;\n"
                    + "}\n"
                    + "\n"
                    + "void ANexusCharacter::BeginPlay() {\n"
                    + "    Super::BeginPlay();\n"
                    + "}\n"
                    + "\n"
                    + "void ANexusCharacter::Tick(float DeltaTime) {\n"
                    + "    Super::Tick(DeltaTime);\n"
                    + "}\n"
                    + "\n"
                    + "void ANexusCharacter::SetupPlayerInputComponent(UInputComponent* PlayerInputComponent) {\n"
                    + "    Super::SetupPlayerInputComponent(PlayerInputComponent);\n"
                    + "    PlayerInputComponent->BindAxis(\"MoveForward\", this, &ANexusCharacter::MoveForward);\n"
                    + "}\n"
                    + "\n"
                    + "void ANexusCharacter::MoveForward(float Value) {\n"
                    + "    if (Controller != nullptr && Value != 0.0f) {\n"
                    + "        const FRotator Rotation = Controller->GetControlRotation();\n"
                    + "        const FVector Direction = FRotationMatrix(Rotation).GetUnitAxis(EAxis::X);\n"
                    + "        AddMovementInput(Direction, Value);\n"
                    + "    }\n"
                    + "}\n"},
                {"NexusMaterial.usf",
                    "// Nexus PBR Material HLSL snippet (Unreal Material Expression)\n"
                    + "float3 ComputeNexusPBR(float3 BaseColor, float Metallic, float Roughness, float3 Normal, float3 LightDir, float3 ViewDir) {\n"
                    + "    float3 Albedo = BaseColor * (1.0 - Metallic);\n"
                    + "    float3 F0 = float3(0.04, 0.04, 0.04);\n"
                    + "    F0 = lerp(F0, BaseColor, Metallic);\n"
                    + "    float3 H = normalize(LightDir + ViewDir);\n"
                    + "    float NdotL = max(dot(Normal, LightDir), 0.0);\n"
                    + "    float NdotV = max(dot(Normal, ViewDir), 0.0);\n"
                    + "    float NdotH = max(dot(Normal, H), 0.0);\n"
                    + "    float VdotH = max(dot(ViewDir, H), 0.0);\n"
                    + "    float D = (Roughness * Roughness + 1e-4) / (PI * pow(NdotH * NdotH * (Roughness * Roughness - 1.0) + 1.0, 2.0));\n"
                    + "    float G = NdotL * NdotV / (NdotL * (1.0 - Roughness + Roughness * NdotV) + NdotV * (1.0 - NdotV + Roughness * NdotL));\n"
                    + "    float3 F = F0 + (1.0 - F0) * pow(1.0 - VdotH, 5.0);\n"
                    + "    float3 Specular = D * F * G / (4.0 * NdotL * NdotV + 1e-4);\n"
                    + "    float3 Diffuse = Albedo * NdotL / PI;\n"
                    + "    return Diffuse + Specular;\n"
                    + "}\n"},
                {"NexusNiagaraParams.json",
                    "{\n"
                    + "  \"emitter\": \"NexusVFX\",\n"
                    + "  \"module\": \"Niagara\",\n"
                    + "  \"parameters\": {\n"
                    + "    \"SpawnRate\": 20.0,\n"
                    + "    \"LifetimeMin\": 0.5,\n"
                    + "    \"LifetimeMax\": 1.5,\n"
                    + "    \"StartSize\": 5.0,\n"
                    + "    \"StartColor\": \"#00FF9C\",\n"
                    + "    \"GravityScale\": 0.0,\n"
                    + "    \"LumenEnabled\": true,\n"
                    + "    \"PhysicsCollisions\": true\n"
                    + "  },\n"
                    + "  \"description\": \"Niagara VFX parameter set for Nexus project\"\n"
                    + "}\n"},
                {"DefaultEngine.ini",
                    "[/Script/Engine.General]\n"
                    + "ProjectID=NEXUS45\n"
                    + "ProjectName=NexusGame\n"
                    + "\n"
                    + "[/Script/Engine.RenderSettings]\n"
                    + "r.DefaultFeature.Lumen=1\n"
                    + "r.DefaultFeature.Nanite=1\n"
                    + "r.DefaultFeature.VirtualShadowMaps=1\n"
                    + "\n"
                    + "[/Script/Engine.PhysicsSettings]\n"
                    + "bEnableSubStepping=True\n"
                    + "bEnableAsyncScene=True\n"
                    + "\n"}
            };
        }
        if (TYPE_GODOT.equals(type)) {
            return new String[][]{
                {"player.gd",
                    "extends CharacterBody2D\n"
                    + "\n"
                    + "@export var speed: float = 300.0\n"
                    + "@export var jump_velocity: float = -400.0\n"
                    + "\n"
                    + "func _physics_process(delta: double) -> void:\n"
                    + "    var velocity = velocity\n"
                    + "    if Input.is_action_pressed(\"ui_right\"):\n"
                    + "        velocity.x = speed\n"
                    + "    elif Input.is_action_pressed(\"ui_left\"):\n"
                    + "        velocity.x = -speed\n"
                    + "    else:\n"
                    + "        velocity.x = move_toward(velocity.x, 0, speed)\n"
                    + "    if is_on_floor() and Input.is_action_just_pressed(\"ui_accept\"):\n"
                    + "        velocity.y = jump_velocity\n"
                    + "    velocity.y += get_gravity() * delta\n"
                    + "    move_and_slide()\n"
                    + "\n"},
                {"player.tscn",
                    "[gd_scene load_steps=2 format=3]\n"
                    + "\n"
                    + "[ext_resource path=\"res://player.gd\" type=\"GDScript\" id=1]\n"
                    + "\n"
                    + "[node name=\"Player\" type=\"CharacterBody2D\"]\n"
                    + "script = ExtResource(\"1\")\n"
                    + "\n"
                    + "[node name=\"Sprite2D\" type=\"Sprite2D\" parent=\".\"]\n"
                    + "position = Vector2(0, 0)\n"
                    + "\n"
                    + "[node name=\"CollisionShape2D\" type=\"CollisionShape2D\" parent=\".\"]\n"
                    + "position = Vector2(0, 0)\n"
                    + "\n"},
                {"main.gd",
                    "extends Node2D\n"
                    + "\n"
                    + "func _ready() -> void:\n"
                    + "    print(\"Nexus Godot game started\")\n"
                    + "\n"
            }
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
