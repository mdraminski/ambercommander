#!/usr/bin/env bash
set -euo pipefail
artifact="$1"
run_path="repos/$GITHUB_REPOSITORY/actions/runs/$PACKAGE_RUN_ID"
[[ "$PACKAGE_RUN_ID" =~ ^[0-9]+$ ]]
for attempt in {1..125}; do
    names=$(gh api "$run_path/artifacts?per_page=100" --jq '.artifacts[] | select(.expired | not) | .name')
    if grep -Fqx "$artifact" <<< "$names"; then
        printf 'Ready: %s\n' "$artifact"
        exit 0
    fi
    if [[ $(gh api "$run_path" --jq .status) == completed ]]; then
        sleep 3
        names=$(gh api "$run_path/artifacts?per_page=100" --jq '.artifacts[] | select(.expired | not) | .name')
        grep -Fqx "$artifact" <<< "$names"
        exit
    fi
    sleep 8
done
printf 'Timed out awaiting %s\n' "$artifact" >&2
exit 1
