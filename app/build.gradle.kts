import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedArtifactResult
import org.gradle.maven.MavenModule
import org.gradle.maven.MavenPomArtifact
import org.w3c.dom.Element
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Properties
import java.util.TimeZone
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    id("com.android.application"); id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose"); id("com.google.devtools.ksp")
}

// ---------------------------------------------------------------------------
// Local-only configuration (never committed).
//
// The public repository ships placeholder source configuration only. Real
// endpoints / channel ids / labels are injected into BuildConfig from the
// gitignored local.properties (or environment variables) for local builds.
// ---------------------------------------------------------------------------

fun loadUtf8Properties(file: File): Properties {
    val p = Properties()
    if (file.exists()) file.reader(Charsets.UTF_8).use { p.load(it) }
    return p
}

fun escJava(v: String): String = v.replace("\\", "\\\\").replace("\"", "\\\"")

val localProps = loadUtf8Properties(rootProject.file("local.properties"))

fun localOrEnv(prop: String, env: String, default: String = ""): String =
    (localProps.getProperty(prop) ?: System.getenv(env) ?: default).trim()

// Optional private external asset store for a complete offline release build.
// The public repository tracks text/source only; media files live outside Git.
// Precedence: -Pendfield.assetsDir=... > ENDFIELD_ASSETS_DIR > local.properties.
val externalAssetsPath = listOfNotNull(
    rootProject.findProperty("endfield.assetsDir") as? String,
    System.getenv("ENDFIELD_ASSETS_DIR"),
    localProps.getProperty("endfield.assetsDir")
).map { it.trim() }.firstOrNull { it.isNotBlank() } ?: ""
val externalAssetsDir: File? = if (externalAssetsPath.isNotBlank()) {
    val f = File(externalAssetsPath).let { if (it.isAbsolute) it else rootProject.file(externalAssetsPath) }
    f.canonicalFile
} else null
val hasFullAssets = externalAssetsDir != null
if (externalAssetsDir != null) {
    if (!externalAssetsDir.isDirectory) {
        throw GradleException("External asset store does not exist or is not a directory: ${externalAssetsDir.path}")
    }
    val repoPath = rootProject.projectDir.canonicalFile.toPath()
    if (externalAssetsDir.toPath().startsWith(repoPath)) {
        throw GradleException("External asset store must be outside the repository: ${externalAssetsDir.path}")
    }
}

// Optional build-time secure proxy URL (never an API key). Prefer configuring it in
// the app (Settings → Content Sources → Content proxy).
val contentProxyUrl = localOrEnv("endfield.contentProxyUrl", "ENDFIELD_CONTENT_PROXY_URL")

// Optional override for the GitHub Releases update feed (defaults to the public
// ForExample25/Endfield-Codex repository at runtime when blank).
val updateFeedUrl = localOrEnv("endfield.updateFeedUrl", "ENDFIELD_UPDATE_FEED_URL")

val srcCmsBase = localOrEnv("endfield.cmsBase", "ENDFIELD_SRC_CMS_BASE")
val srcCmsAppCode = localOrEnv("endfield.cmsAppCode", "ENDFIELD_SRC_CMS_APP_CODE")
val srcSiteBase = localOrEnv("endfield.siteBase", "ENDFIELD_SRC_SITE_BASE")
val srcSiteLang = localOrEnv("endfield.siteLang", "ENDFIELD_SRC_SITE_LANG", "en-us")
val srcYtEn = localOrEnv("endfield.ytChannelEn", "ENDFIELD_SRC_YT_EN")
val srcYtHypergryph = localOrEnv("endfield.ytChannelHypergryph", "ENDFIELD_SRC_YT_HYPERGRYPH")
val srcYtJp = localOrEnv("endfield.ytChannelJp", "ENDFIELD_SRC_YT_JP")
val srcXHandle = localOrEnv("endfield.xHandle", "ENDFIELD_SRC_X_HANDLE")
val srcLabelYtEn = localOrEnv("endfield.label.ytEn", "ENDFIELD_SRC_LABEL_YT_EN", "YouTube · Official Channel (EN)")
val srcLabelYtHypergryph = localOrEnv("endfield.label.ytHypergryph", "ENDFIELD_SRC_LABEL_YT_HYPERGRYPH", "YouTube · Publisher Channel")
val srcLabelYtJp = localOrEnv("endfield.label.ytJp", "ENDFIELD_SRC_LABEL_YT_JP", "YouTube · Official Channel (JP)")

