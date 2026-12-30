#!/usr/bin/env bash
# Picks the version of a release, from the tag so 0.2.0 becomes 0.2.0 with the Android version code 2000, or on a run by hand from the version asked for, else from the project settings.
set -euo pipefail

if [[ "${GITHUB_REF:-}" == refs/tags/* ]]; then
  version="${GITHUB_REF_NAME#v}"
elif [[ -n "${RELEASE_VERSION:-}" ]]; then
  version="${RELEASE_VERSION#v}"
else
  version=$(grep '^app.version=' gradle.properties | cut -d= -f2 | tr -d '\r')
fi
# The version goes into later commands, so only a plain one is taken.
if [[ ! "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-[0-9A-Za-z.-]+)?$ ]]; then
  echo "::error::The version must look like 0.6.1 or 0.6.1-beta.1"
  exit 1
fi
IFS=. read -r major minor patch <<< "${version%%-*}"
code=$(( 10#$major * 1000000 + 10#$minor * 1000 + 10#$patch ))
echo "Version $version, version code $code"
echo "name=$version" >> "$GITHUB_OUTPUT"
echo "args=-Papp.version=$version -Papp.versionCode=$code" >> "$GITHUB_OUTPUT"
