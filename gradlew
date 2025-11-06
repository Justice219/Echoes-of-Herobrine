#!/usr/bin/env bash

set -euo pipefail

# Resolve project root
SCRIPT="${BASH_SOURCE[0]:-$0}"
APP_HOME="$(cd "$(dirname "$SCRIPT")" && pwd -P)"
WRAPPER_PROPERTIES="$APP_HOME/gradle/wrapper/gradle-wrapper.properties"

if [[ ! -f "$WRAPPER_PROPERTIES" ]]; then
  echo "Missing gradle/wrapper/gradle-wrapper.properties" >&2
  exit 1
fi

# Extract distribution URL and unescape '\:'
distributionUrl="$(sed -n 's/^distributionUrl=//p' "$WRAPPER_PROPERTIES" | tr -d '\r')"
distributionUrl="${distributionUrl//\\:/:}"

if [[ -z "$distributionUrl" ]]; then
  echo "distributionUrl not configured in gradle-wrapper.properties" >&2
  exit 1
fi

GRADLE_USER_HOME="${GRADLE_USER_HOME:-$APP_HOME/.gradle}"
DIST_DIR="$GRADLE_USER_HOME/wrapper/dists"
DIST_ZIP_NAME="$(basename "$distributionUrl")"
DIST_NAME="${DIST_ZIP_NAME%.zip}"
DIST_ZIP_PATH="$DIST_DIR/$DIST_ZIP_NAME"
UNPACK_DIR="$DIST_DIR/$DIST_NAME"

mkdir -p "$DIST_DIR"

download() {
  if command -v curl >/dev/null 2>&1; then
    curl -fL "$distributionUrl" -o "$DIST_ZIP_PATH"
  elif command -v wget >/dev/null 2>&1; then
    wget -O "$DIST_ZIP_PATH" "$distributionUrl"
  else
    echo "Neither curl nor wget is available to download Gradle ($distributionUrl)" >&2
    exit 1
  fi
}

if [[ ! -f "$DIST_ZIP_PATH" ]]; then
  echo "Downloading Gradle distribution: $distributionUrl"
  download
fi

if [[ ! -d "$UNPACK_DIR" ]]; then
  echo "Unpacking Gradle distribution to $UNPACK_DIR"
  mkdir -p "$UNPACK_DIR"
  if command -v unzip >/dev/null 2>&1; then
    unzip -q "$DIST_ZIP_PATH" -d "$UNPACK_DIR"
  else
    echo "unzip is required to extract $DIST_ZIP_PATH" >&2
    exit 1
  fi
fi

GRADLE_BIN="$(find "$UNPACK_DIR" -type f -name 'gradle' -path '*/bin/gradle' 2>/dev/null | head -n 1 || true)"

if [[ -z "$GRADLE_BIN" ]]; then
  echo "Unable to locate Gradle executable inside $UNPACK_DIR" >&2
  exit 1
fi

export GRADLE_USER_HOME
exec "$GRADLE_BIN" "$@"