// Release signing: environment variables take precedence, then a gitignored
// keystore.properties next to the project (or -Pendfield.keystoreProperties=...).
val keystorePropsFile: File? = run {
    val explicit = (rootProject.findProperty("endfield.keystoreProperties") as String?)?.let { File(it) }
    when {
        explicit != null -> explicit.takeIf { it.exists() }
        rootProject.file("keystore.properties").exists() -> rootProject.file("keystore.properties")
        else -> null
    }
}
val keystoreProps = keystorePropsFile?.let { loadUtf8Properties(it) } ?: Properties()
val releaseStorePath = (System.getenv("ENDFIELD_KEYSTORE_FILE") ?: keystoreProps.getProperty("storeFile")).orEmpty().trim()
val releaseStorePassword = (System.getenv("ENDFIELD_KEYSTORE_PASSWORD") ?: keystoreProps.getProperty("storePassword")).orEmpty()
val releaseKeyAlias = (System.getenv("ENDFIELD_KEY_ALIAS") ?: keystoreProps.getProperty("keyAlias")).orEmpty().trim()
val releaseKeyPassword = (System.getenv("ENDFIELD_KEY_PASSWORD") ?: keystoreProps.getProperty("keyPassword")).orEmpty()
val releaseStoreFile: File? = releaseStorePath.takeIf { it.isNotBlank() }?.let { p -> File(p).let { f -> if (f.isAbsolute) f else rootProject.file(p) } }
val hasReleaseSigning = releaseStoreFile != null && releaseStoreFile.exists() &&
    releaseStorePassword.isNotBlank() && releaseKeyAlias.isNotBlank() && releaseKeyPassword.isNotBlank()

val appVersionCode = 1001
val appVersionName = "0.1.0-beta"

android {
    namespace = "com.fem.endfield_codex"; compileSdk = 35
    defaultConfig {
        applicationId = "com.fem.endfield_codex"; minSdk = 26; targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField("String", "CONTENT_PROXY_URL", "\"${escJava(contentProxyUrl)}\"")
        buildConfigField("String", "UPDATE_FEED_URL", "\"${escJava(updateFeedUrl)}\"")
        buildConfigField("String", "SRC_CMS_BASE", "\"${escJava(srcCmsBase)}\"")
        buildConfigField("String", "SRC_CMS_APP_CODE", "\"${escJava(srcCmsAppCode)}\"")
        buildConfigField("String", "SRC_SITE_BASE", "\"${escJava(srcSiteBase)}\"")
        buildConfigField("String", "SRC_SITE_LANG", "\"${escJava(srcSiteLang)}\"")
        buildConfigField("String", "SRC_YT_EN", "\"${escJava(srcYtEn)}\"")
        buildConfigField("String", "SRC_YT_HYPERGRYPH", "\"${escJava(srcYtHypergryph)}\"")
        buildConfigField("String", "SRC_YT_JP", "\"${escJava(srcYtJp)}\"")
        buildConfigField("String", "SRC_X_HANDLE", "\"${escJava(srcXHandle)}\"")
        buildConfigField("String", "SRC_LABEL_YT_EN", "\"${escJava(srcLabelYtEn)}\"")
        buildConfigField("String", "SRC_LABEL_YT_HYPERGRYPH", "\"${escJava(srcLabelYtHypergryph)}\"")
        buildConfigField("String", "SRC_LABEL_YT_JP", "\"${escJava(srcLabelYtJp)}\"")
        buildConfigField("boolean", "BUNDLED_ASSETS", hasFullAssets.toString())
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = false
            }
        }
    }
    buildTypes {
        debug {
            // Debug stays unminified and fast to build/install.
            isMinifyEnabled = false
            isShrinkResources = false
        }
        release {
            // R8 code shrinking + resource shrinking for release builds only.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }
    // Generated assets (merged content data + offline license registry), plus
    // staged external media/resources when a private asset store is configured.
    sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/endfieldAssets"))
    if (hasFullAssets) {
        sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/endfieldExternal/assets"))
        sourceSets.getByName("debug").res.srcDir(layout.buildDirectory.dir("generated/endfieldExternal/res"))
        sourceSets.getByName("release").res.srcDir(layout.buildDirectory.dir("generated/endfieldExternal/res"))
    }
    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.room:room-ktx:2.6.1"); ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.media3:media3-exoplayer:1.5.1"); implementation("androidx.media3:media3-ui:1.5.1")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    // Android 12+ splash screen with logo (also styled on older versions).
    implementation("androidx.core:core-splashscreen:1.0.1")
    // Periodic background sync for online content (news, videos, gallery).
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("net.sf.kxml:kxml2:2.3.0")
}

// ===========================================================================
// Generated content assets + external private asset store
//
// Public tracked data lives in /content/data with placeholder source links and
// sanitized "not_bundled" statuses. For local source-only debug builds, real
// source URLs from gitignored local-config/data-overlay.json are merged in when
// present. A complete offline build (required for release) additionally reads
// ENDFIELD_ASSETS_DIR / -Pendfield.assetsDir, an asset store outside the repo:
//   <store>/assets/...            required game/guide images (647 files)
//   <store>/res/drawable/...      original drawable XML icons (63 files)
//   <store>/res/drawable-nodpi/.. original PNG icons (25 files)
//   <store>/content/data-overlay.json  real source + optional media URLs
// The store is validated before staging; missing files fail the build loudly
// and are never silently omitted from the APK.
// ===========================================================================

