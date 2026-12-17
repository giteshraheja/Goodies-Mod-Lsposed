#!/data/data/com.termux/files/usr/bin/bash
# Downloads the Claude pet's Pokémon sprites + cries (PokeAPI) into app/assets/pet. Not committed: the art is not ours.
cd "$(dirname "$0")/.."
DEX=$(grep -oE '^ +[0-9, ]+,?$' app/src/dev/gitesh/sbmods/pet/Pets.java | tr -c '0-9\n' ' ' | tr ' ' '\n' | grep -E '^[0-9]+$' | sort -un)
BASE=https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon
mkdir -p app/assets/pet/sprites app/assets/pet/cries
for n in $DEX; do
  f=app/assets/pet/sprites/$n.gif
  [ -s "$f" ] || curl -sfL --retry 2 -o "$f" "$BASE/other/showdown/$n.gif" || curl -sfL --retry 2 -o "$f" "$BASE/other/home/$n.png" || { rm -f "$f"; echo "no sprite $n"; }
  c=app/assets/pet/cries/$n.ogg
  [ -s "$c" ] || curl -sfL --retry 2 -o "$c" "https://raw.githubusercontent.com/PokeAPI/cries/main/cries/pokemon/latest/$n.ogg" || { rm -f "$c"; echo "no cry $n"; }
done
exit 0
