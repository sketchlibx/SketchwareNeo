package mod.sketchlibx.importer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Holds all data extracted from build.gradle / build.gradle.kts.
 * No logic here — pure data carrier.
 */
public class ParsedGradle {

    public static final String FIELD_APPLICATION_ID = "applicationId";
    public static final String FIELD_NAMESPACE = "namespace";
    public static final String FIELD_VERSION_CODE = "versionCode";
    public static final String FIELD_VERSION_NAME = "versionName";
    public static final String FIELD_MIN_SDK = "minSdk";
    public static final String FIELD_TARGET_SDK = "targetSdk";
    public static final String FIELD_COMPILE_SDK = "compileSdk";
    public static final String FIELD_VIEW_BINDING = "viewBinding";
    public static final String FIELD_BUILD_CONFIG = "buildConfig";
    public static final String FIELD_JAVA_VERSION = "javaVersion";
    public static final String FIELD_MULTIDEX = "multiDex";
    public static final String FIELD_MINIFY_ENABLED = "minifyEnabled";
    public static final String FIELD_R8_ENABLED = "r8Enabled";
    public static final String FIELD_R8_FULL_MODE = "r8FullMode";
    public static final String FIELD_APP_NAME = "appName";

    public boolean r8Enabled = true;
    /** Mirrors the bundled Sketchware Gradle template unless gradle.properties overrides it. */
    public boolean r8FullModeEnabled = false;

    public final Set<String> explicitFields = new HashSet<>();


    public String applicationId = "com.imported.project";
    public String namespace     = null;   // null → falls back to applicationId
    public int    versionCode   = 1;
    public String versionName   = "1.0";
    public String appName = null;
    public int    minSdk        = 21;
    public int    targetSdk     = 36;
    public int    compileSdk    = 36;

    public String javaVersion = "1.8";

    // These map directly to ProjectLibraryBean libType 0-3.

    public boolean hasFirebase   = false;   // libType 0
    // libType 1 (AppCompat) is always true — Sketchware always enables it
    public boolean hasAdMob      = false;   // libType 2
    public boolean hasGoogleMaps = false;   // libType 3

    // ── Source-language flags ─────────────────────────────────────────────────

    public boolean hasKotlin    = false;
    public boolean hasMaterial3 = false;
    public boolean viewBindingEnabled = false;
    public boolean dataBindingEnabled = false;  // NOTE: generated Binding classes are never imported
    public boolean buildConfigEnabled = true;
    public boolean multiDexEnabled    = false;

    // ── Native / local library flags ─────────────────────────────────────────

    /** True if jniLibs/ exists, an ndk block is found, or source-level JNI exists → libType 5 */
    public boolean hasNativeLibs = false;

    public enum NativeBuildSystem { NONE, CMAKE, NDK_BUILD }

    /** Which native build system this module actually uses, if any. */
    public NativeBuildSystem nativeBuildSystem = NativeBuildSystem.NONE;

    /**
     * Relative paths to .aar / .jar files found in libs/ folder.
     * Each maps to a ProjectLibraryBean with libType=4.
     */
    public final List<String> localLibPaths = new ArrayList<>();

    // ── Proguard / consumer rules ────────────────────────────────────────────

    /** Absolute path to the module's proguard-rules.pro, or null if none declared. */
    public String proguardRulesPath = null;

    /** Absolute path to consumer-rules.pro, or null if none declared. */
    public String consumerRulesPath = null;

    public boolean minifyEnabledInRelease = false;

    // ── Flavors / build types (best-effort names only) ──────────────────────

    public final List<String> productFlavors = new ArrayList<>();
    public final List<String> buildTypes = new ArrayList<>();

    // ── Signing config — warning only, never imported ────────────────────────

    /** True if a signingConfigs {} block exists in this module. Never auto-imported. */
    public boolean hasSigningConfig = false;
}
