#!/usr/bin/env bash
# =============================================================================
# Mousomi AI — One-Click GitHub Push & Auto APK Build Trigger
# Stages clean Android source + CI workflow + wrapper, commits, pushes to GitHub,
# and prints the live GitHub Actions & Release APK download URLs.
#
# Usage:
#   ./scripts/one_click_push.sh
#   ./scripts/one_click_push.sh https://github.com/OWNER/REPO.git
#   ./scripts/one_click_push.sh https://github.com/OWNER/REPO.git main "Release v1.2"
# =============================================================================
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
cd "${PROJECT_ROOT}"

REPO_URL="${1:-}"
BRANCH="${2:-}"
COMMIT_MSG="${3:-Mousomi AI: One-click push for automated APK build}"

# Auto-detect remote & branch when already inside a git repository
if [[ -z "${REPO_URL}" ]] && git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  REPO_URL="$(git remote get-url origin 2>/dev/null || true)"
fi

if [[ -z "${BRANCH}" ]]; then
  if git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
    BRANCH="$(git rev-parse --abbrev-ref HEAD 2>/dev/null || echo 'main')"
    [[ "${BRANCH}" == "HEAD" ]] && BRANCH="main"
  else
    BRANCH="main"
  fi
fi

if [[ -z "${REPO_URL}" ]]; then
  echo "Error: No GitHub repository URL provided and no 'origin' git remote found." >&2
  echo "Usage: ./scripts/one_click_push.sh https://github.com/OWNER/REPO.git [branch] [commit_message]" >&2
  exit 1
fi

if [[ ! "${REPO_URL}" =~ ^(https://github\.com/[A-Za-z0-9._-]+/[A-Za-z0-9._-]+(\.git)?|git@github\.com:[A-Za-z0-9._-]+/[A-Za-z0-9._-]+(\.git)?)$ ]]; then
  echo "Error: Invalid GitHub repository URL: ${REPO_URL}" >&2
  exit 1
fi

if [[ ! "${BRANCH}" =~ ^[A-Za-z0-9._/-]+$ ]]; then
  echo "Error: Invalid branch name: ${BRANCH}" >&2
  exit 1
fi

# Ensure .env.example never has blank values that break BuildConfig.java in CI
for key in GEMINI_API_KEY ELEVENLABS_API_KEY ELEVENLABS_VOICE_ID; do
  if [[ -f .env.example ]] && grep -Eq "^${key}=[[:space:]]*$" .env.example; then
    echo "Error: ${key} is empty in .env.example; please provide a placeholder value before pushing." >&2
    exit 1
  fi
done

chmod +x gradlew scripts/*.sh

if git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  echo "==> Pushing directly from git repository to ${REPO_URL} (${BRANCH})"
  if ! git remote get-url origin >/dev/null 2>&1; then
    git remote add origin "${REPO_URL}"
  fi
  git add -A
  # Never commit private local secrets if tracked accidentally
  git reset --quiet -- .env local.properties '*.keystore' '*.jks' 2>/dev/null || true

  if ! git diff --cached --quiet; then
    GIT_AUTHOR_NAME="${GIT_AUTHOR_NAME:-$(git config user.name || echo 'Mousomi Export Bot')}"
    GIT_AUTHOR_EMAIL="${GIT_AUTHOR_EMAIL:-$(git config user.email || echo 'noreply@users.noreply.github.com')}"
    git -c user.name="${GIT_AUTHOR_NAME}" -c user.email="${GIT_AUTHOR_EMAIL}" commit -m "${COMMIT_MSG}"
  else
    echo "No local changes to commit; pushing current HEAD."
  fi
  git push -u origin "${BRANCH}"

  REPO_WEB_URL="${REPO_URL%.git}"
  if [[ "${REPO_WEB_URL}" == git@github.com:* ]]; then
    REPO_WEB_URL="https://github.com/${REPO_WEB_URL#git@github.com:}"
  fi
  echo "==> Push complete! GitHub Actions is building your APK now:"
  echo "    Actions:  ${REPO_WEB_URL}/actions"
  echo "    Releases: ${REPO_WEB_URL}/releases/tag/latest"
else
  echo "==> No .git directory found; using clean bundle snapshot push"
  "${SCRIPT_DIR}/export_github_bundle.sh" --push "${REPO_URL}" --branch "${BRANCH}" --force
fi
