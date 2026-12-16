#!/usr/bin/env python3
"""按 Gradle .module 元数据解析并下载依赖到 manual/deps（curl 走系统代理）。
沙箱拦截 Gradle daemon 本地 TCP 时的手工构建前置步骤。"""
import json, os, re, subprocess, sys
from collections import deque

REPOS = ["https://dl.google.com/dl/android/maven2",
         "https://repo.maven.apache.org/maven2"]
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "deps")
os.makedirs(OUT, exist_ok=True)

# 种子版本必须对齐（模拟 Gradle BOM + 冲突取高）：v0.1.0 闪退源于
# fragment 1.2.5 / lifecycle 混版 / compose 1.7.0 与 1.7.6 混版等古老传递依赖。
SEEDS = [
    ("androidx.core", "core", "1.15.0"),
    ("androidx.core", "core-ktx", "1.15.0"),
    ("androidx.activity", "activity", "1.9.3"),
    ("androidx.activity", "activity-ktx", "1.9.3"),
    ("androidx.activity", "activity-compose", "1.9.3"),
    ("androidx.fragment", "fragment", "1.8.5"),
    ("androidx.fragment", "fragment-ktx", "1.8.5"),
    ("androidx.appcompat", "appcompat", "1.7.0"),
    ("androidx.appcompat", "appcompat-resources", "1.7.0"),
    ("androidx.savedstate", "savedstate", "1.2.1"),
    ("androidx.savedstate", "savedstate-ktx", "1.2.1"),
    ("androidx.collection", "collection", "1.4.4"),
    ("androidx.collection", "collection-ktx", "1.4.4"),
    ("androidx.emoji2", "emoji2", "1.4.0"),
    ("androidx.profileinstaller", "profileinstaller", "1.4.1"),
    ("androidx.startup", "startup-runtime", "1.1.1"),
    ("androidx.tracing", "tracing", "1.2.0"),
    # Compose BOM 2024.12.01 对齐到 1.7.6
    ("androidx.compose.ui", "ui", "1.7.6"),
    ("androidx.compose.ui", "ui-graphics", "1.7.6"),
    ("androidx.compose.ui", "ui-text", "1.7.6"),
    ("androidx.compose.ui", "ui-unit", "1.7.6"),
    ("androidx.compose.ui", "ui-geometry", "1.7.6"),
    ("androidx.compose.ui", "ui-util", "1.7.6"),
    ("androidx.compose.foundation", "foundation", "1.7.6"),
    ("androidx.compose.foundation", "foundation-layout", "1.7.6"),
    ("androidx.compose.animation", "animation", "1.7.6"),
    ("androidx.compose.animation", "animation-core", "1.7.6"),
    ("androidx.compose.material", "material-ripple", "1.7.6"),
    ("androidx.compose.runtime", "runtime", "1.7.6"),
    ("androidx.compose.runtime", "runtime-saveable", "1.7.6"),
    ("androidx.compose.material3", "material3", "1.3.1"),
    ("androidx.compose.material", "material-icons-core", "1.7.6"),
    ("androidx.compose.material", "material-icons-extended", "1.7.6"),
    ("androidx.biometric", "biometric", "1.1.0"),
    # Lifecycle 全线 2.8.7
    ("androidx.lifecycle", "lifecycle-common", "2.8.7"),
    ("androidx.lifecycle", "lifecycle-runtime", "2.8.7"),
    ("androidx.lifecycle", "lifecycle-runtime-ktx", "2.8.7"),
    ("androidx.lifecycle", "lifecycle-runtime-compose", "2.8.7"),
    ("androidx.lifecycle", "lifecycle-viewmodel", "2.8.7"),
    ("androidx.lifecycle", "lifecycle-viewmodel-ktx", "2.8.7"),
    ("androidx.lifecycle", "lifecycle-viewmodel-savedstate", "2.8.7"),
    ("androidx.lifecycle", "lifecycle-livedata-core", "2.8.7"),
    ("androidx.lifecycle", "lifecycle-process", "2.8.7"),
    ("org.jetbrains.kotlinx", "kotlinx-coroutines-android", "1.8.1"),
    ("org.jetbrains.kotlinx", "kotlinx-coroutines-core", "1.8.1"),
    ("com.squareup.okhttp3", "okhttp", "4.12.0"),
    ("com.journeyapps", "zxing-android-embedded", "4.3.0"),
    ("junit", "junit", "4.13.2"),
    ("org.json", "json", "20240303"),
    ("org.jetbrains.kotlin", "kotlin-compose-compiler-plugin-embeddable", "2.0.21"),
    ("org.jetbrains.kotlin", "kotlin-stdlib", "2.0.21"),
]

