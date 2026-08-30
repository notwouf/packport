#!/usr/bin/env bash
set -euo pipefail

repo_root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
core_sources="$repo_root/adapter-core/src/main"

if rg -n '(^|import[[:space:]])net\.(minecraft|fabricmc|minecraftforge|neoforged)\.' "$core_sources"; then
  echo "adapter-core must not depend on Minecraft or loader APIs." >&2
  exit 1
fi

echo "Core dependency boundary passed: adapter-core has no loader imports."
