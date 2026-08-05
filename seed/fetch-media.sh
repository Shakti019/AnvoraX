#!/usr/bin/env bash
# Collect real, freely-licensed media for the AnvoraX seed set.
#
# The previous pass wrote 11-byte files containing the word "placeholder":
# download.sample-videos.com refused the requests and the error body was saved
# as if it were an MP4. Nothing here is trusted on the strength of a 200 alone —
# every file is checked for the right magic bytes and a plausible size, and
# anything that fails is deleted rather than left to look like content.
#
#   MP4  bytes 4..7 == "ftyp"
#   JPEG bytes 0..2 == FF D8 FF
#
# Sources: test-videos.co.uk (Blender open movies, CC-BY), picsum.photos
# (Unsplash, free to use), i.pravatar.cc (free avatar set).
set -u

SEED_DIR="$(cd "$(dirname "$0")/.." && pwd)/backend/storage_seed"
VID="$SEED_DIR/videos"; SHORT="$SEED_DIR/shorts"
THUMB="$SEED_DIR/thumbs"; STHUMB="$SEED_DIR/short-thumbs"; AVA="$SEED_DIR/avatars"
mkdir -p "$VID" "$SHORT" "$THUMB" "$STHUMB" "$AVA"

ok=0; bad=0

# Verify magic bytes, then keep or delete.
verify() { # <file> <mp4|jpg> <min-bytes>
  local f=$1 kind=$2 min=$3 size sig
  [ -f "$f" ] || return 1
  size=$(stat -c%s "$f" 2>/dev/null || echo 0)
  if [ "$size" -lt "$min" ]; then rm -f "$f"; return 1; fi
  if [ "$kind" = mp4 ]; then
    sig=$(dd if="$f" bs=1 skip=4 count=4 2>/dev/null)
    [ "$sig" = "ftyp" ] || { rm -f "$f"; return 1; }
  else
    sig=$(head -c 3 "$f" | od -An -tx1 | tr -d ' \n')
    [ "$sig" = "ffd8ff" ] || { rm -f "$f"; return 1; }
  fi
  return 0
}

grab() { # <url> <dest> <mp4|jpg> <min-bytes>
  local url=$1 dest=$2 kind=$3 min=$4
  if [ -f "$dest" ] && verify "$dest" "$kind" "$min"; then ok=$((ok+1)); return; fi
  curl -sL --fail --max-time 180 --retry 2 --retry-delay 2 -o "$dest" "$url" 2>/dev/null
  if verify "$dest" "$kind" "$min"; then
    ok=$((ok+1)); printf '.'
  else
    bad=$((bad+1)); printf 'x'; echo " FAILED $url" >> "$SEED_DIR/fetch-failures.log"
  fi
}

: > "$SEED_DIR/fetch-failures.log"

# Only the 10s cut exists upstream; variety comes from title, resolution and
# bitrate instead. Probed before use — the 20s/30s names 404.
echo "Fetching landscape video clips..."
i=0
for title in "bigbuckbunny:Big_Buck_Bunny" "sintel:Sintel" "jellyfish:Jellyfish"; do
  slug=${title%%:*}; name=${title##*:}
  for res in 720 1080; do
    for sz in 1MB 2MB 5MB; do
      i=$((i+1))
      grab "https://test-videos.co.uk/vids/$slug/mp4/h264/$res/${name}_${res}_10s_${sz}.mp4" \
           "$VID/$(printf 'clip_%02d' $i).mp4" mp4 100000
    done
  done
done
echo

echo "Fetching short-form clips..."
i=0
for title in "bigbuckbunny:Big_Buck_Bunny" "sintel:Sintel" "jellyfish:Jellyfish"; do
  slug=${title%%:*}; name=${title##*:}
  for res in 360 720; do
    for sz in 1MB 2MB; do
      i=$((i+1))
      grab "https://test-videos.co.uk/vids/$slug/mp4/h264/$res/${name}_${res}_10s_${sz}.mp4" \
           "$SHORT/$(printf 'short_%02d' $i).mp4" mp4 100000
    done
  done
done
echo

# Thumbnails carry the aspect ratio of the surface they sit on: 16:9 for the
# video grid, 9:16 for the shorts player. Reusing one square set for both is
# what makes a seeded feed look synthetic.
echo "Fetching thumbnails and avatars..."
for n in $(seq 1 24); do
  grab "https://picsum.photos/seed/anvvid$n/1280/720" "$THUMB/$(printf 'thumb_%02d' $n).jpg" jpg 8000
done
for n in $(seq 1 24); do
  grab "https://picsum.photos/seed/anvshort$n/720/1280" "$STHUMB/$(printf 'sthumb_%02d' $n).jpg" jpg 8000
done
for n in $(seq 1 20); do
  grab "https://i.pravatar.cc/400?img=$n" "$AVA/$(printf 'avatar_%02d' $n).jpg" jpg 3000
done
echo

echo "----------------------------------------"
echo "verified OK : $ok"
echo "failed      : $bad"
[ "$bad" -gt 0 ] && echo "see $SEED_DIR/fetch-failures.log"
for d in "$VID" "$SHORT" "$THUMB" "$STHUMB" "$AVA"; do
  echo "$(basename "$d"): $(ls "$d" 2>/dev/null | wc -l) files"
done
exit 0
