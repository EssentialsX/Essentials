#!/bin/bash
# Diff two paper-api jars for a Minecraft update.
# Usage: bash api-diff.sh <old paper-api jar> <new paper-api jar>
# Run with bash. zsh does not word-split the class lists.
set -u
[ $# -eq 2 ] || { echo "usage: $0 <old jar> <new jar>" >&2; exit 2; }
OLD=$1
NEW=$2
W=$(mktemp -d)
trap 'rm -rf "$W"' EXIT
mkdir -p "$W/old" "$W/new"
(cd "$W/old" && unzip -q "$OLD" '*.class')
(cd "$W/new" && unzip -q "$NEW" '*.class')

consts() {
  javap -p "$1" 2>/dev/null | grep 'public static final' | awk '{print $NF}' | tr -d ';' | sort
}
# Member list without modifiers that do not break callers.
members() {
  javap -p "$1" 2>/dev/null | grep -v 'Compiled from' \
    | sed -e 's/ abstract / /' -e 's/ default / /' -e 's/ throws .*;/;/' | sort
}

echo "== Constants added (>) or removed (<)"
CLASSES="org/bukkit/entity/EntityType org/bukkit/Material org/bukkit/enchantments/Enchantment
org/bukkit/potion/PotionEffectType org/bukkit/potion/PotionType org/bukkit/TreeType"
# Every nested entity type: Variant, Type, Archetype, Profession, Color, Gene, Pattern.
NESTED=$(cd "$W/new" && ls org/bukkit/entity | grep '\$' | grep -v '\$[0-9]' | sed -e 's/\.class$//' -e 's|^|org/bukkit/entity/|')
for c in $CLASSES $NESTED; do
  d=$(diff <(consts "$W/old/$c.class") <(consts "$W/new/$c.class") | grep '^[<>]')
  [ -n "$d" ] && printf -- '-- %s\n%s\n' "$c" "$d"
done

(cd "$W/old" && find . -name '*.class' | sed 's|^\./||' | sort > "$W/old.list")
(cd "$W/new" && find . -name '*.class' | sed 's|^\./||' | sort > "$W/new.list")

echo
echo "== Added classes"
comm -13 "$W/old.list" "$W/new.list" | grep -v 'package-info'
echo
echo "== Removed classes"
comm -23 "$W/old.list" "$W/new.list" | grep -v 'package-info'

echo
echo "== Removed or changed members in org.bukkit, com.destroystokyo and io.papermc.paper.event"
comm -12 "$W/old.list" "$W/new.list" | grep -E '^(org/bukkit|com/destroystokyo|io/papermc/paper/event)/' | while read -r c; do
  cmp -s "$W/old/$c" "$W/new/$c" && continue
  d=$(diff <(members "$W/old/$c") <(members "$W/new/$c") | grep '^<' | grep -v ' private ')
  [ -n "$d" ] && printf -- '-- %s\n%s\n' "$c" "$d"
done
true
