#!/usr/bin/env bash
# 手工构建流水线（沙箱拦截 Gradle daemon 本地 TCP 时的替代路线）
# 前置：JDK17、Android SDK build-tools 35、kotlinc 2.0.21、manual/deps 已用 Maven 拉取
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$PWD
TOOLS=${TOOLS:-$HOME/workspace/.tools}
export JAVA_HOME=$TOOLS/jdk17
export JAVA_OPTS="-Xmx1536m"
export PATH="$JAVA_HOME/bin:$PATH"
BT=$TOOLS/android-sdk/build-tools/35.0.0
ANDROID_JAR=$TOOLS/android-sdk/platforms/android-35/android.jar
KOTLINC=$TOOLS/kotlinc/bin/kotlinc
WORK=$ROOT/manual/build
rm -rf "$WORK"; mkdir -p "$WORK"/{aar,flat,gen,classes,dex}

# 1) 解包 AAR，收集 classes.jar / res / 包名 / arm64 native lib
python3 - "$ROOT" "$WORK" <<'PY'
import os, sys, zipfile, re, glob
root, work = sys.argv[1], sys.argv[2]
pkgs = []
for aar in sorted(glob.glob(os.path.join(root, 'manual/deps/*.aar'))):
    name = os.path.basename(aar)[:-4]
    dest = os.path.join(work, 'aar', name)
    os.makedirs(dest, exist_ok=True)
    with zipfile.ZipFile(aar) as z:
        z.extractall(dest)
    manifest = os.path.join(dest, 'AndroidManifest.xml')
    if os.path.exists(manifest):
        m = re.search(r'package="([^"]+)"', open(manifest, encoding='utf-8', errors='ignore').read())
        if m: pkgs.append(m.group(1))
open(os.path.join(work, 'packages.txt'), 'w').write(':'.join(sorted(set(pkgs))))
print('library packages:', len(set(pkgs)))
PY

# 1b) 图标瘦身：material-icons-extended 全量 classes.jar 约 37MB（数千个图标），
# 实际只用几十个。只把 manual/used-extended-icons.txt 列出的图标类打进 dex，
# 并校验源码用到的每个图标要么在 core 包、要么在清单里，漏了构建直接失败，
# 避免运行时缺类闪退。编译 classpath 仍用全量包，不影响编译。
python3 - "$ROOT" "$WORK" <<'PYEOF'
import os, re, sys, zipfile, glob
root, work = sys.argv[1], sys.argv[2]
keep = [l.strip() for l in open(os.path.join(root, 'manual/used-extended-icons.txt'))
        if l.strip() and not l.startswith('#')]
ext = glob.glob(os.path.join(work, 'aar/material-icons-extended-*/classes.jar'))[0]
core = glob.glob(os.path.join(work, 'aar/material-icons-core-*/classes.jar'))[0]
def icon_names(jar):
    with zipfile.ZipFile(jar) as z:
        return {re.sub(r'.*icons/(filled|outlined)/([A-Za-z0-9]+)Kt\.class',
                       r'\1/\2', n) for n in z.namelist()
                if re.search(r'icons/(filled|outlined)/[A-Za-z0-9]+Kt\.class$', n)}
core_icons = icon_names(core)
src = ""
for dp, _, fns in os.walk(os.path.join(root, 'app/src/main/java')):
    for fn in fns:
        if fn.endswith('.kt'):
            src += open(os.path.join(dp, fn), encoding='utf-8').read()
used = {f"{m.group(1).lower()}/{m.group(2)}" for m in
        re.finditer(r'Icons\.(Filled|Outlined)\s*\.\s*([A-Za-z0-9]+)', src)}
missing = sorted(u for u in used if u not in core_icons and u not in keep)
if missing:
    sys.exit('图标未收录（加到 manual/used-extended-icons.txt）: ' + ', '.join(missing))
out = os.path.join(work, 'icons-extended-filtered.jar')
with zipfile.ZipFile(ext) as zin, zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED) as zout:
    names = set(zin.namelist())
    for k in keep:
        entry = f'androidx/compose/material/icons/{k}Kt.class'
        if entry not in names:
            sys.exit(f'extended 包里没有图标类: {entry}')
        zout.writestr(entry, zin.read(entry))
print(f'icons: used={len(used)} core={len(core_icons)} extended kept={len(keep)}')
# core 图标包同样过滤：只留 Icons 持有类 + 用到的图标 + material3 内部引用的图标
extra_core = ['automirrored/filled/KeyboardArrowLeft',
              'automirrored/filled/KeyboardArrowRight',
              'filled/ArrowDropDown', 'filled/DateRange']
core_keep = sorted((used & core_icons)) + extra_core
unpacked = sorted(u for u in used if u not in keep and u not in core_keep)
if unpacked:
    sys.exit('图标未打包: ' + ', '.join(unpacked))
out2 = os.path.join(work, 'icons-core-filtered.jar')
with zipfile.ZipFile(core) as zin, zipfile.ZipFile(out2, 'w', zipfile.ZIP_DEFLATED) as zout:
    names = set(zin.namelist())
    for n in sorted(names):
        if re.search(r'icons/Icons(\$[A-Za-z]+)*\.class$', n) or n.endswith('icons/IconsKt.class'):
            zout.writestr(n, zin.read(n))
    for k in core_keep:
        entry = f'androidx/compose/material/icons/{k}Kt.class'
        if entry not in names:
            sys.exit(f'core 包里没有图标类: {entry}')
        zout.writestr(entry, zin.read(entry))
