#!/usr/bin/env bash
# Membangun AmberProfiler.jar (Java 8 ke atas) ke aset aplikasi. Jalankan ulang setelah mengubah sumbernya.
set -euo pipefail
cd "$(dirname "$0")"
rm -rf out && mkdir out
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -encoding UTF-8 -d out src/com/amber/profiler/AmberProfiler.java
printf 'Premain-Class: com.amber.profiler.AmberProfiler\n' > out/manifest.txt
rm -f ../../app/src/main/assets/components/launcher/AmberProfiler.jar
java -m jdk.jartool/sun.tools.jar.Main --create --file ../../app/src/main/assets/components/launcher/AmberProfiler.jar \
  --manifest out/manifest.txt -C out com
rm -rf out
