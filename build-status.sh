#!/data/data/com.termux/files/usr/bin/bash
cd ~/Badlati
gh run list --workflow android.yml --branch main --limit 5
RUN=$(gh run list --workflow android.yml --branch main --limit 1 --json databaseId --jq '.[0].databaseId')
[ -n "$RUN" ] && gh run watch "$RUN" || echo "No builds found"
