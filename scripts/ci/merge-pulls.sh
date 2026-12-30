#!/usr/bin/env bash
# Merges open pull requests into the checkout for a test build, each given as its number and commit, such as 221:0c1f. Nothing is pushed. It is all in one function, since a merge can change this very file while it runs.
set -euo pipefail

merge_all() {
  local pull number sha
  for pull in "$@"; do
    number="${pull%%:*}"
    sha="${pull#*:}"
    git fetch --quiet --no-tags origin "$sha"
    if ! git -c user.name="Sumizuri nightly" -c user.email="nightly@localhost" merge --quiet --no-edit -m "Test pull request $number" "$sha"; then
      echo "::error::Pull request $number does not merge cleanly into main and the pull requests before it. Update it first."
      git diff --name-only --diff-filter=U
      exit 1
    fi
    echo "Pull request $number is in at ${sha:0:7}"
  done
  # A pull request may move the engine or the sync code to another commit.
  if [ -f .gitmodules ]; then git submodule --quiet update --init; fi
}

merge_all "$@"
exit