def curl(url, dest=None):
    cmd = ["curl", "-sL", "--fail", url]
    if dest:
        cmd += ["-o", dest]
        return subprocess.run(cmd).returncode == 0
    p = subprocess.run(cmd, capture_output=True)
    return p.stdout if p.returncode == 0 else None

def vkey(v):
    parts = []
    for x in re.split(r"[.-]", v):
        parts.append((0, int(x), "") if x.isdigit() else (1, 0, x))
    return parts

def module_path(g, a, v):
    return f"{g.replace('.', '/')}/{a}/{v}/{a}-{v}"

def fetch_module(g, a, v):
    for repo in REPOS:
        data = curl(f"{repo}/{module_path(g, a, v)}.module")
        if data:
            return repo, json.loads(data)
    return None, None

def pick_variant(mod):
    best, best_score = None, -1
    for var in mod.get("variants", []):
        attrs = var.get("attributes", {})
        usage = attrs.get("org.gradle.usage", "")
        if usage not in ("java-api", "java-runtime"):
            continue
        name = var.get("name", "")
        if any(k in name for k in ("Sources", "Stubs", "metadata", "samples", "lint", "truth")):
            continue
        score = 0
        if usage == "java-runtime":
            score += 2
        lib = attrs.get("org.gradle.libraryelements", "")
        if lib in ("jar", "aar"):
            score += 4
        plat = attrs.get("org.jetbrains.kotlin.platform.type", "")
        if plat == "androidJvm":
            score += 8
        elif plat == "jvm":
            score += 4
        if var.get("files"):
            score += 1
        if "releaseRuntime" in name or name in ("runtimeElements", "releaseRuntimeElements"):
            score += 16
        if var.get("available-at"):
            score += 8
        if score > best_score:
            best, best_score = var, score
    return best

resolved = {}   # (g,a) -> version
queue = deque(SEEDS)
artifacts = []  # (repo, g, a, v, filename)

while queue:
    g, a, v = queue.popleft()
    cur = resolved.get((g, a))
    if cur and vkey(cur) >= vkey(v):
        continue
    resolved[(g, a)] = v
    repo, mod = fetch_module(g, a, v)
    if mod is None:
        # 无 .module：按 jar 下载（kotlin-stdlib 等）
        artifacts.append((None, g, a, v, f"{a}-{v}.aar"))
        artifacts.append((None, g, a, v, f"{a}-{v}.jar"))
        continue
    var = pick_variant(mod)
    if var is None:
        print(f"warn: no runtime variant {g}:{a}:{v}", file=sys.stderr)
        continue
    for f in var.get("files", []):
        artifacts.append((repo, g, a, v, f["url"]))
    avail = var.get("available-at")
    if avail:
        queue.append((avail["group"], avail["module"], avail["version"]))
    for dep in var.get("dependencies", []):
        dg, da = dep["group"], dep["module"]
        dv = dep.get("version", {}).get("requires") or dep.get("version", {}).get("strictly")
        if not dv or dv.startswith("["):
            continue
        if (dg, da) not in resolved or vkey(dv) > vkey(resolved[(dg, da)]):
            queue.append((dg, da, dv))

# 只保留最终版本的文件
final = {}
for repo, g, a, v, fn in artifacts:
    if resolved.get((g, a)) == v:
        final[fn] = (repo, g, a, v)

print(f"{len(resolved)} modules, {len(final)} files")
failed = []
for fn, (repo, g, a, v) in sorted(final.items()):
    dest = os.path.join(OUT, fn)
    if os.path.exists(dest) and os.path.getsize(dest) > 0:
        continue
    urls = []
    if repo:
        urls.append(f"{repo}/{module_path(g, a, v).rsplit('/', 1)[0]}/{fn}")
    for r in REPOS:
        u = f"{r}/{g.replace('.', '/')}/{a}/{v}/{fn}"
        if u not in urls:
            urls.append(u)
    ok = any(curl(u, dest) for u in urls)
    print(("ok  " if ok else "FAIL"), fn)
    if not ok:
        # aar/jar 二选一的回退文件，另一个成功即可
        alt = fn[:-4] + (".jar" if fn.endswith(".aar") else ".aar")
        if alt not in final:
            failed.append(fn)
        elif os.path.exists(os.path.join(OUT, alt)):
            pass
        else:
            failed.append(fn)
if failed:
    print("failed:", failed, file=sys.stderr)
    sys.exit(1)
print("deps ready in", OUT)
