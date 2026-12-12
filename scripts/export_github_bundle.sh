#!/usr/bin/env bash
# =============================================================================
# Mousomi AI — Clean GitHub Export & One-Click Push Bundle Helper
# Bundles all Android source files, Gradle wrapper, GitHub Actions APK workflow,
# firebase_applet_config.xml, debug.keystore.base64, and optional app/google-services.json
# while strictly excluding local secrets (.env, local.properties, raw keystores).
#
# Usage:
#   ./scripts/export_github_bundle.sh
#   ./scripts/export_github_bundle.sh --out dist/mousomi-github-bundle.zip
#   ./scripts/export_github_bundle.sh --push https://github.com/USER/REPO.git --branch main
#   ./scripts/export_github_bundle.sh --push https://github.com/USER/REPO.git --branch main --force
# =============================================================================
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
OUT_ZIP="${PROJECT_ROOT}/dist/mousomi-ai-github-bundle.zip"
PUSH_REPO=""
PUSH_BRANCH="main"
FORCE_PUSH=0
EXPECTED_PACKAGE="com.aistudio.mousomiai.xkmzpq"

usage() {
  cat <<'EOF'
Usage: ./scripts/export_github_bundle.sh [options]

Options:
  --out <path>       Output zip archive path (default: dist/mousomi-ai-github-bundle.zip)
  --push <repo_url>  Push clean bundle directly to a custom GitHub repo URL
                     (accepts https://github.com/OWNER/REPO.git or git@github.com:OWNER/REPO.git)
  --branch <name>    Target git branch when pushing (default: main)
  --force            Force-push snapshot when target branch already has unrelated commits
  -h, --help         Show this help message
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --out)
      [[ $# -ge 2 ]] || { echo "Error: --out requires a path" >&2; exit 1; }
      OUT_ZIP="$2"
      shift 2
      ;;
    --push)
      [[ $# -ge 2 ]] || { echo "Error: --push requires a GitHub repository URL" >&2; exit 1; }
      PUSH_REPO="$2"
      shift 2
      ;;
    --branch)
      [[ $# -ge 2 ]] || { echo "Error: --branch requires a branch name" >&2; exit 1; }
      PUSH_BRANCH="$2"
      shift 2
      ;;
    --force)
      FORCE_PUSH=1
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "Error: Unknown argument: $1" >&2
      usage >&2
      exit 1
      ;;
  esac
done

# Validate custom GitHub repo URL strictly (blocks command/protocol injection)
if [[ -n "${PUSH_REPO}" ]]; then
  if [[ ! "${PUSH_REPO}" =~ ^(https://github\.com/[A-Za-z0-9._-]+/[A-Za-z0-9._-]+(\.git)?|git@github\.com:[A-Za-z0-9._-]+/[A-Za-z0-9._-]+(\.git)?)$ ]]; then
    echo "Error: Invalid GitHub repository URL. Expected https://github.com/OWNER/REPO.git or git@github.com:OWNER/REPO.git" >&2
    exit 1
  fi
fi

if [[ ! "${PUSH_BRANCH}" =~ ^[A-Za-z0-9._/-]+$ ]]; then
  echo "Error: Invalid branch name: ${PUSH_BRANCH}" >&2
  exit 1
fi

echo "==> Checking required project files in ${PROJECT_ROOT}"
REQUIRED_FILES=(
  "gradlew"
  "gradle/wrapper/gradle-wrapper.jar"
  "gradle/wrapper/gradle-wrapper.properties"
  "settings.gradle.kts"
  "build.gradle.kts"
  "app/build.gradle.kts"
  ".env.example"
  ".github/workflows/android-build.yml"
  "app/src/main/res/values/firebase_applet_config.xml"
  "debug.keystore.base64"
)

MISSING=0
for rel in "${REQUIRED_FILES[@]}"; do
  if [[ ! -f "${PROJECT_ROOT}/${rel}" ]]; then
    echo "  [MISSING] ${rel}" >&2
    MISSING=1
  else
    echo "  [OK]      ${rel}"
  fi
done

if [[ "${MISSING}" -ne 0 ]]; then
  echo "Error: One or more required files are missing. Aborting export." >&2
  exit 1
fi

HAS_GOOGLE_SERVICES=0
if [[ -f "${PROJECT_ROOT}/app/google-services.json" ]]; then
  echo "  [OK]      app/google-services.json (found — validating)"
  if ! grep -q "\"package_name\"[[:space:]]*:[[:space:]]*\"${EXPECTED_PACKAGE}\"" "${PROJECT_ROOT}/app/google-services.json"; then
    echo "Error: app/google-services.json does not match expected package ${EXPECTED_PACKAGE}." >&2
    exit 1
  fi
  if ! grep -q "apps.googleusercontent.com" "${PROJECT_ROOT}/app/google-services.json"; then
    echo "Warning: No Google OAuth Web Client ID detected inside app/google-services.json." >&2
  fi
  HAS_GOOGLE_SERVICES=1
else
  echo "  [INFO]    app/google-services.json not present locally (CI builds Debug APK cleanly; add GOOGLE_SERVICES_JSON_BASE64 secret for Firebase/Release)."
fi

STAGING_DIR="$(mktemp -d)"
trap 'rm -rf "${STAGING_DIR}"' EXIT
BUNDLE_DIR="${STAGING_DIR}/mousomi-ai"
mkdir -p "${BUNDLE_DIR}"

echo "==> Copying clean project tree (excluding .env, raw keystores, build caches, and .git)"
if command -v rsync >/dev/null 2>&1; then
  rsync -a \
    --exclude='.git/' \
    --exclude='.gradle/' \
    --exclude='.kotlin/' \
    --exclude='.idea/' \
    --exclude='.aistudio/' \
    --exclude='.build-outputs/' \
    --exclude='build/' \
    --exclude='app/build/' \
    --exclude='dist/' \
    --exclude='local.properties' \
    --exclude='.env' \
    --exclude='debug.keystore' \
    --exclude='release.keystore' \
    --exclude='*.jks' \
    --exclude='*.keystore' \
    --exclude='*.p12' \
    --exclude='*.pk8' \
    --exclude='.DS_Store' \
    "${PROJECT_ROOT}/" "${BUNDLE_DIR}/"
else
  tar -C "${PROJECT_ROOT}" \
    --exclude='.git' \
    --exclude='.gradle' \
    --exclude='.kotlin' \
    --exclude='.idea' \
    --exclude='.aistudio' \
    --exclude='.build-outputs' \
    --exclude='build' \
    --exclude='app/build' \
    --exclude='dist' \
    --exclude='local.properties' \
    --exclude='.env' \
    --exclude='debug.keystore' \
    --exclude='release.keystore' \
    --exclude='*.jks' \
    --exclude='*.keystore' \
    --exclude='*.p12' \
    --exclude='*.pk8' \
    --exclude='.DS_Store' \
    -cf - . | tar -C "${BUNDLE_DIR}" -xf -
fi

chmod +x "${BUNDLE_DIR}/gradlew"
for script_file in "${BUNDLE_DIR}"/scripts/*.sh; do
  if [[ -f "${script_file}" ]]; then
    chmod +x "${script_file}"
  fi
done

# Double-check critical files survived staging and no .env leaked
test -f "${BUNDLE_DIR}/debug.keystore.base64"
test -f "${BUNDLE_DIR}/.github/workflows/android-build.yml"
if [[ -f "${BUNDLE_DIR}/.env" ]]; then
  rm -f "${BUNDLE_DIR}/.env"
fi

mkdir -p "$(dirname "${OUT_ZIP}")"
rm -f "${OUT_ZIP}"

echo "==> Creating clean archive at ${OUT_ZIP}"
if command -v zip >/dev/null 2>&1; then
  (cd "${BUNDLE_DIR}" && zip -rq "${OUT_ZIP}" .)
elif command -v python3 >/dev/null 2>&1; then
  python3 - "${BUNDLE_DIR}" "${OUT_ZIP}" <<'PY'
import os, sys, zipfile
src, dst = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(dst, 'w', zipfile.ZIP_DEFLATED) as zf:
    for root, _, files in os.walk(src):
        for name in sorted(files):
            full = os.path.join(root, name)
            rel = os.path.relpath(full, src)
            zf.write(full, rel)
PY
else
  echo "Error: Neither 'zip' nor 'python3' is installed to build the archive." >&2
  exit 1
fi

echo "==> Bundle ready: ${OUT_ZIP}"

if [[ -n "${PUSH_REPO}" ]]; then
  echo "==> Initializing clean Git snapshot and pushing to ${PUSH_REPO} (${PUSH_BRANCH})"
  (
    cd "${BUNDLE_DIR}"
    git init -q
    git checkout -q -B "${PUSH_BRANCH}"
    git add -A
    if [[ "${HAS_GOOGLE_SERVICES}" -eq 1 ]]; then
      git add -f app/google-services.json
    fi

    GIT_AUTHOR_NAME="${GIT_AUTHOR_NAME:-$(git config user.name || echo 'Mousomi Export Bot')}"
    GIT_AUTHOR_EMAIL="${GIT_AUTHOR_EMAIL:-$(git config user.email || echo 'noreply@users.noreply.github.com')}"
    git -c user.name="${GIT_AUTHOR_NAME}" -c user.email="${GIT_AUTHOR_EMAIL}" \
      commit -q -m "Export Mousomi AI Android project with CI & One-Click APK workflow"

    git remote add origin "${PUSH_REPO}"
    if [[ "${FORCE_PUSH}" -eq 1 ]]; then
      git push -u --force origin "${PUSH_BRANCH}"
    else
      git push -u origin "${PUSH_BRANCH}"
    fi
  )

  REPO_WEB_URL="${PUSH_REPO%.git}"
  if [[ "${REPO_WEB_URL}" == git@github.com:* ]]; then
    REPO_WEB_URL="https://github.com/${REPO_WEB_URL#git@github.com:}"
  fi
  echo "==> Push complete!"
  echo "    Actions:  ${REPO_WEB_URL}/actions"
  echo "    Releases: ${REPO_WEB_URL}/releases/tag/latest"
fi
