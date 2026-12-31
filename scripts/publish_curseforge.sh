#!/usr/bin/env bash
# Upload one version to CurseForge. Usage: publish_curseforge.sh <version> <jar> <notes file>
# Needs CURSEFORGE_TOKEN (from the API Tokens page of the account) and CURSEFORGE_PROJECT_ID.
set -euo pipefail

version=$1 jar=$2 notes=$3
: "${CURSEFORGE_TOKEN:?is not set}" "${CURSEFORGE_PROJECT_ID:?is not set}"
api=${CURSEFORGE_API:-https://minecraft.curseforge.com/api}
minecraft=$(sed -n 's/^minecraft_version=//p' gradle.properties | tr -d '\r')

case "$version" in
  *-alpha*) channel=alpha ;;
  *-*) channel=beta ;;
  *) channel=release ;;
esac

metadata=$(mktemp)
trap 'rm -f "$metadata"' EXIT
jq -n --arg version "$version" --arg channel "$channel" --arg minecraft "$minecraft" --rawfile notes "$notes" '{
    displayName: "Arrakis: A New Frontier \($version)", changelog: $notes, changelogType: "markdown",
    releaseType: $channel, gameVersionNames: [$minecraft, "NeoForge", "Java 21", "Client", "Server"]
  }' > "$metadata"

# Never retried, or the same file could be uploaded twice.
answer=$(curl --silent --show-error --fail-with-body --retry 0 "$api/projects/$CURSEFORGE_PROJECT_ID/upload-file" \
  -H "X-Api-Token: $CURSEFORGE_TOKEN" \
  -F "metadata=<$metadata;type=application/json" \
  -F "file=@$jar;type=application/java-archive") || { echo "CurseForge refused $version: $answer" >&2; exit 1; }
id=$(jq -er .id <<< "$answer") || { echo "CurseForge gave no file number: $answer" >&2; exit 1; }
echo "Uploaded $version to CurseForge ($channel, file $id)"
