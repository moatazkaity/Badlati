#!/data/data/com.termux/files/usr/bin/bash
set -e
cd ~/Badlati
DOWNLOADS="$HOME/storage/downloads"
mkdir -p "$DOWNLOADS"
git add -A
if git diff --cached --quiet; then
  git commit --allow-empty -m "Trigger Badlati build"
else
  git commit -m "Update Badlati app"
fi
git push origin main
echo "Waiting for GitHub Actions..."
SHA=$(git rev-parse HEAD)
RUN=""
for i in $(seq 1 30); do
  RUN=$(gh run list --workflow android.yml --branch main --limit 5 --json databaseId,headSha --jq ".[] | select(.headSha == \"$SHA\") | .databaseId" | head -n 1)
  [ -n "$RUN" ] && break
  sleep 5
done
[ -n "$RUN" ] || { echo "Build run not found"; exit 1; }
if ! gh run watch "$RUN" --exit-status; then
  gh run view "$RUN" --log-failed > "$DOWNLOADS/Badlati-error-$RUN.txt" 2>&1 || true
  echo "BUILD FAILED - Error file: $DOWNLOADS/Badlati-error-$RUN.txt"
  exit 1
fi
gh release download --repo moatazkaity/Badlati --pattern app-debug.apk --dir "$DOWNLOADS" --clobber
mv -f "$DOWNLOADS/app-debug.apk" "$DOWNLOADS/Badlati.apk"
echo "SUCCESS: $DOWNLOADS/Badlati.apk"