val verifyExternalAssets = tasks.register("verifyExternalAssets") {
    group = "endfield"
    description = "Validates the private external asset store required for a complete build."
    onlyIf { hasFullAssets }
    doLast {
        val ext = externalAssetsDir ?: return@doLast
        val script = rootProject.file("tools/verify_external_assets.py")
        if (!script.isFile) throw GradleException("Missing external asset validator: ${script.path}")
        val cmd = listOf(
            "python3", script.absolutePath,
            "--repo", rootProject.projectDir.absolutePath,
            "--assets-dir", ext.absolutePath
        )
        val exit = ProcessBuilder(cmd).directory(rootProject.projectDir).inheritIO().start().waitFor()
        if (exit != 0) {
            throw GradleException(
                "External asset store validation failed (exit $exit). A complete build requires every " +
                "required image, icon resource and content URL. Fix ${ext.path} or unset " +
                "ENDFIELD_ASSETS_DIR for a source-only debug build."
            )
        }
    }
}

val stageExternalAssets = tasks.register("stageExternalAssets") {
    group = "endfield"
    description = "Stages private external media and original game icon resources into build/generated/endfieldExternal."
    onlyIf { hasFullAssets }
    dependsOn(verifyExternalAssets)
    if (hasFullAssets) {
        val ext = externalAssetsDir!!
        inputs.dir(File(ext, "assets"))
        inputs.dir(File(ext, "res"))
        inputs.file(File(ext, "content/data-overlay.json"))
    }
    outputs.dir(layout.buildDirectory.dir("generated/endfieldExternal"))
    doLast {
        val ext = externalAssetsDir ?: return@doLast
        val dest = layout.buildDirectory.dir("generated/endfieldExternal").get().asFile
        dest.deleteRecursively()
        dest.mkdirs()
        val assetsSrc = File(ext, "assets")
        if (!assetsSrc.isDirectory) throw GradleException("Missing external assets directory: ${assetsSrc.path}")
        assetsSrc.copyRecursively(File(dest, "assets"), overwrite = true)
        val drawableOut = File(dest, "res/drawable").apply { mkdirs() }
        val seen = HashMap<String, String>()
        for (rel in listOf("res/drawable", "res/drawable-nodpi")) {
            val src = File(ext, rel)
            if (!src.isDirectory) throw GradleException("Missing external resource directory: ${src.path}")
            for (f in src.listFiles().orEmpty().filter { it.isFile }) {
                val previous = seen.put(f.name, rel)
                if (previous != null) {
                    throw GradleException("Duplicate staged resource name ${f.name} in $previous and $rel")
                }
                f.copyTo(File(drawableOut, f.name), overwrite = true)
            }
        }
        val iconNames = drawableOut.listFiles().orEmpty().filter { it.isFile }.map { it.nameWithoutExtension }.distinct().sorted()
        if (iconNames.isEmpty()) throw GradleException("No external icon resources were staged from ${ext.path}/res")
        // Keep every staged game icon through release resource shrinking.
        val rawDir = File(dest, "res/raw").apply { mkdirs() }
        File(rawDir, "keep.xml").writeText(
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<resources xmlns:tools=\"http://schemas.android.com/tools\"\n" +
                "    tools:keep=\"" + iconNames.joinToString(",") { "@drawable/$it" } + "\" />\n",
            Charsets.UTF_8
        )
        logger.lifecycle("Endfield external assets staged: ${iconNames.size} icon resources and media from ${ext.name}")
    }
}

