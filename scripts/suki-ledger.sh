#!/bin/sh
# Suki: checks that rebuilding the Suki patches on a new release of Akari lost nothing on the way.
# Usage: scripts/suki-ledger.sh [old-suki-branch]   (default suki052)
# Prints four lists; an empty list is good. It never fails the build, it is read by a person.
OLD="${1:-suki052}"
BASE="$(git merge-base HEAD upstream/main)"
RES=app/shared/src/commonMain/composeResources/values

echo "== 1. Suki texts of $OLD that no Kotlin file uses here (fine only for a theme that was dropped)"
keys=$(git show "$OLD":"$RES" 2>/dev/null | grep '^strings_suki_' | while read -r f; do
    git show "$OLD:$RES/$f" | grep -o '<\(string\|plurals\) name="[^"]*"' | sed 's/.*name="//;s/"//'
done | sort -u)
used=$(mktemp)
git grep -ohE 'Res\.(string|plurals)\.[A-Za-z0-9_]+' HEAD -- 'app/*.kt' | sed 's/.*\.//' | sort -u > "$used"
echo "$keys" | comm -23 - "$used" | sed 's/^/   /'
rm -f "$used"

echo "== 2. Suki Kotlin files whose declarations nothing else uses"
git diff --name-only --diff-filter=A "$BASE" HEAD -- '*.kt' | grep -v '/jvmTest/' | while read -r f; do
    names=$(grep -oE '^((internal|public|expect|actual|data|sealed|enum|abstract|open|inline|suspend|value|annotation) )*(fun|class|object|interface|val|var)( <[^>]*>)? +([A-Za-z_][A-Za-z0-9_]*\.)?[A-Za-z_][A-Za-z0-9_]*' "$f" | awk '{print $NF}' | sed 's/.*\.//' | sort -u)
    found=""
    for n in $names; do
        if git grep -qw "$n" HEAD -- 'app/*.kt' 'sync/*.kt' ':!'"$f"; then found=1; break; fi
    done
    [ -z "$found" ] && echo "   $f"
done

echo "== 3. Akari files changed here with no Suki: mark in what was added"
git diff --name-only --diff-filter=M "$BASE" HEAD -- '*.kt' '*.kts' | while read -r f; do
    git diff "$BASE" HEAD -- "$f" | grep -q '^+.*Suki' || echo "   $f"
done

echo "== 4. Changed or new Kotlin files over 400 lines"
git diff --name-only --diff-filter=AM "$BASE" HEAD -- '*.kt' | while read -r f; do
    n=$(wc -l < "$f"); [ "$n" -gt 400 ] && echo "   $n $f"
done
exit 0
