#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 2 ]]; then
  echo "Usage: $0 <source-schema.json> <target-schema.json>" >&2
  exit 2
fi

repo_root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
gradle_wrapper="$repo_root/gradlew"
source_schema=$1
target_schema=$2
if [[ "$source_schema" != /* ]]; then
  source_schema="$repo_root/$source_schema"
fi
if [[ "$target_schema" != /* ]]; then
  target_schema="$repo_root/$target_schema"
fi
report_dir="${PACKPORT_SCHEMA_GATE_REPORT_DIR:-$repo_root/build/schema-gate}"
mkdir -p "$report_dir"

set +e
"$gradle_wrapper" :adapter-cli:run --args="diff $source_schema $target_schema --report $report_dir/diff.json"
status=$?
set -e

if [[ $status -eq 3 ]]; then
  echo "Schema publication blocked: unclassified changes were found." >&2
  echo "Report: $report_dir/diff.json" >&2
  exit 1
fi
if [[ $status -ne 0 ]]; then
  echo "Schema diff failed with exit code $status." >&2
  exit "$status"
fi

echo "Schema publication gate passed: all changes are classified."