val generateContentAssets = tasks.register("generateContentAssets") {
    group = "endfield"
    description = "Merges public content data with local-only source configuration and full-build asset statuses."
    if (hasFullAssets) dependsOn(verifyExternalAssets)
    val sourceDir = rootProject.file("content/data")
    val overlayFile = externalAssetsDir?.let { File(it, "content/data-overlay.json") } ?: rootProject.file("local-config/data-overlay.json")
    val outDir = layout.buildDirectory.dir("generated/endfieldAssets/data")
    inputs.dir(sourceDir)
    inputs.property("hasFullAssets", hasFullAssets)
    if (hasFullAssets || overlayFile.exists()) inputs.file(overlayFile)
    outputs.dir(outDir)
    doLast {
        val slurper = JsonSlurper()
        val out = outDir.get().asFile
        out.deleteRecursively()
        out.mkdirs()
        if (hasFullAssets && !overlayFile.isFile) {
            throw GradleException("Full build requires external content overlay: ${overlayFile.path}")
        }
        @Suppress("UNCHECKED_CAST")
        val overlayRoot = if (overlayFile.exists()) slurper.parse(overlayFile, "UTF-8") as? Map<String, Any?> else null
        @Suppress("UNCHECKED_CAST")
        val sourceUrls = (overlayRoot?.get("sourceUrls") as? Map<String, Any?>) ?: emptyMap()
        @Suppress("UNCHECKED_CAST")
        val mediaAssets = (overlayRoot?.get("mediaAssets") as? Map<String, Any?>) ?: emptyMap()
        @Suppress("UNCHECKED_CAST")
        val mediaConfig = (overlayRoot?.get("mediaConfig") as? Map<String, Any?>) ?: emptyMap()

        fun transformFullStatuses(node: Any?) {
            when (node) {
                is MutableMap<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    val map = node as MutableMap<Any?, Any?>
                    for ((k, v) in map.entries.toList()) {
                        if (k is String && (k == "assetStatus" || k == "status") && v == "not_bundled") {
                            map[k] = "bundled_local"
                        } else {
                            transformFullStatuses(v)
                        }
                    }
                }
                is List<*> -> node.forEach { transformFullStatuses(it) }
            }
        }

        fun applyFullAssetsTransform(name: String, data: Any?) {
            if (!hasFullAssets || data == null) return
            when (name) {
                "academy_assets.json" -> {
                    @Suppress("UNCHECKED_CAST")
                    val root = data as? MutableMap<String, Any?> ?: return
                    root["policy"] = "Only real game art mirrored from the official game/Endfield Talos Wiki is bundled under assets/guides/. Missing assets use a neutral category placeholder and are recorded under 'missing'; no other item's icon is substituted."
                    (root["sources"] as? List<*>)?.forEach { item ->
                        @Suppress("UNCHECKED_CAST")
                        val src = item as? MutableMap<String, Any?> ?: return@forEach
                        when (src["name"]) {
                            "Endfield Talos Wiki" -> src["license"] = "CC BY-SA 4.0 (wiki text); game artwork © Gryphline / Hypergryph"
                            "Arknights: Endfield official game" -> src["license"] = "Proprietary — unofficial fan use"
                        }
                    }
                    (root["assets"] as? List<*>)?.forEach { item ->
                        @Suppress("UNCHECKED_CAST")
                        val rec = item as? MutableMap<String, Any?> ?: return@forEach
                        if (rec["status"] == null || rec["status"] == "not_bundled") rec["status"] = "bundled_local"
                        rec["license"] = "Game artwork/icon © Gryphline / Hypergryph — unofficial non-commercial fan use; mirrored via Endfield Talos Wiki (wiki text CC BY-SA 4.0)"
                    }
                }
                "academy.json", "academy_codex.json" -> transformFullStatuses(data)
            }
        }

        val files = sourceDir.listFiles { f -> f.isFile && f.extension == "json" } ?: emptyArray()
        for (f in files.sortedBy { it.name }) {
            val data = slurper.parse(f, "UTF-8")
            val mapForFile = sourceUrls[f.name] as? Map<*, *>
            if (f.name == "media_manifest.json" && data is MutableMap<*, *>) {
                @Suppress("UNCHECKED_CAST")
                val root = data as MutableMap<String, Any?>
                val assets = root["assets"] as? List<*>
                if (assets != null && mediaAssets.isNotEmpty()) {
                    for (a in assets) {
                        @Suppress("UNCHECKED_CAST")
                        val asset = a as? MutableMap<String, Any?> ?: continue
                        val o = mediaAssets[asset["assetId"]] as? Map<*, *> ?: continue
                        if (o.containsKey("url")) asset["url"] = o["url"]
                        if (o.containsKey("source")) asset["source"] = o["source"]
                    }
                }
                @Suppress("UNCHECKED_CAST")
                val config = root["config"] as? MutableMap<String, Any?>
                if (config != null && mediaConfig.isNotEmpty()) {
                    if (mediaConfig.containsKey("cdnBaseUrlNote")) config["cdnBaseUrlNote"] = mediaConfig["cdnBaseUrlNote"]
                    if (mediaConfig.containsKey("cdnBaseUrl")) config["cdnBaseUrl"] = mediaConfig["cdnBaseUrl"]
                    @Suppress("UNCHECKED_CAST")
                    val categories = config["categories"] as? MutableMap<String, Any?>
                    if (categories != null) {
                        if (mediaConfig.containsKey("optionalDownloadable")) categories["optionalDownloadable"] = mediaConfig["optionalDownloadable"]
                        if (mediaConfig.containsKey("bundled")) categories["bundled"] = mediaConfig["bundled"]
                    }
                }
            } else if (mapForFile != null) {
                when (data) {
                    is List<*> -> {
                        for (item in data) {
                            @Suppress("UNCHECKED_CAST")
                            val m = item as? MutableMap<String, Any?> ?: continue
                            val id = m["id"] as? String ?: continue
                            val real = mapForFile[id] ?: continue
                            m["sourceUrl"] = real
                        }
                    }
                    is MutableMap<*, *> -> {
                        for ((k, v) in mapForFile) {
                            @Suppress("UNCHECKED_CAST")
                            val m = (data as MutableMap<String, Any?>)[k as String] as? MutableMap<String, Any?> ?: continue
                            m["sourceUrl"] = v
                        }
                    }
                }
            }
            applyFullAssetsTransform(f.name, data)
            File(out, f.name).writeText(JsonOutput.toJson(data) + "\n", Charsets.UTF_8)
        }
        if (hasFullAssets) {
            logger.lifecycle("Endfield content assets: full-build data generated with bundled_local statuses and external URLs")
        }
    }
}

// ===========================================================================
// Offline Open Source license registry (generated from the real dependency
// graph + bundled third-party assets).
// ===========================================================================

