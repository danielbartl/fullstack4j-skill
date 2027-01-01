#!/usr/bin/env bash
# Opens an issue for each pinned skill with a newer release, and for each source in
# .github/sources.json with newer commits in the parts we use. With DRY_RUN=1 it only prints.
set -euo pipefail

report() { # subject, title, body
  if [[ -n "${DRY_RUN:-}" ]]; then
    printf '%s\n\n%s\n\n' "$2" "$3"
  elif [[ $(gh issue list --state open --search "in:title \"$1:\"" --json number --jq length) != 0 ]]; then
    echo "$1: an issue is already open"
  else
    gh issue create --title "$2" --body "$3"
  fi
}

while read -r pin; do
  name=$(jq -r .name <<< "$pin")
  repo=$(jq -r '.source.url | sub("^https://github.com/"; "") | sub("\\.git$"; "")' <<< "$pin")
  path=$(jq -r .source.path <<< "$pin")
  ref=$(jq -r .source.ref <<< "$pin")
  latest=$(gh api "repos/$repo/releases/latest" --jq .tag_name)
  if [[ "$latest" == "$ref" ]]; then
    echo "$name: $ref is the latest release"
    continue
  fi
  report "Pinned skill $name" "Pinned skill $name: $latest is out (pinned: $ref)" \
"The marketplace pins \`$name\` to $ref. [$latest](https://github.com/$repo/releases/tag/$latest) is out.

Read its changes to \`$path\`, then move \`ref\` and \`sha\` in \`.claude-plugin/marketplace.json\`, and check that fullstack4j's references still agree with it."
done < <(jq -c '.plugins[] | select((.source | type) == "object")' .claude-plugin/marketplace.json)

while read -r source; do
  name=$(jq -r .name <<< "$source")
  repo=$(jq -r .repo <<< "$source")
  ref=$(jq -r .ref <<< "$source")
  sha=$(jq -r .sha <<< "$source")
  since=$(gh api --paginate "repos/$repo/compare/$sha...$ref?per_page=100" --jq '.commits[].sha')
  touched=$(jq -r '.paths[]' <<< "$source" | while read -r path; do
    gh api "repos/$repo/commits?sha=$ref&path=$path&per_page=100" \
      --jq '.[] | "\(.sha) \(.commit.message | split("\n")[0])"'
  done)
  # the commits after the one we read, each once
  newer=$(awk 'NR == FNR { after[$1]; next } $1 in after && !seen[$1]++' <(echo "$since") <(echo "$touched"))
  if [[ -z "$newer" ]]; then
    echo "$name: nothing new in the parts we use since ${sha:0:7}"
    continue
  fi
  list=$(awk -v repo="$repo" '{ sha=$1; $1=""; printf "- [%s](https://github.com/%s/commit/%s)%s\n", substr(sha,1,7), repo, sha, $0 }' <<< "$newer")
  report "Source $name" "Source $name: changes to look at" \
"This skill adapted parts of [$repo](https://github.com/$repo). These commits changed those parts since ${sha:0:7}, the last one somebody read:

$list

Read the changes, take over in our own words what helps a fullstack4j project, and leave the rest. Then set \`sha\` in \`.github/sources.json\` to the last commit you read, in the same pull request."
done < <(jq -c '.sources[]' .github/sources.json)
