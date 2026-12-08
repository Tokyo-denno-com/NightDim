# 夜の明るさ（NightDim）

Fire TV の画面を、夜の間だけ自動で暗くするアプリです。

画面のいちばん上に半透明の黒い膜を重ねて、テレビ全体を暗くします。iPhone の「ホワイトポイントを下げる」に近い効き方で、白はグレーになりますが、見えなくはなりません。動画の上にも重なります。

## できること

- 夜10時〜朝6時に自動で暗くします（時刻はリモコンで30分ずつ変えられます）
- 暗さは0〜85%の間で5%ずつ変えられます（はじめは30%。変えると6秒だけ試しに暗くなります）
- 暗くするときは4秒かけてゆっくり変わります
- 電源を入れ直しても自動で動きます。Fire TV に止められても15分以内に起き直します

## 確かめた機種

- 2018年の Fire TV Stick 4K（AFTMM）だけです
- まだ試していないこと：Prime Video・U-NEXT などの有料の動画アプリの上で暗くなるか、ほかの Fire TV

## 入れ方

パソコン（Mac か Windows）から ADB でつないで入れます。パソコンと Fire TV は同じ Wi-Fi（同じネットワーク）につないでください。

### 1. Fire TV で ADB デバッグをオンにする

1. 設定 → マイFire TV → 開発者オプション → **ADBデバッグ** をオン
   - 「開発者オプション」が無いときは、設定 → マイFire TV → バージョン情報 で、いちばん上の機種名を7回押すと出てきます
2. 設定 → マイFire TV → バージョン情報 → **ネットワーク** で、Fire TV の IP アドレス（例 `192.168.1.23`）を控えます

### 2. パソコンに adb を入れる

- Mac：`brew install android-platform-tools`
- Windows：Google の [SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) を展開して使います

### 3. 入れる

[Releases](https://github.com/Tokyo-denno-com/NightDim/releases) から `NightDim.apk` をダウンロードして、次を順に打ちます（`192.168.1.23` は控えた IP アドレスに置き換え）。

```bash
adb connect 192.168.1.23:5555
adb install -r NightDim.apk
adb shell appops set dev.nightdim SYSTEM_ALERT_WINDOW allow
adb shell am startservice -n dev.nightdim/.DimService
```

最初の `adb connect` のとき、テレビに「USBデバッグを許可しますか？」と出るので OK を押してください。

Mac では、このリポジトリを置いて `NightDim.apk` を同じフォルダに入れ、`./install.sh 192.168.1.23` でも同じことができます。

入れ終わったら、ADB デバッグはオフに戻しておくと安心です。

## 使い方

Fire TV のアプリ一覧にある「夜の明るさ」を開くと、リモコンで設定を変えられます。

- ↑↓ で行を選び、←→ で値を変えます
- モード：時刻で自動／いつも暗く／オフ
- 戻るボタンで閉じます（設定は残ります）

## 元に戻し方

- いったん止める：「夜の明るさ」を開いて、モードを「オフ」にします
- 消す：設定 → アプリケーション → インストール済みアプリケーションを管理 → 夜の明るさ → アンインストール
  - パソコンからなら `adb uninstall dev.nightdim`

## しくみ

Fire OS（このFire TV は Android 7.1 相当）には「ホワイトポイントを下げる」も「さらに暗くする」もありません。ADB から画面全体の色を変える命令（`service call SurfaceFlinger 1015`）は `Operation not permitted` で弾かれます。そこで、いちばん上に出る窓（`TYPE_SYSTEM_OVERLAY`）を置いて、その黒の濃さで暗くしています。targetSdk 22 にして、重ねる許可（SYSTEM_ALERT_WINDOW）は `appops` で出しています。

## 自分で作る

Gradle は使いません（aapt2 → javac → d8 → zipalign → apksigner）。

```bash
brew install openjdk@17
brew install --cask android-commandlinetools
sdkmanager "build-tools;34.0.0" "platforms;android-28"
./build.sh      # build/NightDim.apk ができます
```

署名の鍵は初回に `~/.config/nightdim/debug.keystore` に作られます。

## adb からの操作

```bash
adb shell am startservice -n dev.nightdim/.DimService --ei level 40          # 暗さ（0〜85%）
adb shell am startservice -n dev.nightdim/.DimService --es mode on           # on / off / auto
adb shell am startservice -n dev.nightdim/.DimService --es start 22:00 --es end 6:00
adb shell am startservice -n dev.nightdim/.DimService --ez preview true      # 6 秒だけ試す
```

## 注意

- Amazon の公式アプリではありません
- 個人が作った試作品です。使って起きたことの責任は負えません

---

NightDim dims a Fire TV screen at night (22:00–6:00 by default) by drawing a translucent black overlay on top of everything, similar to iOS "Reduce White Point". Install with adb: `adb install -r NightDim.apk`, then `adb shell appops set dev.nightdim SYSTEM_ALERT_WINDOW allow` and `adb shell am startservice -n dev.nightdim/.DimService`. Tested only on a 2018 Fire TV Stick 4K. Not affiliated with Amazon.
