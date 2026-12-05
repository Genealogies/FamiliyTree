#!/usr/bin/env bash
set -euo pipefail

if [[ "$GITHUB_REF" == refs/tags/* ]]; then
    version="${GITHUB_REF_NAME#v}"
else
    version="$INPUT_VERSION"
fi

if [[ ! "$version" =~ ^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)(\.(0|[1-9][0-9]*))?$ ]]; then
    echo "::error::Use MAJOR.MINOR or MAJOR.MINOR.PATCH (tags may have a v prefix)" >&2
    exit 1
fi

if [[ "$version" != *.*.* ]]; then
    version="$version.0"
fi
printf '%s\n' "$version"
