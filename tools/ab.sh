#!/bin/sh
# Interleaved A/B benchmark on emulator-5554: base pair vs candidate pair, N rounds each.
# usage: tools/ab.sh <base_dir_with_app.apk+test.apk> <cand_dir_with_app.apk+test.apk> <out_dir> <rounds>
set -e
cd "$(dirname "$0")/.."
ADB="$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe -s emulator-5554"
i=1
while [ $i -le "$4" ]; do
  for side in base proof; do
    dir=$1; [ $side = proof ] && dir=$2
    $ADB install -r -d -g "$dir/app.apk" >/dev/null && $ADB install -r -d -g "$dir/test.apk" >/dev/null
    printf '%s%s ' $side $i
    python tools/probe.py compare "$3" "$side$i" 2>&1 | tail -1
  done
  i=$((i+1))
done