fun directChild(parent: Element, tag: String): Element? {
    var n = parent.firstChild
    while (n != null) {
        if (n is Element && n.tagName == tag) return n
        n = n.nextSibling
    }
    return null
}

fun childText(parent: Element?, tag: String): String {
    if (parent == null) return ""
    return directChild(parent, tag)?.textContent?.trim().orEmpty()
}

data class PomLicense(val name: String, val url: String)
data class PomInfo(
    val group: String, val artifact: String, val version: String,
    val name: String, val url: String, val org: String, val scm: String,
    val developers: List<String>, val inceptionYear: String,
    val licenses: List<PomLicense>, val parent: Triple<String, String, String>?
)

fun parsePom(file: File): PomInfo {
    val factory = DocumentBuilderFactory.newInstance()
    factory.isNamespaceAware = false
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    val doc = factory.newDocumentBuilder().parse(file)
    val root = doc.documentElement
    val licenses = ArrayList<PomLicense>()
    val licensesEl = directChild(root, "licenses")
    if (licensesEl != null) {
        var n = licensesEl.firstChild
        while (n != null) {
            val child = n
            if (child is Element && child.tagName == "license") licenses.add(PomLicense(childText(child, "name"), childText(child, "url")))
            n = child.nextSibling
        }
    }
    val parentEl = directChild(root, "parent")
    val parent = if (parentEl != null) Triple(childText(parentEl, "groupId"), childText(parentEl, "artifactId"), childText(parentEl, "version")) else null
    val orgEl = directChild(root, "organization")
    val org = listOf(childText(orgEl, "name"), childText(orgEl, "url")).filter { it.isNotBlank() }.joinToString(" · ")
    val scmEl = directChild(root, "scm")
    val scm = childText(scmEl, "url").ifBlank { childText(scmEl, "connection") }
    val devs = ArrayList<String>()
    val devsEl = directChild(root, "developers")
    if (devsEl != null) {
        var n = devsEl.firstChild
        while (n != null) {
            val child = n
            if (child is Element && child.tagName == "developer") {
                val dn = childText(child, "name")
                val dorg = childText(child, "organization")
                if (dn.isNotBlank() || dorg.isNotBlank()) devs.add(listOf(dn, dorg).filter { it.isNotBlank() }.joinToString(" · "))
            }
            n = child.nextSibling
        }
    }
    return PomInfo(
        group = childText(root, "groupId"), artifact = childText(root, "artifactId"), version = childText(root, "version"),
        name = childText(root, "name"), url = childText(root, "url"), org = org, scm = scm,
        developers = devs, inceptionYear = childText(root, "inceptionYear"),
        licenses = licenses, parent = parent
    )
}

fun findPomInGradleCache(cacheDir: File, group: String, artifact: String, version: String): File? {
    val dir = File(cacheDir, "$group/$artifact/$version")
    if (!dir.isDirectory) return null
    return dir.listFiles()?.flatMap { d -> d.listFiles()?.toList() ?: emptyList() }
        ?.firstOrNull { it.isFile && it.name.endsWith(".pom") }
}

fun jsonStr(s: String): String {
    val sb = StringBuilder("\"")
    for (ch in s) {
        when (ch) {
            '\\' -> sb.append("\\\\")
            '"' -> sb.append("\\\"")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            '\b' -> sb.append("\\b")
            '\u000C' -> sb.append("\\f")
            else -> if (ch.code < 0x20) sb.append(String.format("\\u%04x", ch.code)) else sb.append(ch)
        }
    }
    return sb.append("\"").toString()
}

fun licenseKeyFor(name: String, url: String): String {
    val n = name.lowercase(Locale.US)
    val u = url.lowercase(Locale.US)
    return when {
        n.contains("apache") || u.contains("apache.org/licenses") -> "Apache-2.0"
        n.contains("mit") -> "MIT"
        n.contains("isc") -> "ISC"
        else -> name.ifBlank { "Unknown" }
    }
}

data class DepLicense(
    val group: String, val artifact: String, val version: String, val name: String,
    val licenseKey: String, val licenseName: String, val licenseUrl: String,
    val url: String, val scm: String, val copyright: String
)
data class AssetNotice(
    val id: String, val title: String, val category: String, val license: String,
    val copyright: String, val homepage: String, val text: String
)

