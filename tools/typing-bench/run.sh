#!/usr/bin/env bash
set -e
here="$(cd "$(dirname "$0")" && pwd)"
root="$(cd "$here/../.." && pwd)"
java="${JAVA_HOME:-/c/Users/vn/dependencies/jdk-21}/bin/java"
cache="$HOME/.gradle/caches/modules-2/files-2.1"
path() { cygpath -m "$1" 2>/dev/null || echo "$1"; }
jar() { path "$(find "$cache/$1" -name "$2" | sort | tail -1)"; }
version=2.1.0
stdlib="$(jar org.jetbrains.kotlin/kotlin-stdlib "kotlin-stdlib-$version.jar")"
compiler="$(jar org.jetbrains.kotlin/kotlin-compiler-embeddable "kotlin-compiler-embeddable-$version.jar");$stdlib;$(jar org.jetbrains.kotlin/kotlin-script-runtime "kotlin-script-runtime-$version.jar");$(jar org.jetbrains.kotlin/kotlin-reflect "kotlin-reflect-$version.jar");$(jar org.jetbrains.kotlin/kotlin-daemon-embeddable "kotlin-daemon-embeddable-$version.jar");$(jar org.jetbrains.intellij.deps/trove4j "trove4j-*.jar");$(jar org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm "kotlinx-coroutines-core-jvm-*.jar");$(jar org.jetbrains/annotations "annotations-13.0.jar")"
keyboard="$root/app/src/main/java/com/v/island/keyboard"
out="$(path "$here/build")"
"$java" -cp "$compiler" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -nowarn -cp "$stdlib" -d "$out" \
    "$(path "$here/Bench.kt")" "$(path "$here/Json.kt")" "$(path "$keyboard/Prediction.kt")" "$(path "$keyboard/Grammar.kt")" "$(path "$keyboard/Keys.kt")"
"$java" -Xss64m -cp "$out;$stdlib" BenchKt "$(path "$root")" "$@"
