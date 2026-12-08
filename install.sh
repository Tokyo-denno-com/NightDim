#!/bin/bash
# Fire TV に入れて、画面の上に重ねる許可を出し、常駐サービスを起動する
#   使い方: ./install.sh <Fire TV の IP アドレス>   例: ./install.sh 192.168.1.23
#   APK は同じフォルダの NightDim.apk か、自分で作った build/NightDim.apk を使う
set -euo pipefail
cd "$(dirname "$0")"
IP=${1:-${FIRETV:-}}
if [ -z "$IP" ]; then
  echo "使い方: ./install.sh <Fire TV の IP アドレス>" >&2
  echo "IP アドレスは Fire TV の 設定 → マイFire TV → バージョン情報 → ネットワーク で見られます" >&2
  exit 1
fi
case "$IP" in *:*) DEV=$IP ;; *) DEV=$IP:5555 ;; esac
APK=NightDim.apk
[ -f "$APK" ] || APK=build/NightDim.apk
[ -f "$APK" ] || { echo "NightDim.apk が見つかりません" >&2; exit 1; }
adb connect "$DEV"
echo "テレビに「USBデバッグを許可しますか？」が出たら、OK を押してください"
adb -s "$DEV" wait-for-device
adb -s "$DEV" install -r "$APK"
adb -s "$DEV" shell appops set dev.nightdim SYSTEM_ALERT_WINDOW allow
adb -s "$DEV" shell am startservice -n dev.nightdim/.DimService
echo "入れました: $DEV"