print(f'core icons kept={len(core_keep)}')
PYEOF

# 2) aapt2 编译资源（App 资源优先）
"$BT/aapt2" compile --dir app/src/main/res -o "$WORK/flat/app.zip"
FLATS=("$WORK/flat/app.zip")
for d in "$WORK"/aar/*/res; do
  [ -d "$d" ] || continue
  name=$(basename "$(dirname "$d")")
  if "$BT/aapt2" compile --dir "$d" -o "$WORK/flat/$name.zip" 2>"$WORK/flat/$name.err"; then
    FLATS+=("$WORK/flat/$name.zip")
  else
    echo "warn: skip res of $name"; cat "$WORK/flat/$name.err"
  fi
done
PKGS=$(cat "$WORK/packages.txt")
sed 's|<manifest |<manifest package="com.mixia.app" |' \
  app/src/main/AndroidManifest.xml > "$WORK/AndroidManifest.xml"
"$BT/aapt2" link -o "$WORK/unsigned.apk" -I "$ANDROID_JAR" \
  --manifest "$WORK/AndroidManifest.xml" \
  --custom-package com.mixia.app \
  --java "$WORK/gen" --extra-packages "$PKGS" \
  --min-sdk-version 26 --target-sdk-version 35 \
  --version-code 1 --version-name 1.0.0 \
  --auto-add-overlay "${FLATS[@]}"

# 3) 编译 R.java
find "$WORK/gen" -name '*.java' > "$WORK/r-sources.txt"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -cp "$ANDROID_JAR" -d "$WORK/classes" @"$WORK/r-sources.txt"

# 4) Kotlin 编译（含 Compose 编译器插件）
CP="$ANDROID_JAR:$WORK/classes"
for j in "$WORK"/aar/*/classes.jar; do CP="$CP:$j"; done
for j in manual/deps/*.jar; do
  case "$(basename "$j")" in
    junit*|hamcrest*|json-20*|kotlin-compose-compiler*) continue;;
  esac
  CP="$CP:$j"
done
COMPOSE_PLUGIN=$(ls manual/deps/kotlin-compose-compiler-plugin-2*.jar | head -1)
find app/src/main/java -name '*.kt' > "$WORK/kotlin-sources.txt"
"$KOTLINC" -cp "$CP" -Xplugin="$COMPOSE_PLUGIN" \
  -jvm-target 17 -no-stdlib -d "$WORK/classes" @"$WORK/kotlin-sources.txt"

# 5) d8 转 dex（只带运行时依赖）
(cd "$WORK/classes" && zip -q -r "$WORK/app-classes.jar" .)
DEX_INPUTS=("$WORK/app-classes.jar" "$WORK/icons-extended-filtered.jar" "$WORK/icons-core-filtered.jar")
for j in "$WORK"/aar/*/classes.jar; do
  case "$j" in *material-icons-extended*|*material-icons-core*) continue;; esac
  DEX_INPUTS+=("$j")
done
for j in manual/deps/*.jar; do
  case "$(basename "$j")" in
    junit*|hamcrest*|json-20*|kotlin-compose-compiler*|annotations-*|kotlin-stdlib-common*|auto-common*|javapoet*) continue;;
  esac
  DEX_INPUTS+=("$j")
done
"$BT/d8" --min-api 26 --lib "$ANDROID_JAR" --output "$WORK/dex" "${DEX_INPUTS[@]}"

# 6) 组装 APK：dex + 指定 ABI native lib（ABI=arm64-v8a 默认 / armeabi-v7a）
ABI=${ABI:-arm64-v8a}
case "$ABI" in
  arm64-v8a) ABI_LABEL=arm64 ;;
  armeabi-v7a) ABI_LABEL=armeabi-v7a ;;
  *) echo "不支持的 ABI: $ABI" >&2; exit 1 ;;
esac
cp "$WORK/unsigned.apk" "$WORK/app.apk"
(cd "$WORK/dex" && zip -q "$WORK/app.apk" classes*.dex)
for so in "$WORK"/aar/*/jni/"$ABI"/*.so; do
  [ -e "$so" ] || continue
  mkdir -p "$WORK/native/lib/$ABI"
  cp "$so" "$WORK/native/lib/$ABI/"
done
# 该 ABI 必须真有 native lib，空包/错架构直接失败
ls "$WORK/native/lib/$ABI"/*.so >/dev/null
if [ -d "$WORK/native" ]; then
  (cd "$WORK/native" && zip -q -r "$WORK/app.apk" lib)
fi

# 7) 对齐 + 签名（自用 debug 签名）
"$BT/zipalign" -f -p 4 "$WORK/app.apk" "$WORK/aligned.apk"
KS=$ROOT/manual/debug.keystore
if [ ! -f "$KS" ]; then
  "$JAVA_HOME/bin/keytool" -genkeypair -keystore "$KS" -storepass android \
    -alias mixia -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Mixia Dev, O=Du, C=CN"
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --out "$ROOT/manual/mixia-v1.0.0-$ABI_LABEL.apk" "$WORK/aligned.apk"
"$BT/apksigner" verify --verbose "$ROOT/manual/mixia-v1.0.0-$ABI_LABEL.apk"
echo "APK: $ROOT/manual/mixia-v1.0.0-$ABI_LABEL.apk"
ls -lh "$ROOT/manual/mixia-v1.0.0-$ABI_LABEL.apk"
sha256sum "$ROOT/manual/mixia-v1.0.0-$ABI_LABEL.apk"
