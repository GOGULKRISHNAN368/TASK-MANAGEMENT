#!/usr/bin/env sh
set -eu
if command -v mvn >/dev/null 2>&1; then exec mvn "$@"; fi
version=3.9.11
base_dir="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
maven_home="$base_dir/.mvn/apache-maven-$version"
if [ ! -x "$maven_home/bin/mvn" ]; then
  archive="${TMPDIR:-/tmp}/apache-maven-$version.tar.gz"
  curl -fsSL "https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/$version/apache-maven-$version-bin.tar.gz" -o "$archive"
  mkdir -p "$base_dir/.mvn"
  tar -xzf "$archive" -C "$base_dir/.mvn"
fi
exec "$maven_home/bin/mvn" "$@"
