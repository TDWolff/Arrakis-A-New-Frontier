#!/usr/bin/env bash
# Upload one version to Modrinth. Usage: publish_modrinth.sh <version> <jar> <notes file>
# Needs MODRINTH_TOKEN (allowed to create versions) and MODRINTH_PROJECT_ID.
set -euo pipefail

version=$1 jar=$2 notes=$3
api=${MODRINTH_API:-https://api.modrinth.com/v2}
minecraft=$(sed -n 's/^minecraft_version=//p' gradle.properties | tr -d '\r')

case "$version" in
  *-alpha*) channel=alpha ;;
  *-*) channel=beta ;;
  *) channel=release ;;
esac

data=$(mktemp)
trap 'rm -f "$data"' EXIT
jq -n --arg project "$MODRINTH_PROJECT_ID" --arg version "$version" --arg channel "$channel" \
  --arg minecraft "$minecraft" --rawfile notes "$notes" '{
    project_id: $project, name: $version, version_number: $version, changelog: $notes,
    version_type: $channel, game_versions: [$minecraft], loaders: ["neoforge"],
    dependencies: [], featured: ($channel == "release"), file_parts: ["jar"], primary_file: "jar"
  }' > "$data"

curl --silent --show-error --fail-with-body --retry 0 "$api/version" \
  -H "Authorization: $MODRINTH_TOKEN" \
  -H "User-Agent: ${GITHUB_REPOSITORY:-arrakis}/$version" \
  -F "data=<$data;type=application/json" \
  -F "jar=@$jar;type=application/java-archive" > /dev/null
echo "Published $version to Modrinth ($channel)"
