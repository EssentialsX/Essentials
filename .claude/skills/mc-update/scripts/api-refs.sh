#!/bin/bash
# List every Bukkit, Paper and Spigot method and field that compiled EssentialsX classes call.
# Usage: bash api-refs.sh <repo root> <output file>
# Build the tree first with ./gradlew classes.
# Run it on a worktree of the base commit and on the working tree, then diff the two files.
# A line that differs is a call whose descriptor changed with the new API.
set -u
[ $# -eq 2 ] || { echo "usage: $0 <repo root> <output file>" >&2; exit 2; }
OUT=$2
cd "$1" || exit 1
find . -path '*/build/classes/java/main/*' -name '*.class' | sort | while read -r f; do
  javap -v "$f" 2>/dev/null \
    | grep -E '= (Methodref|InterfaceMethodref|Fieldref) ' \
    | sed 's/.*\/\/ *//' \
    | grep -E '^"?\[?L?(org/bukkit|io/papermc|com/destroystokyo|org/spigotmc|net/md_5)' \
    | sed "s|^|${f#./} -> |"
done | sort -u > "$OUT"
wc -l "$OUT"
