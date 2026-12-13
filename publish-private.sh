#!/usr/bin/env bash
set -euo pipefail

REPO_NAME="${1:-keydock-android}"
if [[ ! "$REPO_NAME" =~ ^[A-Za-z0-9._-]+$ ]]; then
  echo "ERROR: Repository name contains unsupported characters."
  exit 1
fi

for command in gh git; do
  if ! command -v "$command" >/dev/null 2>&1; then
    echo "ERROR: Required command not found: $command"
    exit 1
  fi
done

if ! gh auth status >/dev/null 2>&1; then
  echo "ERROR: GitHub CLI is not authenticated. Run: gh auth login"
  exit 1
fi

OWNER="$(gh api user --jq '.login')"
FULL_NAME="$OWNER/$REPO_NAME"

if gh repo view "$FULL_NAME" >/dev/null 2>&1; then
  echo "ERROR: $FULL_NAME already exists. Nothing was pushed."
  echo "Review that repository manually before deciding how to update it."
  exit 1
fi

# Refuse to publish if common secret/configuration files are present.
SECRET_FILES="$(find . -type f \
  ! -path './.git/*' \
  \( -name '.env' -o -name '.env.*' -o -name 'local.properties' \
     -o -name '*.jks' -o -name '*.keystore' -o -name '*.p12' \
     -o -name '*.pfx' -o -name '*.pem' \
     -iname '*token-export*' -o -iname '*credential-backup*' \
     -iname '*vault*.json' \) -print)"
if [[ -n "$SECRET_FILES" ]]; then
  echo "ERROR: Possible secret/configuration files found. Remove or move them before publishing:"
  printf '%s\n' "$SECRET_FILES"
  exit 1
fi

if [[ ! -f settings.gradle.kts || ! -d app/src/main ]]; then
  echo "ERROR: Run this script from the KEYDOCK-ANDROID project root."
  exit 1
fi

if [[ -e .git ]]; then
  echo "ERROR: This folder already has Git metadata. Use a fresh extracted source folder."
  echo "Nothing was staged, committed, or pushed."
  exit 1
fi

if [[ -z "$(git config --global user.name || true)" || -z "$(git config --global user.email || true)" ]]; then
  echo "ERROR: Configure your Git author first:"
  echo "  git config --global user.name 'Your GitHub name'"
  echo "  git config --global user.email 'Your GitHub email'"
  exit 1
fi

printf '\nTarget: https://github.com/%s\n' "$FULL_NAME"
printf 'This will create a NEW PRIVATE repository and push the current source.\n'
read -r -p 'Continue? Type YES: ' CONFIRM
if [[ "$CONFIRM" != "YES" ]]; then
  echo "Cancelled. No files were staged and no GitHub repository was created."
  exit 0
fi

git init -b main
git add -A
git diff --cached --check
git commit -m "Initial KEYDOCK Android source"

gh repo create "$FULL_NAME" --private --source=. --remote=origin --push

echo
echo "Repository created and source pushed: https://github.com/$FULL_NAME"
echo "The GitHub Actions workflow should start automatically on the main branch."
echo "Check runs with: gh run list --repo $FULL_NAME"