val generateLicenses = tasks.register("generateLicenses") {
    group = "endfield"
    description = "Generates the offline open-source license registry from the release runtime classpath."
    val textsRoot = rootProject.file("licenses/texts")
    val outRoot = layout.buildDirectory.dir("generated/endfieldAssets/licenses")
    inputs.dir(textsRoot)
    inputs.property("hasFullAssets", hasFullAssets)
    outputs.dir(outRoot)
    outputs.upToDateWhen { false }
    doLast {
        fun text(name: String): String = File(textsRoot, name).readText(Charsets.UTF_8).trim()

        // ---- resolve real runtime components + POMs ----
        val cfg = project.configurations.getByName("releaseRuntimeClasspath")
        val resolvedArtifacts = cfg.resolvedConfiguration.resolvedArtifacts
        val artifactKeys = resolvedArtifacts.map { "${it.moduleVersion.id.group}:${it.moduleVersion.id.name}:${it.moduleVersion.id.version}" }.distinct().sorted().toSet()
        val componentIds = cfg.incoming.resolutionResult.allComponents
            .mapNotNull { it.id as? ModuleComponentIdentifier }
            .distinctBy { "${it.group}:${it.module}:${it.version}" }
        val pomFiles = HashMap<String, File>()
        val query = project.dependencies.createArtifactResolutionQuery()
            .forComponents(componentIds)
            .withArtifacts(MavenModule::class.java, MavenPomArtifact::class.java)
        for (component in query.execute().resolvedComponents) {
            val id = component.id as? ModuleComponentIdentifier ?: continue
            val key = "${id.group}:${id.module}:${id.version}"
            val pomArtifact = component.getArtifacts(MavenPomArtifact::class.java).firstOrNull() as? ResolvedArtifactResult
            if (pomArtifact != null) pomFiles[key] = pomArtifact.file
        }
        val gradleCache = File(project.gradle.gradleUserHomeDir, "caches/modules-2/files-2.1")

        val deps = ArrayList<DepLicense>()
        var missingLicense = 0
        for (key in artifactKeys) {
            val pom = pomFiles[key] ?: continue
            val info = parsePom(pom)
            var licenses = info.licenses
            if (licenses.isEmpty() && info.parent != null) {
                val p = info.parent
                val parentPom = pomFiles["${p.first}:${p.second}:${p.third}"] ?: findPomInGradleCache(gradleCache, p.first, p.second, p.third)
                if (parentPom != null) licenses = parsePom(parentPom).licenses
            }
            val first = licenses.firstOrNull()
            val keyLicense = if (first != null) licenseKeyFor(first.name, first.url) else "Unknown"
            if (keyLicense == "Unknown") missingLicense++
            val parts = key.split(":")
            val effectiveGroup = info.group.ifBlank { parts[0] }
            val owner = info.org.ifBlank { info.developers.firstOrNull().orEmpty() }.ifBlank { effectiveGroup }
            val year = info.inceptionYear.take(4)
            val copyright = listOf(year, owner).filter { it.isNotBlank() }.joinToString(" ")
            // Some POMs omit <url>/<scm>; fall back to the known upstream repository so every entry has a source link.
            val scmFallback = when {
                effectiveGroup.startsWith("com.google.guava") -> "https://github.com/google/guava"
                info.url.startsWith("https://github.com/") -> info.url
                else -> ""
            }
            val scm = info.scm.ifBlank { scmFallback }
            val homepage = info.url.ifBlank { if (scm.startsWith("https://github.com/")) scm else "" }
            deps.add(
                DepLicense(
                    group = effectiveGroup,
                    artifact = info.artifact.ifBlank { parts[1] },
                    version = info.version.ifBlank { parts.getOrElse(2) { "" } },
                    name = info.name.ifBlank { "${parts[1]} ${parts.getOrElse(2) { "" }}".trim() },
                    licenseKey = keyLicense,
                    licenseName = first?.name?.ifBlank { null } ?: if (keyLicense == "Apache-2.0") "Apache License 2.0" else keyLicense,
                    licenseUrl = first?.url.orEmpty(),
                    url = homepage, scm = scm, copyright = copyright.ifBlank { owner }
                )
            )
        }

        // ---- third-party asset notices (bundled, offline) ----
        fun fontCopyright(file: String, fallback: String): String =
            text(file).lineSequence().firstOrNull { it.trim().startsWith("Copyright") }?.trim() ?: fallback

        val proprietaryNotice = if (hasFullAssets) """
            Arknights: Endfield and all related game names, logos, icons, artwork, character designs, text, data and videos are the property of Gryphline / Hypergryph and their respective rights holders.

            Endfield Codex is an unofficial, non-commercial fan-made companion app. It is not affiliated with, endorsed by, sponsored by, or approved by Gryphline / Hypergryph.

            This full APK bundles official game artwork, icons, textures, facility/enemy/item images, guide images and operator portraits for offline informational fan use, together with text/data JSON and bundled OFL fonts. Game names, item/enemy/facility names and factual data are referenced for informational fan use and are NOT covered by the MIT license that applies to this app's original source code and original assets. Optional showcase videos and HD operator splash art are downloaded on demand from sources the builder is permitted to use. If you are a rights holder and want an item removed, please contact the project owner listed in Settings → Community.

            Third-party guide text adapted from community wiki content is used under CC BY-SA 4.0 (see the Endfield Talos Wiki notice). Fonts are used under the SIL Open Font License 1.1. UI and category icons include original game icon resources for unofficial fan use plus project/Lucide vectors used under the ISC / MIT licenses. Third-party libraries are used under the Apache License 2.0 (see the dependency list).
        """.trimIndent() else """
            Arknights: Endfield and all related game names, logos, icons, artwork, character designs, text, data and videos are the property of Gryphline / Hypergryph and their respective rights holders.

            Endfield Codex is an unofficial, non-commercial fan-made companion app. It is not affiliated with, endorsed by, sponsored by, or approved by Gryphline / Hypergryph.

            This public repository bundles no official game artwork, icons, textures, videos, animations or guide images. Game names, item/enemy/facility names and factual data are referenced for informational fan use and are NOT covered by the MIT license that applies to this app's original source code and original assets. Any optional media downloads are disabled unless a local build is configured with URLs for sources the builder is permitted to use. If you are a rights holder and want an item removed, please contact the project owner listed in Settings → Community.

            Third-party guide text adapted from community wiki content is used under CC BY-SA 4.0 (see the Endfield Talos Wiki notice). Fonts are used under the SIL Open Font License 1.1. UI and category icons are project/Lucide vectors used under the ISC / MIT licenses. Third-party libraries are used under the Apache License 2.0 (see the dependency list).
        """.trimIndent()

        val wikiAttribution = if (hasFullAssets) {
            "Guide images mirrored from the Endfield Talos Wiki (items, enemies, facilities and world illustrations) are bundled in this full APK under attribution to the wiki contributors; game artwork remains © Gryphline / Hypergryph and is used for unofficial non-commercial fan reference. Records in content/data/academy_assets.json keep source URLs, dimensions and attribution."
        } else {
            "No game artwork or images from the wiki are bundled in this public repository; records in content/data/academy_assets.json keep source URLs and attribution for provenance only."
        }

        val assetNotices = listOf(
            AssetNotice(
                id = "app", title = "Endfield Codex (this application)", category = "Application",
                license = "MIT License", copyright = "Copyright (c) 2026 @for_example_me", homepage = "",
                text = text("MIT-Endfield-Codex.txt")
            ),
            AssetNotice(
                id = "font-barlow", title = "Barlow (font family)", category = "Fonts",
                license = "SIL Open Font License 1.1",
                copyright = fontCopyright("OFL-Barlow.txt", "Copyright 2017 The Barlow Project Authors"),
                homepage = "https://github.com/google/fonts/tree/main/ofl/barlow", text = text("OFL-Barlow.txt")
            ),
            AssetNotice(
                id = "font-chakra-petch", title = "Chakra Petch (font family)", category = "Fonts",
                license = "SIL Open Font License 1.1",
                copyright = fontCopyright("OFL-ChakraPetch.txt", "Copyright The Chakra Petch Project Authors"),
                homepage = "https://github.com/google/fonts/tree/main/ofl/chakrapetch", text = text("OFL-ChakraPetch.txt")
            ),
            AssetNotice(
                id = "font-mikhak", title = "Mikhak (font family)", category = "Fonts",
                license = "SIL Open Font License 1.1",
                copyright = fontCopyright("OFL-Mikhak.txt", "Copyright 2022 The Mikhak Project Authors"),
                homepage = "https://github.com/aminabedi68/Mikhak", text = text("OFL-Mikhak.txt")
            ),
            AssetNotice(
                id = "font-vazirmatn", title = "Vazirmatn (font family)", category = "Fonts",
                license = "SIL Open Font License 1.1",
                copyright = fontCopyright("OFL-Vazirmatn.txt", "Copyright 2015 The Vazirmatn Project Authors"),
                homepage = "https://github.com/rastikerdar/vazirmatn", text = text("OFL-Vazirmatn.txt")
            ),
            AssetNotice(
                id = "lucide-icons", title = "Lucide icons (including Feather-derived icons)", category = "Icons",
                license = "ISC License (Lucide) + MIT License (Feather-derived icons)",
                copyright = "Copyright (c) 2026 Lucide Icons and Contributors; Copyright (c) 2013-present Cole Bemis (Feather-derived icons)",
                homepage = "https://github.com/lucide-icons/lucide", text = text("ISC-Lucide.txt")
            ),
            AssetNotice(
                id = "endfield-wiki", title = "Community wiki guide data (Endfield Talos Wiki contributors)", category = "Content & data",
                license = "Creative Commons Attribution-ShareAlike 4.0 International (CC BY-SA 4.0)",
                copyright = "© Endfield Talos Wiki contributors", homepage = "https://creativecommons.org/licenses/by-sa/4.0/",
                text = text("CC-BY-SA-4.0.txt") + "\n\nAttribution: operator, weapon and gear guide text, plus the Learning Academy lessons, quizzes and glossary (10 stages, 50 lessons, 174 questions, 97 terms) and Codex entries (50 items, 26 enemies, 7 world entries, 37 facilities) adapted from Endfield Talos Wiki community content (Cargo tables Items, Enemies and Facilities plus wiki pages, reviewed 2026-12-28 for game version 1.7), are available under CC BY-SA 4.0. Adapted text remains under CC BY-SA 4.0; attribution belongs to the Endfield Talos Wiki contributors. $wikiAttribution"
            ),
            AssetNotice(
                id = "game-assets", title = "Arknights: Endfield game names, data & trademarks", category = "Content & data",
                license = if (hasFullAssets) "Proprietary — not open-licensed (unofficial fan use; official game artwork and icons bundled in this full APK)" else "Proprietary — not open-licensed (unofficial fan use; no game artwork bundled)",
                copyright = "© Gryphline / Hypergryph and their respective rights holders",
                homepage = "", text = proprietaryNotice
            )
        )

        // ---- license texts keyed by SPDX id ----
        val licenseTexts = linkedMapOf("Apache-2.0" to text("Apache-2.0.txt"))
        for (d in deps) if (d.licenseKey !in licenseTexts) {
            logger.warn("Endfield licenses: no bundled text for license '${d.licenseKey}' (${d.group}:${d.artifact})")
        }

        val timestamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"generatedAt\": ").append(jsonStr(timestamp)).append(",\n")
        sb.append("  \"app\": {")
        sb.append("\"name\": \"Endfield Codex\", \"version\": ").append(jsonStr(appVersionName))
        sb.append(", \"versionCode\": ").append(appVersionCode)
        sb.append(", \"package\": \"com.fem.endfield_codex\", \"license\": \"MIT\", \"copyright\": \"Copyright (c) 2026 @for_example_me\"},\n")
        sb.append("  \"licenseTexts\": {")
        sb.append(licenseTexts.entries.joinToString(",\n") { (k, v) -> "    ${jsonStr(k)}: ${jsonStr(v)}" })
        sb.append("\n  },\n")
        sb.append("  \"dependencies\": [\n")
        sb.append(deps.joinToString(",\n") { d ->
            "    {\"group\": ${jsonStr(d.group)}, \"artifact\": ${jsonStr(d.artifact)}, \"version\": ${jsonStr(d.version)}, " +
                "\"name\": ${jsonStr(d.name)}, \"license\": ${jsonStr(d.licenseKey)}, \"licenseName\": ${jsonStr(d.licenseName)}, " +
                "\"licenseUrl\": ${jsonStr(d.licenseUrl)}, \"url\": ${jsonStr(d.url)}, \"scm\": ${jsonStr(d.scm)}, \"copyright\": ${jsonStr(d.copyright)}}"
        })
        sb.append("\n  ],\n")
        sb.append("  \"assets\": [\n")
        sb.append(assetNotices.joinToString(",\n") { a ->
            "    {\"id\": ${jsonStr(a.id)}, \"title\": ${jsonStr(a.title)}, \"category\": ${jsonStr(a.category)}, " +
                "\"license\": ${jsonStr(a.license)}, \"copyright\": ${jsonStr(a.copyright)}, \"homepage\": ${jsonStr(a.homepage)}, " +
                "\"text\": ${jsonStr(a.text)}}"
        })
        sb.append("\n  ]\n}\n")

        val out = outRoot.get().asFile
        out.mkdirs()
        File(out, "licenses.json").writeText(sb.toString(), Charsets.UTF_8)
        logger.lifecycle("Endfield licenses: ${deps.size} runtime dependencies, ${assetNotices.size} asset notices, ${licenseTexts.size} license texts (missing license: $missingLicense)")
        if (deps.isEmpty()) throw GradleException("No runtime dependencies were resolved for the license registry.")
    }
}

tasks.matching {
    it.name.startsWith("merge") && (it.name.endsWith("Assets") || it.name.endsWith("Resources"))
}.configureEach {
    dependsOn(generateContentAssets, generateLicenses)
    if (hasFullAssets) dependsOn(stageExternalAssets)
}
tasks.matching { it.name == "preBuild" }.configureEach {
    dependsOn(generateContentAssets, generateLicenses)
    if (hasFullAssets) dependsOn(stageExternalAssets)
}

// A release APK must never be produced from the public source-only tree.
// Require the private external asset store (validated above) for all release outputs.
if (!hasFullAssets) {
    val blockIncompleteRelease = tasks.register("blockIncompleteRelease") {
        group = "endfield"
        description = "Fails release builds when no complete external asset store is configured."
        doLast {
            throw GradleException(
                "Refusing to build a release without the complete external asset store. " +
                    "A release APK must include all required images and icons; set ENDFIELD_ASSETS_DIR " +
                    "(or -Pendfield.assetsDir) to the private asset store outside the repository. " +
                    "Source-only debug builds remain available with assembleDebug."
            )
        }
    }
    tasks.matching {
        it.name == "preReleaseBuild" || it.name == "assembleRelease" || it.name == "bundleRelease"
    }.configureEach {
        dependsOn(blockIncompleteRelease)
    }
}

// Fail release tasks early when signing is not configured (avoid unsigned release artifacts).
val verifyReleaseSigning = tasks.register("verifyReleaseSigning") {
    group = "endfield"
    description = "Fails release builds when release signing is not configured."
    doLast {
        if (!hasReleaseSigning) {
            throw GradleException(
                "Release signing is not configured: set ENDFIELD_KEYSTORE_* environment variables " +
                    "or provide keystore.properties. Refusing to build an unsigned release."
            )
        }
    }
}
tasks.matching { it.name == "preReleaseBuild" || it.name == "assembleRelease" || it.name == "bundleRelease" }.configureEach {
    dependsOn(verifyReleaseSigning)
}
