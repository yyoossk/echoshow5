# 統合版「エコーショー5＋ミューズ」組み立てメモ

**重要（2026-12-06、ビルド 20261206-0553 以降）: ミューズホームはダッシュボード専用アプリになった。**
ユーザーの指示により、ミューズエコーをミューズホームから画面・音声・ペアリング・設定・コードの全て含めて完全に削除した。
残っているのはダッシュボード（時計・天気・ニュース・音楽・ラジオ・写真）と、ページャー4枠目に新設した曜日ごとの目覚ましだけである。
単体版ミューズエコー（~/workspace/muse-echo-ja）には影響はない。
このメモの 20261202-1254 以前の記述は、ミューズエコーが含まれていた当時の記録として残す。

ビルドタグ: **20261202-1254**（APK 内 BuildConfig.BUILD_TAG と一致。リリースタグは必ずこれに合わせること）
成果物: `~/workspace/muse-echo-show/MuseHome.apk`（20261129-1647 のリリース途中から資産名は MuseHome.apk。旧名 EchoShow5Muse.apk のファイルが残っていても、それは旧版）
- サイズ: 101,920,789 バイト
- SHA-256: `37cc5e035baac2579746640f5a02da729882c0083b03806a4bbe39cf4bfe0fb0`
- versionCode 37 / versionName 0.3.37
- 前版 (20261202-0753): 音声の文字起こしを端末側（SenseVoice）に。サイズ 101,903,185 バイト / SHA-256 `2c6e4bb4e3bb351da6217bad121c4bfb021de419fa5ca2a70eb4dad0a6944772`（versionCode 36 / versionName 0.3.36）
- 前版 (20261202-0634): QR送信カメラ：ダイアログ内で画面を見つけられず起動しなかった真因の修正。サイズ 47,507,249 バイト / SHA-256 `43b02029b04f90477fe113263f6578251c14be899c89abec15356c30a189f9c6`（versionCode 35 / versionName 0.3.35）
- 前版 (20261202-0537): QR送信カメラの全カメラ試行＋回復可能エラーの再試行＋解像度フォールバック＋エラー種別表示。サイズ 47,507,245 バイト / SHA-256 `27c1c2ccf5f508a6b37d80b9734ec08d9513606eace7b0c21b9ff7e956418c0f`（versionCode 34 / versionName 0.3.34）
- 前版 (20261202-0220): マイクは最初からオン＋無音は送信しない＋ダッシュボードのマイクボタン＋QRカメラ背面→前面フォールバック＋カメラ許可を初回に。サイズ 47,507,249 バイト / SHA-256 `d5f7967e52221004f1a8c4c3e1e7d4dc7aab18949db6f11100b8c91fc51e3982`（versionCode 33 / versionName 0.3.33）
- 前版 (20261201-2345): アプリの自動送信を全削除＋ラジオ画面下部の点滅対策。サイズ 47,490,285 バイト / SHA-256 `d7ef79ab915995493a69a4e64c7dcebe3dc32f67f8cea8015e3a2cc5f6694077`（versionCode 32 / versionName 0.3.32）
- 前版 (20261201-2249): ウェイクモデルの初回ダウンロード導線＋埋め込み設定への受け渡し追加＋おやすみ時間の既定オフ＋マイクオフ表示＋聞き取り理由の表示。サイズ 47,621,473 バイト / SHA-256 `44e8064587ec765f7e8ac986190a57191e2352689879193a228b5b4932b0e9bf`（versionCode 31 / versionName 0.3.31）
- 前版 (20261201-1756): ペアリング情報の QR 送信を単体版 1309 から移植。サイズ 47,587,877 バイト / SHA-256 `4f75663fc652bb62b0382497ca007c96453df9e6521320f33a56a0c51d769f78`（versionCode 30 / versionName 0.3.30）
- 前版 (20261201-1428): GitHub 自動更新の有効化＋天気の場所の同期。サイズ 45,363,294 バイト / SHA-256 `d25ebfdad06b3093d76f0904df45e7f5d29541b94f08a9b73608d62e2912915d`（versionCode 29 / versionName 0.3.29）
- 前版 (20261201-0806): 内蔵TTS 完全削除（単体版 0704 の移植）+ ダウンロード表示の2行化。サイズ 45,362,482 バイト / SHA-256 `1783d56cf81939a27f36d4225bf0de133379dfde31d74997b2b0742624236b9d`（versionCode 28 / versionName 0.3.28）
- 前版 (20261201-0613): 単体版 0534（TTS パック v2）と 0604（ボタン開始の自動停止）を移植した版。サイズ 99,791,422 バイト / SHA-256 `5ecdf9932fdad4b072d525c26da8da26983d914e17cf56d03bc4a0ad4e84a1cc`（versionCode 27 / versionName 0.3.27）
- 前版 (20261201-0521): 単体版 0455 の2件（設定の折りたたみ式の節・サービス再起動）を移植した版。サイズ 99,791,418 バイト / SHA-256 `054294c8a45408b288a3641b6de047ddaabf9453447e550e5f914b52673e4f94`（versionCode 26 / versionName 0.3.26）
- 前版 (20261201-0414): 単体版 0352 のペアリング情報書き出し (PairingExport) を移植しただけの版。サイズ 99,791,418 バイト / SHA-256 `8d27b8bc2e49a78ef0630b8fd0a021a8ca272190b0f1793a4c2962250ee749a5`（versionCode 25 / versionName 0.3.25）
- 前版 (20261201-0316): 単体版 0239 の GATT サーバー開始手順の多段化を移植しただけの版。サイズ 99,791,418 バイト / SHA-256 `6eaae95d78d8cacbd2c81b0330e8cad7b8119bdb9c6d68f9e8922e81ace7bee3`（versionCode 24 / versionName 0.3.24）
- 前版 (20261201-0126): 単体版 0112 の起動順序の直し（startInForeground を onCreate 先頭へ）を移植しただけの版。サイズ 99,791,418 バイト / SHA-256 `33f28c0a1ab551f96ff2fc958bee45f626ce454931088fcb4e63250f321a45bf`（versionCode 23 / versionName 0.3.23）
- 前版 (20261201-0034): 単体版 0022 のペアリング修正（GATT 再試行＋Bluetooth 入れ直し、bleOk 再判定）を移植した版。サイズ 99,791,418 バイト / SHA-256 `d34ac105baad869be9b4855035fa1c50ad6dcfdf034d9ff6aecc5639d0dc52c3`（versionCode 22 / versionName 0.3.22）
- 前版 (20261201-0018): 画面の明るさを作り直した版（既定はシステムに従う＋明るさ設定。BrightnessPolicy）。サイズ 99,775,034 バイト / SHA-256 `2fe8b0ae5c0a5c40125e36c0a77a5bfb2089cc1c12af0397f5546688e2023eb7`（versionCode 21 / versionName 0.3.21）
- 前版 (20261130-2312): 単体版 2249 の2件（BLE ペアリング判定・MicInput）を移植した版。サイズ 99,774,494 バイト / SHA-256 `64c044fd99265626a6da3d6b4d932be1cf2ab50bb577651f5051f30623ce3d4a`（versionCode 20 / versionName 0.3.20）
- 前版 (20261130-2222): Echo Show 5 実機向けホットフィックス4件（WebView ズーム・都道府県ピッカー・おやすみ減光の既定オフ・カバー縮小とタップ遅延対策）。サイズ 100,547,393 バイト / SHA-256 `ccf70775c5f6eaceecc3153198bc29cd26628973f8cea415f4213306f44769e8`（versionCode 18 / versionName 0.3.18）
- 前版 (20261130-1631): 単体版 20261130-1239 の3件（マイク波形・合図音修正・天気の県ダイアログ選択）を移植した版
- 前々版 (20261129-1819): サイズ 45,178,598 バイト / SHA-256 `27cd3d7994ca842bcd25db627c7359b7cb396a1cd6b666a272312661be21924b`（versionCode 14 / versionName 0.3.14）
- 前版 (20261129-1722): サイズ 45,128,902 バイト / SHA-256 `86c7ee71688ca6d6b68ebdc461609c0f23b5375da63d0d7e9b51bcdc0fb60b0e`（versionCode 13 / versionName 0.3.13）
- 前版 (20261129-1647): サイズ 45,128,526 バイト / SHA-256 `1bf08c7eb68c1f9f84ced77bfd35dff252064dd76833d0230bb6910ed9df08a4`（versionCode 11 / versionName 0.3.11）
- 前版 (20261129-1636): サイズ 44,641,390 バイト / SHA-256 `e6128c420f1bccdb076875da5632e6c88b9653e36f70745bc2a6334fc985c5fb`（versionCode 10 / versionName 0.3.10）
- 前々版 (20261129-1611): サイズ 44,658,426 バイト / SHA-256 `37086904856c3e56758273180d4e00372f175e998d6cf4158545eb4c47521f83`（versionCode 9 / versionName 0.3.9）
- 前々版 (20261129-1601): サイズ 44,658,426 バイト（改善6件の統合版。単体テストは当時未実施で、版 1611 で 90 件全合格を確認）
- 前々版 (20261129-1503): サイズ 100,374,141 バイト / SHA-256 `e729ea8104ed433fd7e43a5625ae0c035a679ced3c51549d345314448028e166`
- 前々版 (20261129-1438): サイズ 100,372,697 バイト / SHA-256 `ebdf62db708be0127d5301d8e36c2743cf888a862a8fcdfeea45f07f1091fd99`
- 前々版 (20261129-1402): サイズ 100,372,697 バイト / SHA-256 `93e978ce53c7c6a4d4dc1f7f051763307cd23281b099de5faa1425a1607cbe44`
- 前々版 (20261129-1317): サイズ 101,629,640 バイト / SHA-256 `55f0603daedfc484eb4b6db7e4068a0b745b1a7206dfe9f64b358232c9933e81`
- 前々版 (20261129-1304): サイズ 100,312,518 バイト / SHA-256 `6b97845a591f96a3f19fa1fc424d5a3fef3e0b517f2dd182879399ea69cf1cf7`
- package: `com.yyoo.echoshow5muse`（muse-echo-ja 本体・単体ダッシュボード版と共存可能）
- label: 「ミューズホーム」（20261129-1647 で「エコーショー5＋ミューズ」から改名。パッケージは不変）
- minSdk 26 / targetSdk 34 / native-code: arm64-v8a + armeabi-v7a（両対応）
- 署名: デバッグ署名（muse-echo-ja と同じ扱い）
- 元プロジェクト `~/workspace/muse-echo-ja/` と単体版 `~/workspace/echoshow5-app/` は無変更。本ツリーは work/ のコピー。

## 20261202-1254 の変更（SenseVoice の高速化12件＋ダッシュボードの会話まわり3件）

- **背景（ユーザー報告・指示）**: 20261202-0753 の SenseVoice 文字起こしが実機で「処理が重い」。改良案18件からユーザーが 1・3・4・5・6・7・8・9・12・14・15・16 を選択。5 と 6 は競合するため「起動後に読み込んで常駐、メモリ圧迫時と長時間未使用時に解放」で両立。15 と 16 は実質同じスイッチなので設定1つに統合。加えてダッシュボードの会話まわり3件（画面遷移・字幕・再生停止）をユーザー指示で追加。
- **1 無音の切り捨て**: `gadget/VoiceTrim.kt`（純粋）。50ms フレームの RMS（録音ループが録音中に計算済みのものを受け取る＝7 の一部）で発話区間を判定し、前後の無音を切り、0.8 秒超の内部無音は 0.3 秒に圧縮してから認識する。テスト8件。
- **3 スレッド数**: 認識スレッドを固定2から「CPU コア数を 2〜4 に丸めた値」に変更（`SenseVoiceConfig.threadsFor`、テスト2件）。
- **4 ウェイクワード一時停止**: 文字起こしの間は Vosk の聞き取りを止め、終了後に既存の applyWakeWord 経路で再開する。`GadgetState.transcribing` が状態を持つ。
- **5＋6 常駐と解放**: サービス開始直後（モデルがある場合）とモデルダウンロード直後に認識器を先読みして常駐。解放は `GadgetService.onTrimMemory`（RUNNING_CRITICAL 以上）と、10 分間使われなかった場合（既存のウォッチドッグが判定、`SenseVoiceMemory` 純粋・テスト4件）。
- **7 前処理の重ね合わせ**: 録音ループが読み取りバッファごとに RMS を計算し、停止時にまとめて保持する（`VoiceRecorder.lastFrameRms`）。無音解析は録音と同時に終わっている。PCM→float 変換は SenseVoice のオフライン API が完成した波形を要求するためデコード直前に残る（正直に記録）。
- **8 分割デコード**: `gadget/VoiceChunks.kt`（純粋）。15 秒を超える音声は上限付近の最も静かなフレームで分割し、単一の認識器で順番にデコードして結果を連結する。並列インスタンスは 239MB モデルが二重に載るため不採用。テスト5件。
- **9 話し終わりの無音**: `VoiceRecorder.SILENCE_MS` 1100 → 700ms。
- **12 アニメーション停止（統合版のみ）**: 文字起こし中はブリッジ経由のライブ字幕チャンネルがページへ `transcribing` を伝え、ページは body のクラスでイコライザ等のアニメーションを止める。
- **14 低メモリ時の音声フォールバック**: デコード前に ActivityManager の空きメモリが 256MB 未満（または lowMemory）なら認識器を解放して音声送信に切り替える（`SenseVoiceMemory.shouldFallback`）。
- **15＋16 文字起こしのオン/オフ設定**: 「音声の文字起こし」の節にトグル「端末で文字起こしする」（既定オン、キー `transcribe_on_device`）を追加。オフ＝速度優先で常に音声を送る。端末ローカル設定として mic_source と同じ扱い（書き出し対象外＝ EchoBackup.KEEP_LOCAL に追加、Prefs のリセットでは消さない）。ネイティブ SetupPanel と埋め込みミューズ設定（MuseSettingsBridge の `transcribeOnDevice` ＋ページ側トグル）の両方に実装。判定は `VoiceTurnRoute.decide(..., enabled)` に入力（テスト1件追加）。
- **A ダッシュボードから話しても画面が切り替わらない**: IntegratedRoot の自動遷移条件から会話状態（talk/speaking）を外し、ミューズ画面へ移るのはミューズ側の画面状態（聞き取り等）と着信のときだけにした。
- **B ダッシュボードに字幕**: `LiveCaptions`（DashboardScreen.kt）が GadgetState の talk/heard/reply/speaking/transcribing を JSON 化し、IntegratedRoot が変化のたびに `window.__museLive(...)` でページへ push する（3 秒ポーリングではない）。ページはダッシュボードホームに既存の濃いカードと同じ見た目の字幕枠（#capbox）を表示し、聞いた文と返事を出す。初回表示時は `MuseBridge.getLiveCaptions()` で1回だけ現在値を引く。
- **C 話しかけたら再生を止める**: 音声ターンの開始（`GadgetService.startTalking`、全入口共通）で `VoiceGate.pausePlayback()` を呼び、ダッシュボードのフックがページの `pauseAllPlayers()`（音楽プレイヤーとラジオの両方）で一時停止する。自動再開はしない。あわせて `VoiceGate.isOpen()` から「再生中は閉じる」条件を外し、ダッシュボード表示中は再生中でもウェイクワード聞き取りが働くようにした。
- **テスト**: runUnitTestsDirect で **353件全て合格**（従来333件＋新規20件: VoiceTrim 8・VoiceChunks 5・SenseVoiceMemory 4・SenseVoiceConfig 2・VoiceTurnRoute 追加1）。ログ: test-svfix.log。ページのスクリプト2ブロックとも node --check 合格。
- **ビルド・検証**: ビルドタグ 20261202-1254、versionName 0.3.37 / versionCode 37、package com.yyoo.echoshow5muse、label「ミューズホーム」、application-icon → mipmap-anydpi-v26/ic_launcher.xml、minSdk 26 / targetSdk 34、native-code arm64-v8a + armeabi-v7a。タグ文字列は classes5.dex / classes8.dex / classes9.dex に存在。同梱ダッシュボード index.html はソースと md5 一致（a0fc0a040e81fe9c1a8a5c10c26f52b3）。APK: MuseHome.apk 101,920,789 バイト、SHA-256 37cc5e035baac2579746640f5a02da729882c0083b03806a4bbe39cf4bfe0fb0。
- **実機で要確認（未検証）**: 文字起こしの体感速度、ダッシュボードで話しかけても画面が切り替わらないこと、字幕がダッシュボードに出ること、音楽・ラジオ再生中に話しかけると止まること、設定オフで音声送信に戻ること。

## 20261202-0753 の変更（音声の文字起こしを端末側（SenseVoice）に：日本語が英語に化けなくなる）
- **背景（ユーザー報告・指示）**: 話した日本語が Meta のサーバー側の文字起こしで英語に化ける（「天気」が "thank you" になる）。アカウント側に直せる言語設定は存在しないことが実機写真で確定済み。対策として、アプリ側で音声を送る前に端末で文字起こしし、文字として送るようユーザーが指示（「やって」）。
- **方式**: 音声ターンの送信は全て `GadgetService.sendVoiceTurn` に集約されている。SenseVoice モデル（sherpa-onnx の OfflineRecognizer、多言語 2024-07-17 int8、言語 "ja" 固定、逆テキスト正規化 ON）がある場合は、録音 PCM（16kHz モノラル）を待ち状態（WAITING）の間にバックグラウンド（Dispatchers.Default）で文字起こしし、結果を通常のテキストターン（`talk(text, null)`）で送る。音声は送らない。モデルが無い／認識が例外／空の場合は従来どおり音声を送る（`VoiceTurnRoute.decide` が純粋関数として判定し、`VoiceTurnRouteTest` 5件で固定）。何も話していない場合は従来の `VoiceRecorder.shouldSend` ゲートで何も送らない（不変）。
- **ウェイクワードとの関係**: 認識器は Vosk とは完全に別のインスタンスで、モデルも別。ウェイクワードの聞き取り（Vosk）は無変更で、共有状態は無い。認識器はモデルファイルのスタンプ（サイズ＋更新時刻）が変わったら作り直す。
- **sherpa-onnx の復帰**: 内蔵TTS 削除（0806）で外した sherpa-onnx 1.13.8 を、文字起こし専用として復帰させた。依存の経路は当時と同一（`fetchSherpaOnnx` タスクが GitHub リリースから AAR を取得し SHA-256 `633c2432…` を検証、`app/libs/` へ配置）。この環境では Gradle 側の Java ダウンロードが接続リセットされるため、curl で取得し同じ SHA を確認して配置した（タスクはファイルがあれば取得を省略する）。APK は約60MB 増えた（両 ABI のネイティブライブラリ分）。
- **モデルはダウンロード式（APK に入れない）**: `gadget/SenseVoiceModel.kt` が WakeModel と同じ型で保持する。置き場は外部ファイル置き場の `sense-voice/`（model.int8.onnx 239,233,841 バイト＋tokens.txt 315,894 バイト、Hugging Face の csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17 から取得）。ダウンロードは再開対応・進捗（％と残り時間の2行表示）・中止つきで、完了後にサイズと SHA-256（モデル `c71f0ce0…`／tokens `f449eb28…`）を検証する。空き容量の目安として `StorageSpace.SENSE_VOICE_NEEDED_BYTES`（520MB）を追加。
- **ダウンロード導線（両方）**: ネイティブ SetupPanel に「音声の文字起こし」の節を追加（状態・説明・ダウンロード／入れ直し・2行進捗・中止）。加えて埋め込みミューズ設定にも同じ節を追加した（ブリッジに `downloadSenseVoice` / `cancelSenseVoice` アクションと設定 JSON の `senseVoiceModel` / `senseVoiceDownloading` / `senseVoiceProgress` / `senseVoiceDetail` / `senseVoiceMessage` キーを追加し、ウェイクモデルと同じポーリング方式。成功文言は WakeModelDownloadState の引数で差し替え）。ページのスクリプト2ブロックとも node --check 合格、同梱ページは APK と md5 一致。
- **テスト**: `SenseVoiceModelTest`（5件、両ファイルが揃ったときだけ「あり」）と `VoiceTurnRouteTest`（5件）を追加。sherpa の呼び出し自体は Android 側の処理で単体テスト対象外（判定と在席確認の純粋ロジックのみテスト）。
- 検証: `runUnitTestsDirect` **OK (333 tests)**（従来 323 ＋ 10）。aapt2: package com.yyoo.echoshow5muse / versionCode 36 / versionName 0.3.36 / minSdk 26 / targetSdk 34 / native-code arm64-v8a＋armeabi-v7a。dex 内に BUILD_TAG `20261202-0753` を確認。**実機で要確認（未検証）**: モデル（約239MB）のダウンロードが完了すること、ダウンロード後に日本語の音声ターンが文字として届くこと、Echo（32bit）で認識が実用速度で動くこと。

## 20261202-0634 の変更（QR送信カメラ：ダイアログ内で画面を見つけられず起動しなかった真因の修正）
- **真因の確定**: タブレット実機で「QRコードで送る」を開くと「カメラを起動できませんでした」（接尾辞なし）と出た。この文言を出すのはコード中 `QrCameraPreview` の `activity == null` 分岐だけで、`LocalContext.current as? ComponentActivity` が、ダイアログ内の合成ではテーマ付き ContextWrapper を返すため null になっていた。つまりカメラは一度も試されておらず、QR 機能を追加した当初からのバグで、タブレットが初の実機テストだった。
- **修正**: `Context.findActivity()` を追加し、ContextWrapper の baseContext をたどって Activity を探すようにした。チェーン走査は純粋な総称関数 `findInWrapperChain` に切り出し、`QrCameraAttemptTest` に3件追加（開始点自体が一致／ラッパー越しに到達／一致なしで null）。見つけた Activity を ComponentActivity として `bindToLifecycle` と `cameraState.observe` に使う（MainActivity は ComponentActivity）。
- **文言の分離**: それでも画面が見つからない場合は「画面が見つからなかったため、カメラを起動できませんでした」と出し、カメラ自体の失敗とは区別する。
- **監査結果**: アプリ全体で `as? ComponentActivity` / `as? Activity` のキャストはこの1箇所だけだった。受け取りダイアログ（IP 取得・外部ファイル置き場・サービス開始）、送信ダイアログ（許可チェック・送信処理）、SetupPanel の LocalContext 利用はいずれも素の Context で足りる用途で、同じ失敗はしない。
- 検証: `runUnitTestsDirect` **OK (323 tests)**（従来 320 ＋ 3）。同梱ダッシュボードページは無変更（APK と md5 一致を確認）。**実機で要確認（未検証）**: タブレットで「QRコードで送る」のカメラが起動し、読み取りできること。

## 20261202-0537 の変更（QR送信カメラ：全カメラ試行＋回復可能エラーの再試行＋解像度フォールバック＋エラー種別表示）
- **実機診断の確定（タブレットで「QRコードで送る」のカメラが開けない件）**: 0220 を入れた実機で、ダイアログに CameraState 経由の「カメラを開けませんでした」が出た。つまり CameraX はカメラを見つけてバインドできたが、カメラ本体のオープンに失敗し、従来コードはその1台で諦めていた（ユーザーのタブレットにカメラがあることは事実として確定）。
- **全カメラ試行**: バインド処理を `QrCameraBinder` に切り出し、候補（背面→前面、`hasCamera` で確認）を順に試す。バインド成功後のオープン失敗（CameraState のエラー）でも、オブザーバを外して unbind し、次の候補へ進む。バインド自体の例外も同様に次へ進み、全候補が失敗したときだけエラーを出す。
- **回復可能エラーは1回再試行**: CameraState の CAMERA_IN_USE / MAX_CAMERAS_IN_USE / OTHER_RECOVERABLE_ERROR は一時的な可能性があるため、同じカメラを約800ms 後にもう一度だけ試してから次の候補へ進む。
- **解像度フォールバック**: Preview と ImageAnalysis に ResolutionSelector（1280x720 を希望し、合わなければ近いサイズへ寄せる FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER）を付けた。既定のストリーム構成を断るタブレット HAL でも対応サイズで開けるようにする保険（ERROR_STREAM_CONFIG 対策）。
- **エラー種別の表示**: 全候補が失敗した場合、従来の案内文の末尾に最後の CameraState エラーの種類を付けた（例: （エラーの種類： STREAM_CONFIG））。実機でまだ失敗する場合は、その種類で原因が特定できる。候補順は純粋関数 `qrCameraCandidates`、種別名への変換は `cameraErrorKindName`、再試行可否は `isRecoverableCameraError` に切り出し、`QrCameraAttemptTest`（6件）を追加した。
- **無映像ウォッチドッグの整理**: 6秒の無映像判定は「最後のバインド成功からの経過」を見るようにし、候補の切り替え中や再試行の待ち時間には誤発火しない。既にエラーが表示済みの場合は上書きしない（最初の失敗が勝つ）。プロバイダの future が完了しない場合の上限（20秒）も残した。許可まわり（初回バッチ＋ダイアログ側フォールバック、拒否時の文案）は不変。
- 検証: `runUnitTestsDirect` **OK (320 tests)**（従来 314 ＋ QrCameraAttemptTest 6）。aapt2: package com.yyoo.echoshow5muse / versionCode 34 / versionName 0.3.34 / minSdk 26 / targetSdk 34 / native-code arm64-v8a＋armeabi-v7a。dex 内に BUILD_TAG と「エラーの種類」の文言を確認。同梱ページは APK と md5 一致（ページは無変更）。**実機で要確認（未検証）**: タブレットで QR 送信のカメラが開くこと（開けない場合は画面に出るエラーの種類）。

## 20261202-0220 の変更（マイクは最初からオン＋無音は送信しない＋マイクボタン＋QRカメラ修正＋カメラ許可を初回に）
- **マイクの既定（ユーザー仕様 2026-12-02「最初からマイクオンで、ウェイクワードを言わないと反応しないように」）**: `Prefs.wakeWordEnabled` の既定を false → true（`Prefs.WAKE_WORD_ENABLED_DEFAULT` として定数化）、`Prefs.micOff` の既定 false も `Prefs.MIC_OFF_DEFAULT` として明示した。どちらのキーも書くのはユーザーのトグル操作だけなので、触ったことのない既存インストールにも新しい既定がそのまま効く（意図的にオフにした人の保存値は不変）。既定を固定する `MicDefaultsTest`（2件）を追加。おやすみ時間の既定オフ（2345）と統合版の音声ゲート（VoiceGate）は不変。
- **無音は送信しない（ユーザー仕様「何も話してない場合はミューズに送信しないで」）**: 送信可否を純粋関数 `VoiceRecorder.shouldSend(spoke, pcmBytes)`（発話があった＆400ms 以上）に切り出し、`VoiceRecorder.stop()` の判定をそれに統一した。全ての録音経路（ウェイクワード／トークボタン／続きの聞き取り／バージイン／最大時間・最大容量の打ち切り）は `GadgetService.stopTalking` → `recorder.stop()` を通り、無音なら null になって `talk()` に進まないことをコード監査で確認した。`VoiceRecorderTest`（3件）で固定。キーボード入力やユーザーが作ったルーティン／クイックアクションのテキスト送信は録音ではないので対象外（従来どおり）。
- **ダッシュボードのマイクボタン**: ページの `#micbtn` を「聞き取り画面を開く」からマイクのトグルに変更した。配置を右下（ページャーの下に隠れ、`show()` が全画面で消していたため実質押せなかった）から右上（設定ギアと同じ丸ボタン様式、ギアの左隣）へ移し、表示はダッシュ画面のみ。オフ時は減光＋赤い斜線（`#micbtn.off`）。書き込みは `MuseBridge.setMuseSetting("micOff", …)` → `MuseSettingsBridge.setSetting("micOff")` → `GadgetService.setMicOff`（ネイティブと同じ経路で Prefs＋聞き取り再適用）。状態の読み直しは専用の軽量 `MuseBridge.micOff()` を新設（設定 JSON の読みは設定タブ宛ての一回きりメッセージを消費してしまうため使わない）。設定 JSON にも `micOff` を追加した。ページのスクリプト2ブロックとも node --check 合格。jsdom で表示制御・トグル書き込み・ネイティブ側変更の反映を検証（logs/test-micbtn.js、全13項目合格）。
- **ミューズ画面のマイクボタン**: MuseEchoApp のマイク切り替えを右上アイコン列から左上の状態行（StatusTray と MicWaveStrip の隣）へ移動した。トグル先は従来どおり `actions.setMicOff` → `GadgetService.setMicOff` → Prefs.micOff で、待機画面の「マイクはオフです」表示もそのまま連動する。
- **QR送信カメラの修正（タブレットで「QRコードで送る」を押してもカメラが起動しない件）**: PairingQrUi のカメラ選択を背面固定（`DEFAULT_BACK_CAMERA`）から「背面→前面」のフォールバック（`hasCamera` で確認）に変更した。バインド成功でもカメラが開けない失敗は `CameraState` を購読してダイアログに日本語で表示する。映像フレームが6秒来なければ「カメラの映像が来ていません」と表示する（プロバイダの future が完了しない／HAL が固まる場合の無言の黒画面を排除）。許可拒否時の文案を「端末の設定で、このアプリの『カメラ』を許可」に明確化した。診断: 従来コードで無言になり得た経路は (1) 前面しか使えない端末で背面セレクタが解決できない、(2) バインド成功後のオープン失敗は CameraState でしか分からず誰も見ていなかった（黒画面＋「読み取り中…」のまま）、(3) プロバイダ初期化が完了しなければ永久に黒画面、の3つ。許可拒否には文案があったが「アプリの設定」と曖昧だった。
- **カメラ許可を初回起動に（ユーザー指示「カメラの許可はアプリ許可時に。他の全ての許可も」）**: MainActivity の初回許可バッチ（`missingStartupPermissions`、起動のたびに未許可分をまとめて要求）に CAMERA を追加した。従来のバッチは RECORD_AUDIO（全API）、BLUETOOTH_SCAN / ADVERTISE / CONNECT（31+）、POST_NOTIFICATIONS（33+）で、カメラだけが QR ダイアログで遅延要求されていた。QR ダイアログ側の要求はフォールバックとして存置。特殊アクセス（REQUEST_INSTALL_PACKAGES の「不明なアプリのインストール」設定画面誘導、GithubUpdate）は実行時許可ではないので従来どおりバッチ外。BLUETOOTH / BLUETOOTH_ADMIN（〜30）は通常許可でインストール時に付与されるため対象外。
- 検証: `runUnitTestsDirect` **OK (314 tests)**（従来 309 ＋ MicDefaultsTest 2 ＋ VoiceRecorderTest 3）。aapt2: package com.yyoo.echoshow5muse / versionCode 33 / versionName 0.3.33 / minSdk 26 / targetSdk 34 / native-code arm64-v8a＋armeabi-v7a。dex 内に BUILD_TAG `20261202-0220` を確認。同梱ページは APK と md5 一致。**実機で要確認（未検証）**: 初回起動でカメラ許可が他の許可と一緒に出ること、ウェイクワードが既定で効くこと、ダッシュボード／ミューズ画面のマイクボタンの表示と切り替え、タブレットで QR 送信のカメラが起動すること（前面のみの端末含む）、無音の呼びかけで何も送信されないこと。

## 20261201-2345 の変更（アプリの自動送信を全削除＋ラジオ画面下部の点滅対策）
- **自動送信の全削除（ユーザー指示「こういう要らん機能削除しろ。こっちが質問するものや必要なものだけ送るようにしろ」）**: アプリが自分で英語の依頼文を作って裏で Muse に送る仕組み（GadgetService の quietAsk / quietAskImpl / askQuietlyNow と、それを使う全機能）を丸ごと削除した。削除した機能: ブロブの毎晩の日記（writeDiary / diaryNow、DayLife の DayWriting と Diary ストア）、今日のひとこと（fetchDailyThing / thingNow、DailyThing）、予定の自動入力（fillAgenda / refreshAgendaAfter、AGENDA_PROMPT）、朝のブリーフィング（morningBrief / BRIEF_PROMPT / presentBrief、目覚めた直後の自動実行と太陽ボタン）、日曜の週間レポート（BlobLife.runWeekRecap / weekRecapLoop）、友だちの名前・紹介文の生成（FriendLife.namingLoop、FriendsBrain.namePrompt / blobNamePrompt）、友だちの手紙と返事（letterLoop / writeLetter / replyLoop / replyTo、FriendsBrain.letterPrompt / replyPrompt）、文通（penpalLoop / penpalLetterNow）、数日にわたるお話（storyLoop / playChapter / storyContext、storyPrompt / parseStory）、本のおすすめ（addBook、bookPrompt / parseBook）、宝探し（treasureLoop / treasureNow / hideTreasure / guess / finishTreasure、riddlePrompt、部屋の TreasureTapLayer と時計画面の TreasureSign）、星座の命名（stargazing 内の askWithin、constellationPrompt / parseConstellation）、友だちの日記（diaryLoop、friendDiaryPrompt）、Rusty への日曜レター（writeToRusty、letterToRustyPrompt）、クイズの夜（FunLife の trivia 一式、EchoCommands の trivia.start、Shows の TriviaOverlay）、フォーチュンクッキーの裏での仕込み（FunLife.refillFortune — 以後はローカルの壺だけ）、Pixel への世界更新の連絡（FunLife.briefPixel）、「元気？」ボタン（askPuff、FriendsBrain.askPrompt）、ノートPC・時計・スマホからの ask / trivia / letter / reply / penpal / book / treasure / rustyletter の即時トリガー（Chores、EchoCommands の blob.letter コマンド自体も送信が本体なので削除）。postJournalOnce から diary / things / week_recap の3項目を除去（残りは自分のノートPCへの投稿で Muse 送信ではないため存置）。
- **残したもの**: ユーザーが始める会話（ウェイクワード／トークボタン／続きの聞き取り）、ユーザーが作ったルーティン（runRoutines）とクイックアクション、タイマー・アラーム・オフライン命令、agenda.set の受信ハンドラ（HomeCommands、受け取るだけ）、友だちの訪問や衣装などのローカル表示、ユーザーが書いた手紙の配達（letterFromRusty とメールトラック）。保存済みデータファイル（friends.json 等）は消さず、読み書きを止めただけ。FriendsData 等の保存形式データクラスは互換のため不変。
- **UI の整理**: DiaryPage.kt を削除し、ブロブページの日記タブは天気カレンダー単独のタブに変更。時計画面の DailyThingSign / TreasureSign と週間レポートチップ、朝のブリーフィングの太陽ボタンを削除。SetupPanel と埋め込みミューズ設定（ページ側3トグル含む）から morningBrief / diary / dailyThing のトグルを削除。Prefs の該当アクセサも削除（保存済みキー自体は端末に残る。バックアップのキー一覧には互換のため残置）。
- **ラジオ画面下部の点滅対策**: ダッシュボードページのイコライザー（@keyframes eqb）が height をアニメーションしていたのを transform: scaleY のみに変更し、各バーは高さ 27px 固定＋ transform-origin を下端にした（ダッシュボード・ラジオ・音楽の全画面分）。ラジオの再生中カード（画面下端まで届く）から backdrop-filter: blur(4px) を外し、背景の不透明度を .48 → .62 に上げた。毎秒の経過時間（#np-elapsed）と曲名（#np-track）のテキストは、変わったときだけ書き換えるようにした。ページのスクリプト2ブロックとも node --check 合格。Firefox ヘッドレスで修正前後のラジオ画面を撮影し、レイアウトが崩れていないことを確認した（実機での点滅解消は未確認）。
- 検証: `runUnitTestsDirect` **OK (309 tests)**（従来 316 − 削除機能のテスト7件: DayLifeTest の parseThing / diaryPrompt、FunLifeTest の parseTrivia、FriendsTest の parseName / parseBlobName / parseStory / parsePenpal / parseBook / parseConstellation 分）。dex 全体を走査し、削除した依頼文の断片（fortune-cookie、multiple-choice trivia、no reply needed beyond、weekly report、thing of the day、pen pal 等）が **0件** であることを確認。「agenda.set」は受信ハンドラの説明文として1件だけ残る（送信ではない）。「little blob」の1件は存置した blob.friend コマンドの説明文。**実機で要確認（未検証）**: ラジオ再生中の下部点滅が止まること、削除した機能の導線が画面に残っていないこと、友だち訪問などのローカル動作が従来どおりなこと。

## 20261201-2249 の変更（ウェイクモデルの初回ダウンロード導線＋埋め込み設定への受け渡し追加＋おやすみ時間の既定オフ＋マイクオフ表示＋聞き取り理由の表示）
- **ウェイクワードモデルの初回導線（移植漏れの修正）**: 単体版の `WakeModelGate` をそのまま移植し、IntegratedRoot の GithubUpdateGate の隣に配置。ただし表示は初回フェーズ完了後（phase == DONE）のみ — フェーズ0（ペアリング）/フェーズ1（ダッシュボード設定）の間はページ側パネルが前面にあり、重ねない。フェーズ遷移はページのブリッジイベント駆動で、未配置のゲートが塞ぐことはないためデッドロックしない。従来は初回フロー到達範囲のどこにもモデルのダウンロードが無く（埋め込み設定は `wakeModel` の読み取り専用、ネイティブ SetupPanel の行だけが唯一の導線）、ウェイク聞き取りが始まらずマイク波形も出なかった。
- **埋め込みミューズ設定にモデルのダウンロード**: ブリッジに `downloadWakeModel` / `cancelWakeModel` アクションを追加。転送はブリッジ専用スコープで実行し（ブリッジスレッドを塞がない）、状態は純粋ロジック `gadget/WakeModelDownloadState` に保持して設定 JSON（`wakeModelDownloading` / `wakeModelProgress` / `wakeModelDetail` / `wakeModelMessage`）でページがポーリングする。ページのウェイクワード節に状態（あり/なし）・ダウンロードボタン（約48MB）・2行の進捗表示・中止ボタンを追加。成功時はネイティブと同じ `GadgetService.onWakeModelDownloaded()` を呼ぶ。
- **埋め込みミューズ設定にペアリング受け渡し**: 「ペアリング情報の受け渡し」節を追加（状態行＋「ペアリング情報を書き出す」「QRコードで送る」「QRコードでペアリング情報を受け取る」）。ブリッジの `exportPairing` / `qrSendPairing` / `qrReceivePairing` アクションが、ネイティブパネルと同じガード（書き出し・送信はペアリング情報があるときだけ、ネイティブと同じ文言）で `ui/PairingActions` のフラグを立て、IntegratedRoot の `PairingActionHost` が QR ダイアログ（PairingQrUi）と OpenDocumentTree ピッカーをホストする。書き出し本体は従来の `UiActions.exportPairing`（PairingExport）を共用し、結果は `pairingExportMessage`（1回限り）でページへ返す。
- **おやすみ時間の既定をオフに**: `Prefs.quietEnabled` の既定を true → false（`Prefs.QUIET_ENABLED_DEFAULT`）。窓（22:00–7:00）の既定は不変。`quiet_enabled` を書くのはユーザーのトグル操作だけ（ネイティブ/ページとも）で、初回起動やパネル表示で自動保存されることはなく、バックアップ書き出しも保存済みキーしか含まないため、既存インストールでも「触ったことがない」ものは新しい既定でオフになる（意図的にオンにした人の保存値はそのまま）。既定を固定する単体テスト `QuietHoursDefaultTest` を追加。
- **マイクオフ時の待機画面**: MuseEchoApp の案内行が `GadgetState.micOff` を見ていなかったのを修正。接続中は「マイクはオフです」、未接続は従来どおり「接続中…」、チップ表示時とトラブルカードの優先順位は不変。
- **聞き取り状態の画面表示**: `GadgetService.applyWakeWord` の判定（`WakeListenerState.compute` が同じ順序で純粋計算：一時停止→無効→おやすみ時間→マイクオフ→音声ゲート→許可→開始結果。モデル無しは開始エラーとモデル有無で区別）を `GadgetState.wakeListener` フローに公開。ミューズ画面のステータスチップ下に「聞き取り停止中：…」の理由行（聞き取り中は何も出さない）、埋め込み設定のモデル行の近くにも同じ状態行（`wakeListenText` をポーリングで更新）。単体テスト `WakeListenerStateTest`（優先順位と表示文言）追加。
- 検証: `runUnitTestsDirect` **OK (316 tests)**（従来 298 ＋ WakeModelDownloadStateTest 6 ＋ QuietHoursDefaultTest 1 ＋ WakeListenerStateTest 11）。aapt2: package com.yyoo.echoshow5muse / versionCode 31 / versionName 0.3.31 / minSdk 26 / targetSdk 34 / native-code arm64-v8a＋armeabi-v7a。dex 内に BUILD_TAG `20261201-2249` とゲートの題字「ウェイクワードの音声モデル」を確認。ページのスクリプト2ブロックとも node --check 合格、`<select>` 0 個のまま。同梱ページは APK と md5 一致（`5e10535b…`）。**実機で要確認（未検証）**: 初回起動でモデルDLの勧めが出ること、埋め込み設定からのモデルDL・書き出し・QR送受信、おやすみ時間が既定でオフなこと、マイクオフ時の表示、聞き取り停止の理由表示。

## 20261201-1428 の変更（GitHub 自動更新の有効化＋天気の場所の同期）
- **GitHub 自動更新**: 取得先を `yyoossk/echoshow5` / `MuseHome.apk` に変更し、リリース一覧から MuseHome.apk を持つ最新版を選ぶ `GithubReleasePicker` を追加（単体テスト6件）。`GithubUpdateGate` を IntegratedRoot に組み込み、起動時＋6時間ごとに確認する。Prefs キー `github_auto_update`（既定 ON）でオフにでき、ミューズタブ（ブリッジ `autoUpdate`）と SetupPanel の両方にスイッチがある。SetupPanel の更新セクションには「GitHub で今すぐ確認」ボタンも追加（結果をその場に表示）。ハブ経由の更新確認は従来どおり別に残置。詳細は末尾の「自動更新」節。
- **天気の場所の同期**: 正はミューズ側 Prefs。ダッシュボード設定の保存時と初回ウィザード保存時に、ブリッジの weather キーでミューズ側へも書く。ミューズタブで保存したときはダッシュボードのストアにも即時に書く。ページは読み込み時と設定パネルを開くときにブリッジの保存値（`weatherSet` が真のときだけ）を取り込む。値が違うときだけ書くので行き来はしない。ページ側の変更は patch_dashboard.py のステップ11にも記録。jsdom の t24 で双方向を検証。
- 単体テスト 289 件全合格（従来 283＋選択ロジック 6）。jsdom は t21〜t24 全合格、`<select>` は 0 個のまま、両スクリプトとも node --check 合格。

## 20261201-1756 の変更（ペアリング情報のQRコード送信）
単体版 20261201-1309（コミット e3c6a03、BUILD_REPORT §40）の移植。ペアリング情報（identity.json / pairing.json / sdk_token）の端末間移動を、ファイル書き出し＋adb push ではなく、受け取り側が表示するQRコードを送信側がアプリで読み取る形で送れるようにした。
- **受け取り側**: ネイティブ設定パネルのペアリング項目に「QRコードでペアリング情報を受け取る」ボタンを追加。押すとダイアログが開き、開いている間だけ `java.net.ServerSocket` のワンショット HTTP 受け取り（ポート 8933）を動かし、1回限りのランダムトークン入りの URL を QR コードで表示する（ZXing core）。POST で3ファイルを受け取り、検証して `getExternalFilesDir(null)` へ書き込み、`GadgetService` の新規アクション `ACTION_IMPORT_PAIRING` で起動時と同じ取り込み（`importDroppedFiles`）を実行する。identity が実行中と一致すれば `runner.poke()`、異なれば unpair と同じ手順で再起動して新しい identity で立ち上げ直す。手動再起動は不要。
- **送信側**: 「ペアリング情報を書き出す」と同じ `PairingExportRow` 内に「QRコードで送る」ボタンを追加し、書き出しと同じガード（ペアリング情報が無い場合はメッセージのみで開かない）を適用。アプリ内 QR スキャナ（CameraX プレビュー＋ImageAnalysis、ZXing で復号、カメラ許可はその場で要求）で読み取り、3ファイルを base64 JSON にして OkHttp で POST する。
- **移植の内訳**: 新規ファイル5件（gadget/PairingQr.kt・gadget/PairingQrServer.kt・gadget/PairingQrSender.kt・ui/PairingQrUi.kt・テスト gadget/PairingQrTest.kt）は単体版からそのままコピー（バイト一致を確認）。変更5件（gradle/libs.versions.toml・app/build.gradle.kts・app/src/main/AndroidManifest.xml・gadget/GadgetService.kt・ui/SetupPanel.kt）は単体版コミットと同じ差分をハンク単位で適用（CameraX 1.4.2 の依存追加、CAMERA 許可と camera.any フィーチャ追加、GadgetService の取り込みトリガー、SetupPanel のボタン2つとダイアログ呼び出し）。統合版固有要素（MuseSettingsBridge、ダッシュボード連携、BrightnessPolicy、PhoneUpload、1428 の自動更新と天気同期）には一切触れていない。ダッシュボード側のミューズ設定タブにペアリング操作は無いため、ページとブリッジは無変更（QR ダイアログはネイティブパネル専用）。
- **依存取得の環境メモ**: CameraX の POM は Gradle のプロキシ経由 GET が「Connection reset」になる環境症状があるため、単体版と同じく `~/workspace/toolchain/local-maven/`（curl 取得済み）をプロジェクト外の init script（`~/workspace/toolchain/local-maven-init.gradle`）で先頭に追加して解決した。プロジェクトの settings.gradle.kts は変更していない。また単発デーモンの初回結果が空になる症状が出たため、テスト・ビルドとも BUILD_REPORT §9.3 のインプロセス方式（GRADLE_OPTS に gradle.properties と同じ JVM 引数）で実行した。
- 検証: `runUnitTestsDirect` **298 件全て合格**（従来 289 件＋新規 PairingQrTest 9件。ログ: test-port23.log）。APK 検証は上記ヘッダ参照。**実機で要確認（未検証）**: Echo での QR 表示、スマホでの読み取り、同一 Wi-Fi での送信、取り込み後の接続。

## 変更内容

### 内蔵音声の全削除とダウンロード表示の2行化（20261201-0806 で追加）
単体版の2コミット（e35829f: ダウンロード進捗の2行表示、a1438d9: 内蔵 TTS の全削除）を移植した版。内蔵音声（MeloTTS）は v1・v2 両パックとも実機で読みが全く正しくなかったため、ユーザーの指示で機能ごと削除した（単体版と同じ判断）。
- **ダウンロード表示の2行化**: ネイティブ設定のウェイクワードモデル行で、進捗を「ダウンロード中… N%」と DownloadEta の詳細（速さ・残り時間）の2行に分けた（単体版 e35829f の SetupPanel 分のみ。WakeModelGate は統合版に無い）。TTS モデル行は下記の削除で消滅。
- **内蔵 TTS の全削除**（単体版 a1438d9 と同一内容）: `NeuralVoice` / `TtsModel` と内蔵専用ファイル（BuiltinFastMode / ClarityFilter / LoudnessNorm / ReadingDictionary / SynthCache / VoiceSelfTest）とそのテストを削除。app/build.gradle.kts から sherpa-onnx AAR の依存と取得・照合タスクを外し（libs の AAR 実ファイルも削除）、マニフェストの `<queries>` 項目も削除。エンジン選択は自動／システムのみになり、保存済みの「BUILTIN」は AUTO にフォールバックする（TtsRouting）。文分割は `SentenceSplit` として残した。ModelBackup はウェイクワードモデルだけが対象。StorageSpace から TTS 分の見積もりを除去。Prefs から内蔵系キーを削除（旧設定ファイルの読み込みは従来どおり可能）。
- **統合版側の追随**: `ui/MuseSettingsBridge.kt` から内蔵系の読み書き（builtinVoice / builtinModel / ttsRateBuiltin / ttsBuiltinBoost / ttsNormalize / ttsClarity / ttsFastMode / ttsPreload）を外し、ttsEngineOptions は自動／システムのみ、voiceMood は VoiceMood.match(rateSystem, pitch) に追随。同梱ダッシュボードページ（assets/dashboard/index.html）の音声セクションからも内蔵の声・ブースト・正規化・明瞭化・高速・先読み・内蔵の速さの項目を外し、注意書きをシステム音声前提の文言に差し替えた（両スクリプトとも node --check 合格、ページ内の builtin／内蔵の残存は0件）。試し読みボタンは残し、システム経路のみで動く。docs/JA_TTS.md は単体版と同じ削除告知（二言語）に差し替え。
- **保持した統合版固有要素**: ダッシュボードとその設定パネルの構造、MuseSettingsBridge の残りの項目、BrightnessPolicy（0018 設計。GadgetService への単体版パッチは明るさ部分に触れず適用できた）、ペアリング情報の書き出し、PhoneUpload／QR アップロード、記事ビューア、統合版独自の自動更新（update/GithubUpdate.kt 無変更）には一切触れていない。
- 検証: `runUnitTestsDirect` **283 件全て合格**（従来 318 件。削除した内蔵系テストクラス分が減った。ログ: test-port17.log）。`assembleDebug -PbuildTag=20261201-0806` 成功（ログ: build-port17.log）。APK 検証は上記ヘッダ参照。**実機で要確認（未検証）**: Echo で日本語のシステム音声が無い場合に字幕のみになること、ダッシュボード設定の音声セクションの表示と保存、ウェイクワードモデルのダウンロード表示がはみ出さないこと。

### 内蔵音声パック v2 差し替えとボタン開始ターンの自動終了（20261201-0613 で追加）
単体版 20261201-0534（コミット 4b039a8、BUILD_REPORT §36）と 20261201-0604（コミット 21143d5、BUILD_REPORT §37）の2件を移植した版。
- **`gadget/TtsModel.kt`**: 内蔵音声（MeloTTS）のモデルパックを v2 に差し替えた。v1 パックの lexicon はトーン番号が全て 0 でモデルの tone_start=6 と合わず、sherpa-onnx の MeloTTS フロントエンドが日本語を誤読していた（実機で読み上げが化けた）。v2 は qqder/vits-melo-tts-ja 変換版（lexicon 13,700 語・トーン番号 6）。`BuiltinVoice.MELO` の dirName を `melo-ja-v2` に変え（既存端末が旧パックを「あり」と誤認せず新パックを取り直す）、partUrls は単体版リポジトリのプレリリース `tts-melo-ja-v2` の `tts-model-melo-ja-v2.zip.part1..4`（統合版は従来どおり単体版リポジトリから取得し、echoshow5 側には再ホストしない）。zip の SHA-256 は `d72579682214b880d8fe5602ba2ca42c423fc7371a047342ca29db76b7857f13`、サイズは 158,427,654 バイトでピン留め。導入成功後に旧パックのディレクトリ（`melo-ja`）を削除する後片付けを追加（`TtsModel.supersededDirs`、純関数として切り出しテスト付き）。Echo の空き容量で 170MB 級パックが2つ残らないようにするため。更新後は設定から音声モデルの再ダウンロードが必要。なお §「内蔵日本語 TTS」で触れた v1 配布物の記述は当時の記録として残す。
- **`gadget/GadgetService.kt`**: `startTalking` で `recorder.start` に渡す `endOnSilence` を常に true にした。トークボタンで始めた音声入力も、話し終わると自動で止まってそのまま送信される（従来はボタン開始だけ再タップか上限時間まで止まらなかった）。`handsFree` フラグ自体は字幕表示と誤ウェイク集計（stopTalking）に使うため温存し、録音の終了条件だけを切り離した。再タップで即停止・送信する従来動作と、ウェイクワード開始の動作は不変。統合版の GadgetService は明るさ（BrightnessPolicy）等で単体版と差分があるが、startTalking のアンカーは単体版と同一だったため、その1行と KDoc のみを移植した。
- テスト側も単体版に合わせて更新（TtsModelTest: v2 の URL・ハッシュ・サイズのピン留め＋supersededDirs の新規テスト1件、DownloadResumeTest / StorageSpaceTest: パックサイズ前提の更新）。
- 統合版の自動更新、MuseSettingsBridge／ダッシュボード設定、同梱ダッシュボードページ、PhoneUpload、BrightnessPolicy には一切触れていない。
- 検証: `runUnitTestsDirect` **318 件全て合格**（従来 317 件＋新規1件。ログ: test-port22.log）。`assembleDebug -PbuildTag=20261201-0613` 成功（ログ: build-port22.log）。aapt2 badging（package `com.yyoo.echoshow5muse` / label「ミューズホーム」/ versionCode 27 / versionName 0.3.27 / minSdk 26 / targetSdk 34 / native-code arm64-v8a + armeabi-v7a）を確認。dex（classes5/8/9）に BUILD_TAG `20261201-0613`、`tts-melo-ja-v2` の文字列が classes5 にあることを確認。**実機で要確認（未検証）**: Echo での v2 パックのダウンロード・導入と旧パック削除、実際の読み上げ、ボタン開始ターンの自動終了。

### 設定画面の折りたたみ化とサービス再起動（20261201-0521 で追加）
単体版 20261201-0455（コミット 1765d11、BUILD_REPORT §35）の2件を移植した版。実機報告2件への対応: (1) Echo で設定画面を開くのが遅い、(2) 「試しに読み上げる」を押しても「サービスが起動していません」と出るだけで読み上げない。
- **`ui/SetupPanel.kt`**: 設定の節を折りたたみ式に再構成した。節は `Section(id, title, content)` で、見出し行（タイトル＋▸/▾、タップで開閉）は常時構成し、中身は開いた節だけを構成する。最初の節だけが開いた状態で始まる。開閉状態は rememberSaveable（カンマ区切りの節 id リスト）に保持する。目次チップは対象の節を先に開いてからスクロールする（見出し自身のオフセットは onGloballyPositioned で記録され、節を開いても見出しの位置は動かないためジャンプがずれない）。統合版の節・設定は単体版と一部異なるため、移植後のファイルと統合版の従来ファイルで日本語文字列のマルチセットを比較し、項目の欠落・追加が無いことを確認した（増えたのは ▸/▾ のみ）。明るさは統合版の BrightnessPolicy の UI のまま、ペアリング情報の書き出しボタン（0414）もペアリング節の中に残っている。既知の注意点も単体版と同じ: 閉じた節の中の `remember` 状態は畳むと破棄されるが、設定値や入力欄の内容はパネル側に保持されているため消えない。
- **`MainActivity.kt`**: サービス起動を `ensureGadgetService()` の1本に統一し（従来の startGadgetService を改名）、onCreate・権限コールバック・トークン保存に加えて onResume からも呼ぶようにした。システムにサービスを止められても、画面に戻れば起動し直す。`testSpeak` はサービスが居なければ起動し直して「サービスを起動しました。少し待ってもう一度押してください。」を返す（従来は「サービスが起動していません」の行き止まりだった）。GadgetService.onCreate の前面化の順序（0126）には触れていない。
- 統合版の自動更新には一切触れていない（update パッケージ無変更）。ダッシュボード設定ブリッジ、同梱ダッシュボードページ、PhoneUpload も無変更。
- 検証: `runUnitTestsDirect` **317 件全て合格**（従来317件と同数。本変更に新規テストなし。ログ: test-port21.log）。`assembleDebug -PbuildTag=20261201-0521` 成功（ログ: build-port21.log）。APK 検証は上記ヘッダ参照。**実機で要確認（未検証）**: Echo で設定画面が速く開くこと、サービスが止まった状態から試し読みが復活すること。

### ペアリング情報の書き出し（移植用）（20261201-0414 で追加）
単体版 20261201-0352（コミット 89d9323、BUILD_REPORT §34）のペアリング情報書き出しを移植した版。背景は単体版 §34.1 と同じ: Echo Show 5 実機では §33 の多段化も全滅し ROM/スタック側が GATT サーバーの登録を恒常的に拒否することが確定、ユーザーには Linux 機も Raspberry Pi も無いため「Bluetooth が正常な Galaxy でペアリングし、ペアリング情報を Echo へ移植する」方式にした。受け取り側は既存の `GadgetService.importDroppedFiles()`（外部ファイル置き場の同名ファイルを起動時に filesDir へ取り込む）が担う。統合版の外部フォルダは `/sdcard/Android/data/com.yyoo.echoshow5muse/files/`。
- **新規 `gadget/PairingExport.kt`**（単体版からそのままコピー）: ファイル集合の純ロジック `stateFiles(dir)`（Store の定数の順＝ identity.json / pairing.json / sdk_token で、存在するファイルだけを返す）と、ModelBackup と同じ流儀の SAF 書き出し `export(context, treeUri)`。選んだフォルダの直下へ正確なファイル名で書き、同名ファイルがあれば差し替える。ペアリング状態が無い場合は何も書かず、その旨のメッセージを返す。
- **`ui/MuseEchoApp.kt`（UiActions）**: `pairingStateFiles()` と `exportPairing(treeUri)` を追加。
- **`MainActivity.kt`**: 両メソッドの実装（filesDir と PairingExport への委譲）。統合版固有のコード（PhoneUpload 起動など）は保持。
- **`ui/SetupPanel.kt`**: 「ペアリング情報を書き出す」ボタン（共通の `PairingExportRow`）を、ペアリング済みサマリー（画面上部）とペアリング節（2 · Muse アプリとペアリング）の両方に配置。フォルダ選択は SAF（OpenDocumentTree）。書き出す情報が無い場合はピッカーを開かず「まだ書き出すペアリング情報がありません。先にこの端末でペアリングしてください。」と表示。成功時は書き出したファイル名を挙げて確認し、「これらのファイルはペアリングの鍵そのもの」「同じ情報を2台で同時に使わない」注意を amber で併記。
- **新規テスト `PairingExportTest`**（3件、単体版からコピー）: ファイル名が Store の定数と一致すること、存在するファイルだけが固定順で返ること、同名ディレクトリは数えないこと。
- **移植の手順（ユーザー向け）**: (1) Galaxy のミューズホーム（または単体版）で通常どおりペアリングする。(2) 設定画面で「ペアリング情報を書き出す」を押し、フォルダを選ぶ（identity.json / pairing.json / sdk_token が書き出される）。(3) その3ファイルを `adb push identity.json pairing.json sdk_token /sdcard/Android/data/com.yyoo.echoshow5muse/files/` で Echo の統合版アプリ外部フォルダへ置く。(4) Echo でアプリを再起動すると、起動時に取り込まれてペアリング済みになる。(5) 移し終えたら元の端末側のアプリは止めるかデータを消し、同じ identity を2台で同時に使わない。
- 変更は上記ファイルのみ。統合版の明るさ再設計（20261201-0018 の BrightnessPolicy）、同梱ダッシュボードページ、自動更新コードには一切触れていない。
- 検証: `runUnitTestsDirect` **317 件全て合格**（従来314件＋新規 PairingExportTest 3件。ログ: test-port20.log）。`assembleDebug -PbuildTag=20261201-0414` 成功（ログ: build-port20.log）。APK 検証は上記ヘッダ参照。dex（classes5/8/9）に BUILD_TAG `20261201-0414`、新しい文言「ペアリング情報を書き出す」が classes9 にあることを確認（APK のバイト数は前版と同値だが、SHA と dex 内容で新ビルドであることを確認した）。**実機で要確認（未検証）**: Galaxy での書き出し→Echo での取り込み→接続までの一連。

### ペアリング: GATT サーバーを開く手順の多段化（20261201-0316 で追加）
単体版 20261201-0239（コミット 0238f01、BUILD_REPORT §33）の GATT サーバー開始手順の多段化を移植した版。Echo Show 5 実機で `openGattServer` が再試行3回＋Bluetooth 入れ直し後の最終試行まで全て null を返し、ペアリングが始まらない件への対策。ユーザー指示で GitHub / AOSP の GATT サーバー実装を調査した結果を反映している（公開サンプルは全て同じ公開 API で、違いは Google 車載実装のリトライ回数と、隠し API の TRANSPORT_LE オーバーロードだけだった）。
- `ble/BleSetupServer.kt` — 開始手順を3段のカスケードに変更（+112/−41、移植後のファイルは単体版 0238f01 の同ファイルとバイト一致。差分確認で両ツリーの相違がこのカスケード部分だけだったためファイルごとコピー）。第1段階: 公開 `BluetoothManager.openGattServer` を約750ms 間隔で最大20回（Google の Car CompanionDeviceSupport の `GATT_SERVER_RETRY_LIMIT = 20` が手本）。第2段階: 従来の Bluetooth 入れ直し1回（disable → STATE_OFF 上限約10秒 → enable → STATE_ON 同約10秒）の後、公開 API を最大5回。入れ直し自体が失敗したら従来どおり Unsupported で終了。入れ直し後に開けた場合は advertiser を取り直す。第3段階: 隠し API の3引数 `openGattServer(Context, BluetoothGattServerCallback, int)` に `BluetoothDevice.TRANSPORT_LE` を渡す形をリフレクションで最大3回、最後に applicationContext でもう1回。リフレクションの失敗は記録して穏当に終了。全滅時は Unsupported の文言は従来どおり（Bluetooth オフ/オンのヒント＋tools/pair-via-linux.sh の代替案内）。全試行を段階・回数つきで日本語ログに残す。
- 変更はこのファイルのみ。統合版の明るさ再設計（20261201-0018 の BrightnessPolicy）には一切触れていない。
- 検証: `runUnitTestsDirect` **314 件全て合格**（従来 314 件と同数。本変更に新規テストなし。ログ: test-port19.log）。`assembleDebug -PbuildTag=20261201-0316` 成功（ログ: build-port19.log）。APK 検証は上記ヘッダ参照。dex（classes5/8/9）に BUILD_TAG `20261201-0316` あり。**実機で要確認（未検証）**: Echo 実機でどの段階で開けるか（全滅なら ROM 側で確定し、Linux 経由ペアリングが本筋）。

### 起動順序の修正: 前面化を重い初期化より先に（20261201-0126 で追加）
単体版 20261201-0112（コミット 7da2ee3、BUILD_REPORT §32）の起動順序の修正を移植した版。単体版が Echo Show 5 実機で起動直後に繰り返し落ちた件への対策で、統合版の onCreate も同じ構造だったため同内容を適用した。変更はこの1点のみ。
- `gadget/GadgetService.kt` — `onCreate` で `startInForeground()` を `super.onCreate()` と `instance = this` の直後、ErrorLog / Store / identity 等の重い初期化（約120行）より前に呼ぶよう移動（+11行、単体版 7da2ee3 の差分と一致）。末尾の呼び出し箇所は初期化後の通知の再投稿として残し、`onStartCommand` の `!foregroundStarted` 時の再試行も従来どおり。`startForegroundService()` の開始から `startForeground()` までの制限時間（数秒）を、遅い端末（Echo Show 5: MT8163、1 GB RAM）の初回初期化が超えてシステムにプロセスを止められるのを防ぐ。`startInForeground()` は GadgetState の既定値と NotificationManager だけで安全に呼べる。
- 検証: `runUnitTestsDirect` **314 件全て合格**（従来 314 件と同数。本変更に新規テストなし。ログ: test-port18.log）。`assembleDebug -PbuildTag=20261201-0126` 成功（ログ: build-port18.log）。APK 検証は上記ヘッダ参照。dex に BUILD_TAG `20261201-0126` あり。同梱ダッシュボードページは無変更。**実機で要確認（未検証）**: Echo 実機で起動が最後まで通るか（単体版 0112 と同じ確認待ち）。
- ビルド環境メモ: 確立手順どおり（JAVA_HOME=jdk21 / ANDROID_HOME / GRADLE_USER_HOME=/root/.gradle / 展開済み Gradle 直接実行。テスト・assemble とも setsid+nohup で切り離して実行）。versionCode は git コミット数由来のため、コミット後に再ビルドして 23 / 0.3.23 とした。

### ペアリング堅牢化: GATT 再試行＋Bluetooth 入れ直し（20261201-0034 で追加）
単体版 20261201-0022（コミット 20ff649、BUILD_REPORT §31.1）のペアリング分だけを移植した版。Echo Show 5 実機で `BleSetupServer.start()` の `openGattServer` が null を返し「GATT サーバーを開けませんでした」で止まる件への対策。
- `ble/BleSetupServer.kt` — `openGattServer` を約600ms 間隔で最大3回再試行（各試行を日本語ログ）。それでも開けなければ Bluetooth を1回入れ直し（disable → STATE_OFF をポーリング上限約10秒 → enable → STATE_ON 同約10秒）て最終試行し、入れ直し後は advertiser を取り直す。入れ直しは start() の中（利用者が始めたペアリング試行）だけ、アダプターが開始時点でオンだった場合だけ実行。全ての失敗は Unsupported に落ち、文言に Bluetooth のオフ/オンのヒントと tools/pair-via-linux.sh の代替案内を追加。本物の能力チェックは従来どおり。移植後のファイルは単体版 20ff649 の同ファイルとバイト一致。
- `gadget/GadgetService.kt` — `startPairing()` が新しい BleSetupServer を作る前に `stopPairing(null)` を呼ぶ1ハンクのみ（同ファイル内の明るさ再設計には一切触れていない）。
- `ui/SetupPanel.kt` — `bleOk` を `remember { }` で保持せず再コンポーズごとに `actions.blePairingSupported()` を呼び直す変更のみ。
- **明るさの設計は単体版と意図的に異なる**: 単体版 0022 の明るさ変更（BrightnessMode.kt 等、BUILD_REPORT §31.2）は移植していない。統合版は 20261201-0018 の BrightnessPolicy 版（`Prefs.brightnessMode` / `gadget/BrightnessPolicy.kt`）のまま据え置きで、本ビルドでも一切変更していない。
- 検証: `runUnitTestsDirect` **314 件全て合格**（従来 314 件と同数。ペアリング分に新規テストなし。ログ: test-port17.log）。`assembleDebug -PbuildTag=20261201-0034` 成功（ログ: build-port17.log）。APK 検証は上記ヘッダ参照。dex（classes5/8/9）に BUILD_TAG `20261201-0034` と新しい Unsupported 文言（pair-via-linux）・入れ直しログ文言あり。同梱ダッシュボードページはソースと md5 一致（無変更）。**実機で要確認（未検証）**: Echo 実機で再試行／Bluetooth 入れ直しによりペアリングが開始できるか、入れ直し待機（最悪約20秒）の体感。
- ビルド環境メモ: 確立手順どおり（JAVA_HOME=jdk21 / ANDROID_HOME / GRADLE_USER_HOME=/root/.gradle / 展開済み Gradle 直接実行）。初回のテスト実行が SIGTERM で死んだため、テスト・assemble とも setsid+nohup で切り離して個別に実行し完走した。

### 画面の明るさは既定でシステムに従う＋明るさ設定を追加（20261201-0018 で追加）
Echo 実機で「画面が暗い」が 2222（おやすみ減光の既定オフ）の後も残った件。原因は、アプリ側のウィンドウ明るさ上書きが2つ残っていたこと。(1) `MainActivity.dimDuringQuietHours` の `quiet && calm -> 0.05f` — おやすみ時間帯（既定 22:00–7:00）は calm な間ずっとウィンドウを5%に固定していた（quiet_dim 設定とは無関係）。(2) 既定オンのアプリ独自の自動調整（`Prefs.autoBrightness`）が光センサーの lux からウィンドウを駆動し、Echo の LineageOS ではセンサーがほぼ0を読むため下限6%近辺に張り付いていた。どちらもシステムの明るさの上に被るウィンドウ上書きなので、システム側を上げても暗かった。
- **既定はシステムの明るさ**: 新規 `gadget/BrightnessPolicy.kt`（純関数）がモード解決を担い、`MainActivity.applyBrightness` はその `windowTarget` に委譲する。`Prefs.brightnessMode`（"system" 既定 / "auto" / "manual"）を新設し、system ではウィンドウ目標は常に BRIGHTNESS_OVERRIDE_NONE（上書きなし）で、端末の明るさ（自動調整があればそれ）に従う。
- **場面の上書きは全モードで維持**: asleep（消灯 / 0.02）・常夜灯・`GadgetState.dim`（おやすみの減光など意図した暗さ）は scene override として従来どおり最優先。`quiet && calm` の5%減光だけは system モードで無効化した（auto / manual では従来どおり）。なお dimDuringQuietHours の起床待ち combine に GadgetState.asleep を追加（6フローは配列形 combine を使用）。
- **モード適用時のシステム設定**: `MainActivity.applyBrightnessModeSideEffects` がモード（manual はレベルも）ごとに1回だけ適用する。system かつ WRITE_SETTINGS 可かつ光センサーありなら Settings.System の SCREEN_BRIGHTNESS_MODE を AUTO に戻す（旧おやすみ減光が MANUAL＋低輝度で残した端末の修復を兼ねる）。manual かつ書き込み可なら SCREEN_BRIGHTNESS_MODE_MANUAL＋スライダー値をシステムへ書き、ウィンドウは上書きしない。書き込み不可ならウィンドウ上書きにフォールバックする。auto は従来のウィンドウ側センサー駆動のまま。
- **設定 UI は3か所とも同じ3モード＋スライダー**: ネイティブ SetupPanel の「明るさ自動調整」トグルを「画面の明るさ」（ChoiceRow の3択＋手動時のみ Slider 0.05–1.0 と％表示）に置換。スワイプダウンの QuickPanel も自動スイッチをやめ、3モードのチップ＋スライダー（ドラッグ＝手動）に変更。ダッシュボードのミューズタブ（muse_settings_tab.js が源、同梱ページへ同一内容を継ぎ足し）もトグルを廃し、画面の明るさグループ（mChoices のピル3択、選択中は .sel の緑 #2e7d68＋手動時のみ range スライダー 5–100% と％表示）を追加。ブリッジ（MuseSettingsBridge）は brightnessMode / brightnessModes / brightnessLevel（％）を get/set。ページ内の `<select>` は引き続き0件。
- **Prefs の整合**: brightnessMode の setter と従来の autoBrightness / manualBrightness の setter が相互に同期する（レベルを書く＝manual、自動オン＝auto、自動オフ＝レベルがあれば manual・無ければ system）。MainActivity の brightnessLevel() は manual モードのときだけ値を返し、cycleBrightness はレベル書き込みだけで mode が manual になる。バックアップ書き出し（Chores）／読み込み（GadgetService.applyChanges、brightness_mode は最後に適用して明示値を優先）と RESET_KEYS にも brightness_mode を追加。音声命令の明るさ（EchoCommands / GadgetService.setBrightnessPercent）は利用者が明示する操作なので無変更。
- 検証: `runUnitTestsDirect` **314 件全て合格**（従来308件＋新規 BrightnessPolicyTest 6件）。jsdom: t21（県ピッカー20項目）・t22（カバー等15項目）・新規 t23（明るさグループ15項目: 3択の描画と既定選択、手動でスライダー表示、input で％追随、change で brightnessLevel 書き込み）全合格。同梱ページの `<script>` 2ブロックとも node --check 合格、`<select>` 0件、同梱ページ内のタブ JS は muse_settings_tab.js とバイト一致。APK 検証は下記ヘッダ参照。**実機で要確認（未検証）**: system モードで Echo の画面がシステムの明るさ（自動調整含む）どおりになること、光センサー判定と SCREEN_BRIGHTNESS_MODE=AUTO の書き込みが LineageOS 18.1 で通ること、手動スライダーのシステム書き込み／ウィンドウフォールバックの効き。

### Echo Show 5 実機向けホットフィックス4件（20261130-2222 で追加）
Echo Show 5 第1世代（LineageOS 18.1、古い WebView）での実機報告を受けた4件。Galaxy 実機では問題が出ていなかったもの。
- **画面が拡大されて左右が見切れる**: `ui/DashboardScreen.kt` の WebView 設定で `loadWithOverviewMode` / `useWideViewPort` を false にした。ページは 960×480 ステージを自前 fit() で拡縮するので、WebView 側の概観ズームが重なると二重に拡大されて見切れた（記事ビューア側の設定は従来どおり）。あわせて同梱ページの meta viewport に `maximum-scale=1,user-scalable=no` を追加し、fit() を load / orientationchange / visualViewport resize でも呼び直すよう堅牢化した（単体版の元ページと同一の2点）。
- **天気の都道府県セレクトが使えない**: 古い WebView ではネイティブ `<select>` のドロップダウンが開けないため、3か所すべて（設定ホームタブ #in-pref、ミューズ設定タブの weatherPref、初回ウィザード #wz-pref）をページ内リストピッカーに置き換えた。コントロールは入力欄と同じ見た目のボタン（class=prefpick、選択中は data-pref-idx に保持）で、タップすると #daypop 系カードのオーバーレイ（#prefpop、「とじる」テキストピル付き）に47都道府県のリストが出る。保存フロー（ダッシュボード保存→座標＋store.pref、ミューズ保存／コミット→ MuseBridge.setMuseSetting("weather", …)、ウィザード保存→座標＋store.pref）は従来どおり。ミューズタブ側は `tools-integration/muse_settings_tab.js`（mPrefPick）にも同じ変更を適用。ページ内の `<select>` は 0 件になった。
- **おやすみ時間に画面が暗い（既定で減光が効いていた）**: `Prefs.quietDim` の既定を true → false に変更（GadgetService.kt の `quiet_dim` 既定値のみ。トグル・減光率15%・保存値の仕組みは不変）。既定が載るのはこの1か所だけで、MuseSettingsBridge と SetupPanel とページのミューズタブは全て同じ Prefs を読む。**すでに減光されている端末への効果**: reconcileQuietDim は「quiet かつ quietDim 有効」でなければ else 枝で `quietDimSaved` をシステムの明るさへ戻してクリアするので、本版を入れた後の最初の watchdog ティックで元の明るさに復帰する（減光が起きた端末は WRITE_SETTINGS 許可済みなので復帰も通る）。
- **タップの反応とカバーの読み込みが重い**: ページ CSS に `touch-action:manipulation`（body とボタン・入力系）を追加し、古い WebView のタップ遅延を回避。カバー画像は抽出直後に最大辺384pxへ縮小（JPEG 品質0.85、downscaleCover/coverTargetSize）してから保存・表示するよう統一し（extractCover の出口で一括適用。端末内ライブラリ・スマホ曲の covers 保存・復元時の再抽出の全経路）、旧版がフルサイズで保存したカバーは復元時に一度だけ縮小して保存し直す（tracks / covers 両ストア）。一覧のサムネイル img には loading="lazy" / decoding="async" を付けた。
- パイプライン整合: ピッカーと上記ページ側変更はベースページ（単体版の元ページ）側の住人として `tools-integration/patch_dashboard_first_run.py` の冒頭ノートに記録（ミューズタブ分のみ muse_settings_tab.js が源）。**注意: 単体版の元ページ（echo-show5-frontend）は本作業では未編集** — 再生成すると元ページ側のネイティブ select 等が戻るため、元ページへ同じピッカー＋カバー＋touch-action の反映が別途必要（親エージェント担当）。
- 検証: `runUnitTestsDirect` **298 件全て合格**（OK (298 tests)）、`assembleDebug -PbuildTag=20261130-2222` 成功、aapt2 badging（label「ミューズホーム」/ package `com.yyoo.echoshow5muse` / application-icon → mipmap-anydpi-v26/ic_launcher.xml / minSdk 26 / targetSdk 34 / native-code arm64-v8a + armeabi-v7a / versionCode 18 / versionName 0.3.18）を確認。dex 内に BUILD_TAG `20261130-2222` あり。APK 同梱ページはソースと md5 一致し、`<select>` 0 件・`maximum-scale=1`・visualViewport の fit 行・prefpick・downscaleCover・touch-action を含む。`<script>` 2ブロックとも node --check 合格。jsdom 検証: t21（ピッカー20項目: 3か所とも 開く→選ぶ→保存で正しい座標が入る、ミューズは commit 経路も）全合格、t22（coverTargetSize の計算・touch-action・lazy/async 等15項目）全合格。jsdom では Image/canvas が使えないため、実際の縮小デコードそのものは未検証（サイズ決定の純関数とフォールバック経路のみ検証）。実機での見え方・明るさ復帰は未検証。
- ビルド環境メモ: 確立手順どおり（JAVA_HOME=jdk21 / ANDROID_HOME / GRADLE_USER_HOME=/root/.gradle / 展開済み Gradle 直接実行）。途中で Gradle 実行が SIGTERM で1回死んだため、テストと assemble を個別にバックグラウンド実行し直して完走した。ログは test-20261130-final2.log / build-20261130-final3.log。

### 単体版の修正2件の移植（20261130-2312 で追加）
単体版（muse-echo-ja タグ 20261130-2249、コミット 668acc5 / 9933337、BUILD_REPORT §30）の2件を統合版へ移植した。手法は従来どおりファイル単位の移植で、VoiceRecorder.kt / WakeWord.kt は単体版 78bd15c 時点で統合版と完全一致していたため、修正後ファイルをそのまま差し替えた。GadgetService.kt は単体版パッチをそのまま適用（オフセットのみ）し、統合版の VoiceGate 条件（applyWakeWord の `!VoiceGate.isOpen()`）と 2222 の quiet_dim 既定 false は保持した。DashboardScreen・同梱ダッシュボードページ・パッチ用ツール類は無変更。
- **ペアリングで Bluetooth LE が使えないと誤表示される**: `MainActivity.blePairingSupported()` が `FEATURE_BLUETOOTH_LE` フラグだけで判定していた。Echo の LineageOS はこのフラグを宣言していないが、アダプター自体は LE 対応のため誤判定になっていた。フラグ **または** BluetoothManager のアダプター存在で可否を返すよう変更（統合版固有の PhoneUpload 起動などの周辺コードは保持）。実際に動くかは BleSetupServer の開始結果が本当の理由（オフ・発信不可など）で判断する従来仕様のまま（BleSetupServer は無変更）。
- **マイクが音を拾わない**: `gadget/MicInput.kt` を新規移植。音源の試行順は音声認識（VOICE_RECOGNITION）→ マイク（MIC）→ 既定（DEFAULT）で、初期化できない音源は飛ばす。開けても完全なデジタルゼロしか来ない音源は DeadInputDetector（開いた直後は約3秒、それ以降は約5秒の無音継続で判定。静かなだけの入力では切り替わらない）が検出して次の音源へ自動で切り替える。実際に音が来た音源は `Prefs.micSource`（キー `mic_source`、RESET_KEYS に追加、端末固有のため書き出し／読み込みからは除外）に覚え、次回は最初に試す。WakeWord.listen と VoiceRecorder.start の両方に配線し、GadgetService から preferredSource / onWorkingSource を渡す。使用中の音源と切り替えはアプリの記録（ログ）に日本語で残る。
- 検証: `runUnitTestsDirect` **308 件全て合格**（従来298件＋新規 MicInputTest 10件。単体版 2249 と同じ追加分）。ログ: test-port16.log。`assembleDebug -PbuildTag=20261130-2312` 成功（ログ: build-port16.log）。APK: MuseHome.apk 99,774,494 バイト、SHA-256 `64c044fd99265626a6da3d6b4d932be1cf2ab50bb577651f5051f30623ce3d4a`、versionCode 20 / versionName 0.3.20、package `com.yyoo.echoshow5muse`、label「ミューズホーム」、application-icon → mipmap-anydpi-v26/ic_launcher.xml、minSdk 26 / targetSdk 34、native-code arm64-v8a + armeabi-v7a。BUILD_TAG `20261130-2312` と MicInput / `mic_source` が dex（classes5/8/9）に存在。同梱ダッシュボードページはソースと md5 一致（無変更）。
- ビルド環境メモ: 単発デーモンのフォークが「The first result from the daemon was empty」で3回続けて失敗したため、単体版 BUILD_REPORT §9.3 の確立手順（GRADLE_OPTS に gradle.properties と同じ JVM 引数を指定し、クライアント JVM 内で実行）に切り替えて完走した。
- 実機で要確認（未検証）: Echo 実機でペアリングが開始できること、どの音源（MIC か DEFAULT か）が実際に生きていてウェイクワードが反応すること。

### 単体版の改善11件を移植（20261129-1819 で追加）
単体版 muse-echo-ja のタグ 20261129-1706（第2弾6件）と 20261129-1739（第3弾6件）から、計11件を統合版にも適用した（第2弾の6件目「更新を確認」ボタンだけは対象外。下記参照）。
- **第2弾-1 ウェイクワード用モデルの自動ダウンロード**: `gadget/WakeModel.kt` をそのまま移植し、ネイティブ SetupPanel のウェイクワード欄に「モデル：あり／なし」表示とダウンロードボタンを持たせた。単体版の初回起動ダイアログ（WakeModelGate）は**入れていない**（統合版には独自の初回フローがあり、競合するダイアログを増やさないため）。`Prefs.wakeModelOffered`（ゲート専用）も入れていない。MainActivity の UiActions に downloadWakeModel / ttsVoices / applyTtsVoice / exportBackup / importBackupFile を追加し、wakeModelPresent はサービス未起動時に WakeModel.present へフォールバックする。
- **第2弾-2 読み上げの声の選択**: `Prefs.ttsVoice` + `Speaker.setVoice`（失敗時は従来の自動選択）。ネイティブ SetupPanel の動作欄に声の選択肢を追加。
- **第2弾-3 オフライン日本語の端末命令**: `OfflineAssistant.Device`（ページ移動・音量・明るさ）を GadgetService が実装し、`GadgetState.pageRequest` をミューズ画面の IdlePages ページャーが消費する（単体版と同一配線）。ページ ID はミューズ画面内ページャーの HomePage ID（0 時計 / 1 予定 / 3 天気予報 / 8 ブロブ / 9 ご近所）で、ダッシュボード側のページ（音楽・ラジオ）は単体版の命令語彙にも無いため対象外。ミューズ画面が前面でない間はリクエストが GadgetState に保持され、会話でミューズ画面が前面に出たときに消費される。
- **第2弾-4 設定・ペアリングのファイル書き出し／読み込み**: SetupPanel のバックアップ欄に SAF（CreateDocument / OpenDocument）の2ボタンを追加。ペイロードはハブバックアップと同一（EchoBackup.collect / apply）、読み込み後はハブ復元と同じ再起動シーケンス。
- **第2弾-5 設定の目次**: SetupPanel の全23セクションを Sec 化し、カラム先頭にチップの目次（タップで animateScrollTo）を追加。
- **第3弾-1 読み上げの速さ**: `Prefs.ttsRate` + `Speaker.setSpeechRate`（発話のたびに適用）。SetupPanel の動作欄に 0.75 / 1.0 / 1.25 / 1.5 倍の選択肢。
- **第3弾-2 字幕の大きさ**: `Prefs.captionSize`（小 0.85 / 中 1.0 / 大 1.3）+ `GadgetState.captionScale`。Captions と CaptionButton の文字サイズに反映。サービス起動時に Prefs から読み込む。
- **第3弾-3 おやすみ時間の週末別ウィンドウ**: `Prefs.quietStartWeekend / quietEndWeekend`（空欄は平日にフォールバック、フィールド単位）+ `QuietHours.isQuietAt`（純関数、テスト2件追加）。SetupPanel のおやすみ時間欄に週末の開始／終了欄を追加し、保存時に平日分と一緒に検証・保存する。
- **第3弾-4 おやすみ時間中の画面減光**: `Prefs.quietDim`（既定オン）/ `quietDimSaved` + `GadgetService.reconcileQuietDim`（watchdog のたびに調整。入るとき現在の明るさを保存して約15%へ、出るとき復帰。WRITE_SETTINGS が無い場合は静かにスキップし、1回だけログ）。SetupPanel にトグル追加。
- **第3弾-5 モデルの入れ直しボタン**: ウェイクワード欄のボタンはモデルが「あり」でも表示され、「モデルを入れ直す」として強制再ダウンロードできる（WakeModel.download は常に新規インストールするため同一経路）。
- **第3弾-6 ログを消すボタン**: `GadgetState.clearLog` + SetupPanel のログ欄見出しに「ログを消す」ボタン。
- **対象外（第2弾-6）**: 単体版の「更新を確認」ボタンと `GithubUpdate.checkDetailed` は**移植していない**。ミューズホームには独自の自動更新があるため、update パッケージには一切触れていない（GithubUpdate.kt は無変更）。
- **ダッシュボード設定タブ（MuseSettingsBridge）への追随**: 新しい設定は既存パターンどおりブリッジでも読み書きできるようにした — get: `ttsVoice` / `ttsVoices`（先頭に「自動」）/ `ttsRate` / `captionSize` / `quietStartWeekend` / `quietEndWeekend` / `quietDim`。set: `ttsVoice`（保存＋その場で声を適用）/ `ttsRate` / `captionSize`（保存＋ GadgetState へ即反映）/ `quietDim`、`quietTimes` の JSON に任意フィールド `startWeekend` / `endWeekend` を追加（キーが無い場合は週末分を書き換えない）。ページ側（tools-integration/muse_settings_tab.js と同梱 index.html の両方へ同じ編集を適用）にも、音声セクションに声と速さの選択肢、動作セクションに字幕の大きさ、おやすみ時間に週末欄と減光トグルを追加した。モデルのダウンロード／入れ直し、ファイル書き出し／読み込み、目次、ログ消去はネイティブ SetupPanel 側の UI で、ブリッジには載せていない（ブリッジの wakeModel は従来どおり有無の表示のみ）。
- 検証: `runUnitTestsDirect` **94 件全て合格**（従来90件＋オフライン端末命令2件＋週末ウィンドウ2件）、`assembleDebug -PbuildTag=20261129-1819` 成功、aapt2 badging（label「ミューズホーム」/ package `com.yyoo.echoshow5muse` / application-icon → mipmap-anydpi-v26/ic_launcher.xml / minSdk 26 / targetSdk 34 / native-code arm64-v8a + armeabi-v7a / versionCode 14 / versionName 0.3.14）を確認。dex 内に BUILD_TAG `20261129-1819` と WakeModel・新 UI 文言（「モデルを入れ直す」「ログを消す」等）あり。APK 内 lib は各 ABI とも libvosk.so・libjnidispatch.so・libandroidx.graphics.path.so のみで sherpa/onnx は 0 件。同梱ページはソースと md5 一致し、`<script>` 2ブロックとも node --check 合格。天気の都道府県セレクト（1722）は無変更。実機での見え方・動作は未検証。
- ビルド環境メモ: 本ビルドも確立手順どおり `JAVA_HOME=~/workspace/toolchain/android/jdk21`、`ANDROID_HOME=~/workspace/toolchain/android/sdk`、`GRADLE_USER_HOME=/root/.gradle`、GRADLE_OPTS をプロジェクトの jvmargs に一致させ、展開済み Gradle を直接実行した。ログは test-port11.log / build-port11.log。

### 天気の場所は都道府県から選択＋設定の聞き取りタブ削除＋天気ブロックを少し下げた（20261129-1722 で追加）
ユーザー指示（2026-11-29）による3件の変更。いずれも同梱ページ（`assets/dashboard/index.html`）側の変更で、変更本体はコミット 38e0755 に入っている（本ビルドはその上にタグを打っただけ）。
- **天気の場所は都道府県セレクトに**: ダッシュボード設定（ホームタブ）と埋め込みミューズ設定タブの両方で、緯度・経度のテキスト入力を廃止し、都道府県を選ぶセレクトにした。選んだ都道府県の県庁所在地の座標が自動で保存される（初回ウィザードと同じ PREFS 表を再利用。ホームタブは `#in-pref`＋`fillPrefSelect`/`prefIndexOf`、ミューズタブは `mPrefSelect` が `weatherPref` セレクトを描き、保存時に座標へ変換）。単体版の元ページ（echo-show5-frontend）にもホームタブ分は同じ変更を適用済み。ミューズタブ分は `tools-integration/muse_settings_tab.js` が源。
- **設定の「聞き取り」タブを全削除**: 統合版ではウェイクワードと聞き取りはミューズエコー側が担当し、ダッシュボード側の聞き取り設定は効かない死んだ項目だったため、タブボタンと `#tab-listen` ページごと削除し、参照していたコード（showSetTab・設定の開く/保存処理・聞き取り画面を開くボタンの配線）は存在ガード付きにした。ページ再生成用に `tools-integration/patch_dashboard_first_run.py` のステップ 6 として記録。聞き取り画面そのもの（マイクボタンから開く画面）は残置。
- **ホーム画面の天気ブロックを少し下げた**: `.wxnow` の top を 38px → 60px に。再生中の曲名が長いと、その横の停止/再開ボタンに天気の見出し（📍天気）が被っていたため。
- 検証: `runUnitTestsDirect` **90 件全て合格**（OK (90 tests)）、`assembleDebug -PbuildTag=20261129-1722` 成功、aapt2 badging（label「ミューズホーム」/ package `com.yyoo.echoshow5muse` 不変 / application-icon → mipmap-anydpi-v26/ic_launcher.xml / minSdk 26 / targetSdk 34 / native-code arm64-v8a + armeabi-v7a / versionCode 13 / versionName 0.3.13）を確認。dex 内に BUILD_TAG `20261129-1722` あり。APK 同梱ページはソースと md5 一致し、`in-lat` / `in-lon` / `tab-listen` / `data-tab="listen"` は 0 件、`id="in-pref"` あり、`weatherPref` あり、`.wxnow` ルールに `top:60px`、wp-player.jpg を1回・wp-music.jpg を1回参照。`<script>` 2ブロックとも node --check 合格。ページ側の動作（都道府県を選んで保存→座標が入る、タブ切替、初回フロー）は親エージェントが jsdom t20（16項目）と Firefox 実描画で確認済み。実機での見え方は未検証。
- ビルド環境メモ: 前任ワーカーが JAVA_HOME 未設定で即死した跡があったため、本ビルドでは INTEGRATION_NOTES 記載の確立手順どおり `JAVA_HOME=~/workspace/toolchain/android/jdk21`、`ANDROID_HOME=~/workspace/toolchain/android/sdk`、`GRADLE_USER_HOME=/root/.gradle`、GRADLE_OPTS をプロジェクトの jvmargs に一致させ、展開済み Gradle（`~/workspace/toolchain/gradle/gradle-9.5.0/bin/gradle`）を直接実行して成功した。

### アプリ名「ミューズホーム」に改名＋アイコン刷新＋音楽プレイヤー専用壁紙（20261129-1647 で追加）
ユーザー決定（2026-11-29）による3件の変更。
- **アプリ名を「ミューズホーム」に改名**: `res/values/strings.xml` の app_name を変更しただけ。パッケージ `com.yyoo.echoshow5muse` は不変なので、上書きインストールで設定・データはそのまま引き継がれる。アプリ内 UI に旧名「エコーショー5＋ミューズ」を表示する箇所は他に無い（java / res / 同梱ページ / build.gradle.kts を grep して確認。マニフェストの label は @string/app_name 参照）。
- **アイコン刷新**: 前景を `icon-src/ic_launcher_foreground_v2.png`（薄い画面＋濃いベゼル、白い星＋音符のスマートディスプレイ、432×432）で `res/drawable/ic_launcher_foreground.png` を置き換え。生成スクリプトは `icon-src/make_foreground_v2.py`、合成プレビューは `icon-src/adaptive_preview_v2.png`。背景 drawable と adaptive-icon XML は不変。レガシー mipmap PNG は元々存在しない（mipmap は anydpi-v26 のみ、minSdk 26 なので全対応端末でアダプティブアイコンが使われる）。
- **音楽プレイヤー専用の壁紙**: 同梱ページの音楽画面（#scr-music）がラジオ画面と同じ wp-music.jpg だったのを、新規 `assets/dashboard/wp-player.jpg`（echo-show5-frontend の wp-player.jpg と同一ファイル）に変更。ラジオ画面は wp-music.jpg のまま。ページ再生成用に `tools-integration/patch_dashboard_first_run.py` のステップ 5 として記録（セクション行込みで一意に置換）。
- 検証: `runUnitTestsDirect` **90 件全て合格**（OK (90 tests)）、`assembleDebug -PbuildTag=20261129-1647` 成功、aapt2 badging（label「ミューズホーム」/ package 不変 / application-icon → mipmap-anydpi-v26/ic_launcher.xml / minSdk 26 / targetSdk 34 / native-code arm64-v8a + armeabi-v7a / versionCode 11 / versionName 0.3.11）を確認。APK 内に assets/dashboard/wp-player.jpg があり、同梱ページ（ソースと md5 一致）は wp-player.jpg を1回・wp-music.jpg を1回参照。APK から取り出した ic_launcher_foreground.png が icon-src の v2 とバイト一致（md5 c79a8329…）。dex 内に BUILD_TAG `20261129-1647` あり。同梱ページの `<script>` 2ブロックとも node --check 合格。実機での見え方は未検証。

### 設定は一番上から＋キャラ画像機能の全削除＋トークボタン削除＋背景をダッシュボード壁紙に（20261129-1636 で追加）
実機報告・ユーザー指示を受けた4件の変更。
- **設定パネルは開くたび一番上から**（同梱ページ `assets/dashboard/index.html`）: 初回設定のあとダッシュボード設定が開いたとき、一番下までスクロールした状態で開いてしまった。`#panel` は1つの常駐要素でスクロール位置が保持されるため、歯車（#gear）のクリックハンドラで `panel.classList.add("on")` の直後に `panel.scrollTop = 0` を追加した（設定を開くたびに先頭に戻る）。ページ再生成用に `tools-integration/patch_dashboard_first_run.py` のステップ 3b としても記録。
- **キャラクター画像機能を全て削除**（同梱ページ）: 設定の「キャラクター画像」ファイル欄（#in-chara）、保存フローのファイル読み込み、`charaListAll()`、`fileToDataURL()` を削除。`applyImages()` は同梱の既定画像（CONFIG.charaFile）のみを使い、保存済みの利用者画像（store.charaImg / store.charaImgs）は削除する。聞き取り画面の顔は既定画像のまま残る。パッチ側はステップ 3a として記録。
- **トークボタンを削除**（`ui/MuseEchoApp.kt`）: ミューズエコー画面下部のマイク（トーク）ボタンは不要というユーザー判断により、呼び出し箇所と `TalkButton` コンポーザブル本体（71行）を削除した（1611 でページャーの上へ移した扱いはこれで置き換え）。上部バーのマイク ON/OFF トグルとブロブの長押しトークは別機能として残置。
- **背景をダッシュボードと同じ壁紙に**（`ui/MuseEchoApp.kt`）: ルート Box の `Palette.night` 塗りをやめ、最初の子として新規 `DashboardWallpaper()` を配置。ダッシュボードページが表示するのと同一ファイル `assets/dashboard/wp-dash-1.jpg` を全面 Crop で描き、文字が読めるよう濃紺スクリム（#060A16、62%）を重ねる（読み込み失敗時は #060A16 単色）。アニメーション背景（AppBackgroundView の Crossfade）は外したので、統合版のミューズエコー画面では 背景 スタイル（オーロラ/雲/写真/ラバランプ）は描かれない。
- **ビルド時の修復メモ**: DashboardWallpaper の挿入位置の都合で、`MuseEchoApp` 本来の `@Composable` アノテーションが KDoc の上にずれて重複し、コンパイルエラー（@Composable invocations can only happen…）になった。アノテーションの位置だけを元に戻した（重複を1つ除き、`fun MuseEchoApp` の直前へ）。DashboardWallpaper 本体のコードは無変更で、挙動への影響はない。
- 検証: `runUnitTestsDirect` **90 件全て合格**（OK (90 tests)）、`assembleDebug -PbuildTag=20261129-1636` 成功、aapt2 badging（label「エコーショー5＋ミューズ」/ application-icon → mipmap-anydpi-v26/ic_launcher.xml / minSdk 26 / targetSdk 34 / native-code arm64-v8a + armeabi-v7a / versionCode 10 / versionName 0.3.10）を確認。APK 同梱ページはソースと md5 一致し、`panel.scrollTop = 0` は1回のみ、`in-chara` / `charaListAll` は無し、`<script>` 2ブロックとも node --check 合格。dex 内に BUILD_TAG `20261129-1636` と `DashboardWallpaper` があり、`TalkButton` は無いことを確認。実機での見え方（壁紙＋スクリムの文字の読みやすさ含む）は未検証。

### 初回フローのフェーズ遷移修正＋トークボタンの被り解消（20261129-1611 で追加）
1601（改善6件）の上に、実機で見つかった2件の不具合を直した版。
- **初回フローが止まる不具合の修正**（`ui/IntegratedRoot.kt`）: 最初のミューズエコー設定を閉じても、次に開くはずのダッシュボード自身の設定が開かなかった。原因は、phase=0→1 のコレクタが自分自身の LaunchedEffect のキーである `phase` を代入していたことで、代入の瞬間にエフェクトがキャンセルされ、後続の `openDashboardSettings()` が実行されなかったこと。コレクタはフェーズを進めるだけにし、ダッシュボード設定を開く処理は phase=1 の入口エフェクトへ分離した（途中で再起動した場合も phase=1 から再開できる）。
- **トークボタンの被り解消**（`ui/MuseEchoApp.kt`）: ミューズエコーのホーム画面右下のトークボタンが統合版ページャー（MusePager）に重なっていた。ボタンをページャーの上へ移動（end 18dp / bottom 66dp）。
- 検証: `runUnitTestsDirect` **90 件全て合格**（OK (90 tests)。1601 で未実施だったテストを本版で実施）、`assembleDebug -PbuildTag=20261129-1611` 成功、aapt2 badging（label「エコーショー5＋ミューズ」/ application-icon → mipmap-anydpi-v26/ic_launcher.xml / minSdk 26 / targetSdk 34 / native-code arm64-v8a + armeabi-v7a / versionCode 9 / versionName 0.3.9）を確認。APK 内の lib は各 ABI とも libvosk.so・libjnidispatch.so・libandroidx.graphics.path.so のみで、sherpa/onnx 系は 0 件。同梱ページ（APK 内 assets/dashboard/index.html がソースと md5 一致）の `<script>` 2ブロックとも node --check 合格。実機での初回フロー・トークボタン位置は未検証。

### 最初のミューズエコー設定をページ描画化＋旧テーマ一掃＋2項目削除（20261129-1503 で追加）
ユーザーの指摘「最初のミューズエコーの設定の見た目が古いまま」への対応。
- **初回設定＝ページ描画の設定（初回モード）**: phase=0 でネイティブ SetupPanel を出すのをやめ、ダッシュボードページの設定パネルを初回モードで直接開く（埋め込みタブと同じ renderer・同じ MuseSettingsBridge 読み書き）。
  - ネイティブ側（`ui/IntegratedRoot.kt`）: 初期 root は常に DASHBOARD。phase=0 の Effect がページの `window.__openMuseFirstRun()` を `evaluateJavascript` で ack（"done"）が返るまで 400ms 間隔でポーリングして開く。ページが `MuseBridge.onFirstRunMuseClosed()` を呼ぶと `DashboardNav.firstRunClosedEvents` 経由で受け取り、従来のペアリング完了経路と同じく phase=DASHBOARD_SETTINGS へ進み、ダッシュボード＋ダッシュボード自身の設定（通常タブ）を開く。以後の起動はダッシュボード直行（従来どおり）。
  - ページ側（`tools-integration/muse_settings_tab.js` が源、assets の index.html へは `tools-integration/patch_dashboard_first_run.py` で適用）: 初回モードの違いは3点だけ — (a) 見出しは「設定」ではなく「ミューズエコーの設定」、(b) タブ列（#set-tabs）と初回設定ウィザードボタンは出さない、(c) 下部ボタンは「保存して閉じる」「閉じる」（通常モードでは「保存」「閉じる」として働く #btn-save/#btn-close を、#panel への capture-phase クリック横取りで初回モード中だけ差し替える）。「保存して閉じる」は `museCommitPending()` で未保存の入力値（トークン＝非空時のみ、ミューズ名、ブロブ名、ノートPC、天気、静かな時間、ウェイクフレーズ、ハブホスト、クイックアクション）を差分コミットしてから閉じる。閉じると見出し・タブ・ウィザードボタンを復元し、タブをホームに戻してからネイティブへ通知する。ペアリング（トークン入力・トークンページを開くボタン・状態表示）は埋め込みタブと同じ部品なのでこのパネル内で完結する。
- **旧テーマ一掃（本当の原因の修正）**: ミューズエコーのホーム画面側のネイティブ設定（SetupPanel）が実機でモーブ系の旧テーマのままだった原因は、SetupPanel の自作部品（SectionTitle/Body/ChoiceRow/ToggleRow/時計ピッカー/ログ欄の `.glass()`）が Material テーマではなく `ui/Themes.kt` の `Palette.*`（アプリ全体テーマ、MIDNIGHT はモーブ系で card #231C30）を直接読んでおり、`DashboardSettingsTheme`（Material3 の colorScheme 差し替え）が一切効いていなかったこと。
  - 修正: `Palette` に `dashboardMode` フラグとダッシュボード色（night #060A16、dusk #0B1530、ink 白、muted #A9BBDD、violet #2E7D68＝選択緑、card #22336B 等）を追加し、全ゲッターが dashboardMode 時はダッシュボード色を返すようにした。`SetupPanel` は DisposableEffect で表示中だけ `Palette.dashboardMode = true` にする（統合版で SetupPanel が出るのはミューズエコー画面の設定だけなので常時ダッシュボード色で正しい）。1438 の FlowRow 修正は保持。
- **2項目を両方の設定面から削除**（UI のみ。機能・データは残置）:
  - 「Muse Echo をホーム画面に追加」: ページ側は `museBuildHtml` の pinToHome 行と ms-pin-msg を削除。ネイティブ側は SetupPanel の TextButton と pinMessage 表示を削除（bridge の pinToHome ハンドラ自体は機能として残置）。
  - 「画像を消す」: ダッシュボード設定パネル最下行の `btn-clearimg` のこと（設定 UI 全体で該当はここだけ）。ボタンとイベントリスナーの両方を削除（リスナーを残すと getElementById が null で例外になり後続スクリプトが死ぬため）。
- 検証: `runUnitTestsDirect` 88 件全て合格、`assembleDebug -PbuildTag=20261129-1503` 成功、aapt2 badging（label「エコーショー5＋ミューズ」/ application-icon → mipmap-anydpi-v26/ic_launcher.xml / minSdk 26 / targetSdk 34 / native-code arm64-v8a + armeabi-v7a / versionCode 7 / versionName 0.3.7）を確認。ページの `<script>` 2ブロックとも node --check 合格。Firefox ESR 実描画で (a) 初回パネル（見出し「ミューズエコーの設定」、タブ列なし、「保存して閉じる」「閉じる」、削除2項目なし）と (b) 埋め込みタブ（従来どおり、削除分のみ差）を確認（`~/workspace/.render-check/firstrun_top.png` / `firstrun_bottom.png` / `embedded.png`）。APK 内の assets/dashboard/index.html にも初回関数があり削除項目が無いことを確認。実機での初回フロー・テーマ表示は未検証。
- ビルド環境メモ: この VM では `./gradlew` の単発デーモンが死ぬ＋プロキシ資格情報のローテーションでプラグイン解決が失敗する。確立済みの手順は「展開済み Gradle を直接実行（`~/workspace/toolchain/gradle/gradle-9.5.0/bin/gradle`）＋ `GRADLE_USER_HOME=/root/.gradle`（依存キャッシュと foojay プラグインはここ）＋ GRADLE_OPTS をプロジェクトの jvmargs に一致」。

### 設定パネルのチップ行はみ出し修正（20261129-1438 で追加）
ユーザー実機（Galaxy S25 Ultra、横 2048×945）で、ミューズエコー設定パネルの左カラムのチップ行が右のログパネル境界で潰れる問題を修正（単体版 muse-echo-ja にも同じ修正を適用）。
- 原因: 設定チップの行 `ChoiceRow` が折り返ししない通常の `Row` だった。カラム幅に収まらないチップは「残り幅」で測られ、日本語ラベルが1文字幅の縦帯に潰れて表示された（テーマの「モノ」「ノートPCの色」、夜間画面のチップ等）。ログパネル自体は Row の兄弟（weight 1f）で、カラムが下に潜っていたわけではない。
- 修正（`ui/SetupPanel.kt`）: `ChoiceRow` を `FlowRow` 化し、チップ全体が次の行へ折り返すようにした。ペアリング系のボタン行2か所も `FlowRow` 化。おやすみ時間の開始/終了欄とブロブ名の欄は固定幅をやめ、`weight(1f, fill = false)` + `widthIn(max = …)` で狭い画面では縮むようにした。チップ・設定項目の削除や見た目の変更はなし。
- 検証: `runUnitTestsDirect` 88 件全て合格、`assembleDebug -PbuildTag=20261129-1438` 成功、aapt2 badging（package `com.yyoo.echoshow5muse` / versionCode 6 / versionName 0.3.6 / minSdk 26 / targetSdk 34 / native-code arm64-v8a + armeabi-v7a）を確認。実機での見え方は未検証。

### 土台・識別子
- `app/build.gradle.kts`: applicationId を `com.yyoo.echoshow5muse` に変更（Kotlin パッケージ名は据え置き）。
- `res/values/strings.xml`: app_name は当初「エコーショー5＋ミューズ」、20261129-1647 で「ミューズホーム」に改名。
- アイコン: 旧ベクター前景を差し替え、`echoshow5-app` のアダプティブアイコン一式を流用。前景は 20261129-1647 で v2 に刷新（`icon-src/ic_launcher_foreground_v2.png`）。
  - 背景 = 紺グラデーションの全面 drawable（`res/drawable/ic_launcher_background.xml`）
  - 前景 = スマートディスプレイの絵 PNG 432×432（`res/drawable/ic_launcher_foreground.png`、セーフゾーン内。現行は星＋音符の v2）
  - `res/mipmap-anydpi-v26/ic_launcher.xml` が両者を参照。aapt2 badging で全密度 application-icon → anydpi-v26 を確認済み。
  - 合成プレビュー（スクワークルマスク）: `icon-src/adaptive_preview.png`（全面に紺グラデ、白枠なし、モチーフはマスク内）。

### ダッシュボード画面（WebView）
- ページ一式を `app/src/main/assets/dashboard/` に同梱（index.html + chara.jpg + wp-*.jpg 7枚。wp-player.jpg は 20261129-1647 で追加）。
  ページへの編集はこの同梱コピーのみ（単体版の元ページは無変更）。再生成手順は `tools-integration/patch_dashboard.py`（各編集は出現回数1回を検証してから適用）。
- 新規 `ui/DashboardScreen.kt`:
  - WebView はプロセス内で1つだけ保持（`DashboardWebViewHolder`）。画面を切り替えてもページの状態（localStorage / IndexedDB の音楽ライブラリ / JS 状態）が残る。
  - 設定: JavaScript / DOM Storage / Database 有効、メディア再生はユーザー操作なしで可、ファイルアクセス可。
  - ファイル選択（音楽追加の「ファイルを選ぶ」）は `WebChromeClient.onShowFileChooser` → システムの複数選択ピッカーに接続。
  - http(s) への画面遷移（ニュース記事リンク等）はアプリ内記事ビューア（下記）へ出し、ダッシュボード自体は遷移させない（20261129-1317 で変更。前版は外部ブラウザへ出していた）。
  - JS ブリッジ `window.MuseBridge`（`MuseBridge` クラス）: `openMuse()` / `getMuseSettings()` / `setMuseSetting(k, v)` / `museAction(a, arg)` / `onScreen(mode)` / `onAudioPlaying(bool)` / `onDashboardConfigured()`。
- ページ側の編集（同梱コピー）:
  - ページャー右下、ラジオボタンの隣にミューズエコーのボタンを追加（白単色の線アイコン＝アスタリスク、既存ページャーボタンと同じ形）。タップで `MuseBridge.openMuse()`（ミューズエコーのホーム画面が開く）。汎用ページャー binding は data-go の無いボタンを無視するよう修正。
  - 設定タブ列の「聞き取り」の隣に「ミューズエコー」タブを追加（20261129-1402 で埋め込み方式に変更。詳細は下記「ミューズエコー設定の埋め込み」）。
  - 音声の自己実装を無効化: `startWake()` は `window.MuseBridge` があると即 return。聞き取り画面の `startListen()` も音声認識・getUserMedia を開始せず「音声の応答はミューズエコーが担当します」と表示。
  - `show(mode)` が `MuseBridge.onScreen(mode)` を、`refreshWakeGate()` が `MuseBridge.onAudioPlaying(...)` をネイティブへ通知。
  - 設定パネルの「閉じる」/ 初期ウィザード完了・スキップで `MuseBridge.onDashboardConfigured()` を通知。

### 起動フロー（初回）
新規 `ui/IntegratedRoot.kt` がルート画面（ダッシュボード / ミューズエコー）を管理。段階は SharedPreferences `integrated` の `setup_phase` に保存。
1. 権限: MainActivity が従来どおり起動直後にまとめて要求（Bluetooth scan/advertise/connect、マイク、通知。マニフェストの実行時権限はこの4種で全部）。
2. ペアリング: phase=0 ではミューズエコー画面から開始し、既存の未ペアリング→SetupPanel 自動表示を再利用。2秒ごとにトークン保存＋ペアリング完了を監視。
3. 完了を検知したら phase=1 にし、ダッシュボードへ切替えて約1.5秒後にページの ⚙（gear）をプログラムからクリックして設定パネルを開く（ページ自身の初回ウィザードが出る場合はそちらが前面）。
4. パネルを閉じる/保存、またはウィザード完了のブリッジ通知で phase=2（完了）。以後は起動直後にダッシュボード。
- ミューズエコー画面の右下にダッシュボードと同じページャーを常時表示（戻り道。20261129-1402 で浮動ピルから置き換え）。
- 会話開始・カード表示・タイマー鳴動時は、ダッシュボード表示中でもミューズエコー画面が自動で前面に出る（GadgetState の talk / screen / speaking / ringing を監視）。
- MainActivity の `watchForRetreat()` は統合版では無効化（ダッシュボードがホーム画面なので、自動で前面に出た後に退場すると困るため）。

### ミューズエコー設定の埋め込み（20261129-1402 で変更。1317 の「タブ＝起動ボタン」方式は廃止）
ユーザー実機指摘（別画面が出て色も違う・ボタンが被る）を受けて作り直し。
- ページ側: 設定パネルのタブ列（ホーム/音楽/ラジオ/聞き取り/ミューズエコー）の「ミューズエコー」が通常タブとして働く。`showSetTab('muse')` がパネル内の `#tab-muse` を表示し、`museRender()` が内容を描く。描画は他のタブと全く同じ部品（`.psec` 見出し・`.row` の丸ボタン・標準の input・選択中は `.sel`）で、画面切り替えは一切しない。
- ブリッジ: `MuseBridge` に `getMuseSettings()` / `setMuseSetting(key, value)` / `museAction(action, arg)` を追加し、新規 `ui/MuseSettingsBridge.kt` が実体を持つ。読み書き先はネイティブ SetupPanel と同じ保存先（Prefs / GadgetState / GadgetService / Store）なので、ページで変えた設定はそのまま本体に効く。対象は接続（トークン・ペアリング・再接続・解除）、ウェイクワード、時計フェイス、フォトフレーム、読み上げ、ノートPC連携、クイックアクション、おやすみ時間帯など SetupPanel の全項目。
- 旧 `openMuseSettings()` ブリッジは削除。SetupPanel（ネイティブ）は初回ペアリングフロー（phase=0）専用に戻した。

### ページャーの行き先とミューズ画面のページャー（20261129-1402 で変更）
- ダッシュボードのページャーのミューズボタン（`MuseBridge.openMuse()`）は、ミューズエコーの**ホーム画面**を開く。`MuseEchoApp` に `autoOpenSetup` 引数を追加し、IntegratedRoot は phase=0（初回ペアリング）の時だけ true を渡す。ページャーや会話の自動前面化で開いた場合は設定パネルを自動表示しない。
- ミューズエコー画面の右下に、ダッシュボードと全く同じページャー（`MusePager`、IntegratedRoot.kt）を表示。寸法・色はページの `#pager` CSS と一致（ボタン 80×42、角丸 12、間隔 8、右 20・下 12、選択中は緑 #57E6A3 の枠とグロー＋深緑ティール地、白単色の線アイコンを同じ SVG パスから描画）。ホーム/音楽/ラジオは `DashboardNav.goDashboardPage(mode)` でダッシュボードへ切り替え、ページの `show(mode)` まで移動する（ページ読み込み中は pending として保持し DashboardScreen が適用）。ミューズボタンは選択状態で、押しても何もしない。
- 旧・左上の浮動「← ダッシュボード」ピルは**廃止**（ページャーが戻り道を兼ねる。内容への被りも解消）。

### 設定画面の見た目（ダッシュボード風）
- SetupPanel を `DashboardSettingsTheme`（MuseEchoApp の表示箇所で被せる）で包み、Material3 の色をダッシュボード系に: 背景 #060A16、面 #16224A / #1A2A55、枠 #4662A8、白文字、プライマリ＝緑 #2E7D68。
- SetupPanel 本体: 背景を #060A16 に、「完了」テキストボタンを「とじる」丸ボタン（#22336b 背景 + #4662A8 枠）に変更。
- 選択チップ（ChoiceRow）と時計フェイス選択の選択状態を violet → 緑 #2E7D68 に変更。

### 音声応答のゲート（VoiceGate）
新規 `gadget/VoiceGate.kt` + `GadgetService.applyWakeWord()` に条件追加。
- ウェイクワード（Vosk）が聞き取りを始めるのは、ゲートが開いている時だけ:
  - ミューズエコー画面が前面、または
  - ダッシュボードのホーム（dash）表示中で、音楽・ラジオの再生が無い時。
- ダッシュボードの音楽/ラジオ/聞き取り画面、再生中、別アプリが前面の間は `wakeWord.stop()` で停止。
- 入力経路: ページ → ブリッジ（onScreen / onAudioPlaying）が主経路。保険として DashboardScreen が 2.5 秒ごとに `audioPlayingNow()` と `store.mode` を evaluateJavascript で読み直して補正。
- ゲート変化のたびに `GadgetService.instance.applyWakeWord()` を呼び直す（watchdog の再起動経路も同じ applyWakeWord を通るので一貫）。

### アプリ内記事ビューア（20261129-1317 で追加）
新規 `ui/ArticleViewer.kt`。単体版 MainActivity の記事オーバーレイと等価な実装。
- `ArticleState` が記事用 WebView を1つ保持（プロセス内）。ダッシュボード WebView の http(s) 遷移（`shouldOverrideUrlLoading`）と target=_blank（`onCreateWindow` の一時 WebView）を、外部ブラウザではなく `ArticleState.open(url)` へ振り替えた。
- 表示は IntegratedRoot の最前面に重ねる `ArticleOverlay()`: 上部バー #0B1530（タイトル #C8D6F5 14sp・1行省略）＋大きな「とじる」丸ボタン（#22336B 背景 + #4662A8 枠、白文字 16sp）。記事 WebView の設定は単体版と同じ（JS / DOM Storage 有効、概観モード + ワイドビューポート、ピンチズーム有効・ズームボタン非表示）。タイトルは `onReceivedTitle` で更新。
- 戻るキーは `BackHandler` で処理: 記事の履歴を戻れる間は履歴を戻り、戻れなくなったらビューアを閉じる（閉じるときは読み込み停止 + about:blank）。記事が開いていないときの戻るキーは従来どおり（何もしない＝既定動作）。

### スマホから追加（EchoBridge / UploadServer、20261129-1317 で追加）
新規パッケージ `com.rusty.museecho.dashboard`。単体版の UploadServer.java / EchoBridge / フォルダ取り込みを Kotlin へ移植し、ページは無変更で動作する。
- `dashboard/UploadServer.kt`: ポート 8932、トークン認証必須（`?k=`）、保存先は filesDir/phonetracks。エンドポイントは単体版と同一（GET / = スマホ用アップロードページ、POST /up、GET /tracks、GET /f/<id> は Range 対応）。ファイル名サニタイズ・JSON 形式・ID 形式（ミリ秒_名前）も同一。
- `dashboard/PhoneUpload.kt`: サーバーのライフサイクル管理（トークンは起動ごとに SecureRandom で生成）、LAN IP 取得、フォルダ取り込み（DocumentsContract でツリー走査、深さ 8 まで・1000 ファイルまで、音声のみ、単体版と同じ判定）。取り込み完了後は単体版と同じく Toast 表示 + ページへ `libMergePhone()` のポーク。
- `EchoBridge`（名前付き public クラス、`window.EchoBridge` として登録）: `getUploadInfo()`（{ip, port, token, url} の JSON）/ `getPhoneTracks()` / `deletePhoneTrack(id)` / `pickFolder()`（UI スレッドへホップして起動可否を返す、単体版と同じラッチ方式）。
- ピッカーの実体は DashboardScreen の ActivityResultLauncher（ACTION_OPEN_DOCUMENT_TREE、読み取り + 永続化フラグ付き）。ページの webkitdirectory 入力（onShowFileChooser の mode=2）も同じツリーピッカーへ振り替えた（単体版と同じ）。
- サーバーは MainActivity.onCreate とダッシュボード WebView 生成時の両方で `ensureStarted`（冪等）。ページ側の3秒ポーリング（追加ページ表示中）・`show('music')` 時の libMergePhone もそのまま働く。
- 権限: サーバーは INTERNET / ACCESS_NETWORK_STATE / ACCESS_WIFI_STATE（すべてインストール時権限でマニフェスト宣言済み）だけを使う。フォルダ取り込みは Storage Access Framework 経由で実行時権限は不要。そのため起動時の実行時権限リクエスト（Bluetooth / マイク / 通知）への追加はなし。
- ダッシュボード WebView に MIXED_CONTENT_ALWAYS_ALLOW を設定（ページが http://127.0.0.1:8932/f/... の曲を再生するため、単体版と同条件にした）。

### 自動更新
- **20261201-1428 で GitHub 自動更新を有効化**（それまでは無効化していた）。`update/GithubUpdate.kt` の取得先は統合版用に変更: リポジトリ `yyoossk/echoshow5`、アセット名は正確に `MuseHome.apk`。
- 同じリポジトリには単体版エコーショー5アプリのリリース（MuseHome.apk を含まない）も混在するため、`/releases/latest` は使わない。リリース一覧（per_page=10）から、MuseHome.apk を持ち・タグが現行より新しいもののうち最大のタグを選ぶ（`GithubReleasePicker.select`、純粋関数＋単体テスト6件）。ドラフトとプレリリースは除外。
- ゲート（`GithubUpdateGate`）は `IntegratedRoot` の最上位に組み込み、ダッシュボードの上にも更新案内が出る。起動時に1回確認し、組み込まれている間は6時間ごとに再確認する。「この版は表示しない」（UpdateSkip）とセッション内の却下は従来どおり。ダウンロード前に PreUpdateBackup で設定バックアップを保存する。
- オフスイッチ: Prefs キー `github_auto_update`（既定 ON）。ダッシュボードのミューズタブ（ブリッジキー `autoUpdate`）と本体 SetupPanel の更新セクションの両方から切り替えられる。SetupPanel の「GitHub で今すぐ確認」は GithubUpdater.checkDetailed() を直接実行して結果（新しいバージョン／最新です／確認できませんでした）を表示する。
- SetupPanel 内の echo-hub（LAN 内ハブ）経由の更新確認は従来どおり残置（GitHub とは別経路）。

## 検証済み（このビルドで確認）
- 単体テスト: `runUnitTestsDirect` で **88 件全て合格**（従来の muse-echo-ja と同数。同梱ページや統合 UI はテスト対象外）。
- `assembleDebug -PbuildTag=20261129-1402`: BUILD SUCCESSFUL。生成 BuildConfig の BUILD_TAG = "20261129-1402" を確認し、APK の dex 内にも同タグ文字列があることを確認。
- 設定埋め込みの実描画確認: 同梱ページを Firefox ESR（ヘッドレス、960×480）で描き、スタブ MuseBridge（`~/workspace/.render-check/stub.js`）で設定パネルを開いて「ミューズエコー」タブを表示したスクリーンショットを目視確認（`~/workspace/.render-check/muse_tab_top.png` / `muse_tab_mid.png` / `muse_tab_lower.png`）。タブ列・選択状態（緑）・接続/時計フェイス/フォトフレーム/各種トグルが、他のタブと同じパネル・同じ部品で描かれている。
- APK 内の同梱ページがソースと一致（md5 一致）。dex 内に MuseSettingsBridge / MusePager のシンボルがあることを確認。ソース grep で浮動「← ダッシュボード」ピルが残っていないことを確認。
- EchoBridge 監査: ソース（dashboard/PhoneUpload.kt の getUploadInfo / getPhoneTracks / deletePhoneTrack / pickFolder）と、APK の dex 内文字列（EchoBridge と4メソッド名の存在）を確認。ページ側の呼び出し（EchoBridge.getUploadInfo / getPhoneTracks / deletePhoneTrack、変数経由の pickFolder）と一致。
- aapt2 dump badging: label「エコーショー5＋ミューズ」、application-icon → `res/mipmap-anydpi-v26/ic_launcher.xml`（全密度）、minSdk 26 / targetSdk 34、native-code 'arm64-v8a' 'armeabi-v7a'。
- APK 内に `assets/dashboard/`（index.html + 画像6枚）とアダプティブアイコンのリソースが入っていることを unzip で確認。
- 同梱 index.html の `<script>` 2ブロックとも `node --check` 合格。ブリッジ呼び出し・ページャーボタン・設定タブの存在を grep で確認。
- アイコンの合成プレビューを目視確認（全面グラデ・白枠なし）。

## 実機で要確認（未検証）
- 設定の埋め込み（20261129-1402 で追加）: ダッシュボード設定の「ミューズエコー」タブで値が正しく読み書きできること（特にトークン保存・ペアリング解除・再接続・ウェイクワード変更が本体に反映されること）。
- ページャー（20261129-1402 で追加）: ダッシュボードのミューズボタンでミューズエコーのホームが開くこと（設定が出ないこと）。ミューズ画面右下のページャーでホーム/音楽/ラジオへ移れること、見た目がダッシュボード側と揃っていること。
- Echo Show 5（LineageOS）でのペアリング完了までの一連の流れ（BLE アドバタイズが LineageOS で動くか）。
- 初回フローの実動: 権限ダイアログ → ペアリング → ダッシュボード設定が開くところまで。
- 音声ゲートの実動: ホームで呼びかけに応答し、音楽/ラジオ画面・再生中に応答しないこと。WebView と Vosk のマイク競合の有無。
- WebView の挙動: ページの IndexedDB（音楽ライブラリの永続化）、ファイル選択ピッカー、天気・ニュース取得。
- ニュース記事のアプリ内表示（20261129-1317 で追加）: 記事リンクと target=_blank リンクが記事ビューアで開くこと、タイトル表示、「とじる」でダッシュボードへ戻ること、戻るキーで記事履歴→閉じるの順に動くこと。
- スマホから追加（20261129-1317 で追加）: 追加ページで QR コードと URL が表示されること、スマホからアップロードした曲がダッシュボードに現れて再生できること（ループバック配信）、フォルダ追加（ツリーピッカー→取り込み→自動マージ）、曲の削除が端末側ファイルにも反映されること。同一 LAN 前提・ポート 8932。
- 既定では Vosk 日本語モデルは APK 外配置（muse-echo-ja と同じ手順）。

## 改善6件（2026-11-29、タグ 20261129-1601）

単体版（muse-echo-ja タグ 20261129-1606）と同内容の改善6件を統合版にも適用した。

1. ログ欄の英語を全て日本語化（GadgetState.log の呼び出し約110箇所）。
2. ハブ未設定時はバックアップを試みない（Hub.configured を追加。未設定なら「ハブが設定されていません」を返し、失敗ログも出ない）。
3. オフライン命令が日本語でも効くようにした（OfflineAssistant.answerJa()、タイマー/アラーム/時刻/日付/天気、漢数字・全角数字対応、テスト3件追加）。
4. Blob の吹き出しなど残りの動的英語を日本語化。
5. 内蔵音声（sherpa-onnx / Piper）を廃止しシステムTTS専用に。統合版固有の MuseSettingsBridge も追随させた（音声セクションは「システム」のみ、voiceSpeedTest / testWakePhrase アクションは削除）。ダッシュボード設定タブ（tools-integration/muse_settings_tab.js と assets/dashboard/index.html）からも「音声の種類」の選択肢・「速度をテスト」・「フレーズをテスト」ボタンを外し、「音声」セクションはシステムTTSの説明のみにした。APK は 100,372,697 バイト → 44,658,426 バイト。
6. 更新ダイアログの「この版は表示しない」は、統合版では GithubUpdateGate 自体が組み込まれていない（自動更新は無効化済み）ため対象なし。コードは単体版と同一に保ってある。

なお、この作業の前に、このツリーに残っていた 20261129-1503 の状態（初回設定のダッシュボード内蔵化など）を ff8f179 として先にコミットした。

ビルド: versionName 0.3.8 / versionCode 8、package com.yyoo.echoshow5muse、minSdk 26 / targetSdk 34、native-code arm64-v8a + armeabi-v7a、APK 内に onnx/sherpa 無し（確認済み）。単体テストは単体版と同じ理由（テスト専用依存がキャッシュに無く、Java のネットワークが遮断される環境）で未実施。

## 第4弾＋内蔵TTS＋第5弾の移植（2026-11-30、タグ 20261130-0217）

単体版（muse-echo-ja）のタグ 20261129-1819 移植後に積まれた3コミット分（6190aee 第4弾、4a93e48＋3afe6a2 内蔵TTS、9ea0d15 第5弾）を統合版へ移植した。

### A. 第4弾
1. エラー記録ビューア: SetupPanel に「エラー記録」セクション（目次チップにも追加）。ErrorLog.clear() を追加し、再読み込み／消去ボタン付き。errors.json を UI から直接読むのでサービス停止中でも表示できる。
2. 試しに読み上げる: UiActions.testSpeak → GadgetService.testSpeak（有効なエンジンで読み上げる。内蔵モデル未DL時はダウンロードを促す日本語メッセージ）。
3. 設定リセット: Prefs.resetToDefaults（RESET_KEYS の全キー削除。ペアリング／トークン／identity はファイルなので不変）、GadgetService.resetSettings（減光中なら明るさを戻してから初期化→再起動）、バックアップ欄に確認ダイアログ付きボタン。
4. タイマー表示・取り消しは両ツリーとも既存（MuseEchoApp の TimerChips、統合版にも実装済みを確認）。変更なし。

### B. 内蔵日本語TTS（MeloTTS / sherpa-onnx）
- sherpa-onnx 1.13.8 の AAR 取得タスク（SHA-256 照合付き）を app/build.gradle.kts に復元。libs/sherpa-onnx-1.13.8.aar は git 外。
- gadget/NeuralVoice.kt、gadget/TtsModel.kt、gadget/TtsRouting.kt を単体版からそのまま移植。モデルは単体版と同じ配布物を使う（https://github.com/yyoossk/muse-echo-ja/releases/download/tts-melo-ja-v1/ の4分割 zip、連結後に SHA-256 照合）。echoshow5 側には再ホストしない。
- Speaker にルーティング組み込み（systemJapanese 判定、内蔵経路でも字幕・発話状態は従来どおり）。Prefs に tts_engine / tts_builtin_voice を追加（RESET_KEYS にも追加）。
- SetupPanel の動作欄に読み上げエンジン選択（自動／システム／内蔵）、内蔵の声・モデル状態・DL／入れ直しボタン。
- 統合版固有の適応: MuseSettingsBridge に ttsEngine / builtinVoice / autoExportFreq の読み書きと testSpeak アクションを追加し、ダッシュボード設定のミューズタブ（tools-integration/muse_settings_tab.js と同梱 assets/dashboard/index.html、md5 一致・両方 node --check 合格）にもエンジン選択・内蔵の声・試し読み・自動書き出し間隔を出した。モデルのダウンロード自体はネイティブ設定のみ。
- 単体版の手動「更新を確認」（GithubUpdater 直叩き）は移植していない（1819 と同じ判断。統合版の自動更新には触れていない）。

### C. 第5弾
1. 日本語音声なし警告: 動作欄で TtsRouting.captionsOnly（システム日本語音声なし＋内蔵モデルなし）のとき警告と案内を表示。エンジンが「システム」のときもモデルUIを出す。ダッシュボードタブにも同条件の注意書きを出した。
2. 読み上げ停止ボタン: StopSpeechButton をミューズエコー画面に追加。統合版は右下がページャー専有なので、ページャーの真上（右端 20dp・下 66dp）に配置。GadgetService.stopSpeaking は既存で、Speaker.stop が両エンジンを止めるようになった。
3. ダウンロード中止: gadget/DownloadControl を移植し、WakeModel / TtsModel の両DLに「ダウンロードを中止」ボタンを付けた（OkHttp の Call を実際に中断、部分ファイルは削除）。統合版には WakeModelGate の初回ダイアログが無い（1819 で未移植）ため、対象は設定画面のDLのみ。初回フローに新しいダイアログは追加していない。
4. 設定の自動書き出し: integrations/AutoExport を移植。バックアップ欄にフォルダ選択（SAF・永続許可）＋間隔（なし／毎日／毎週）＋前回書き出し日時の表示。GadgetService の毎分ウォッチドッグから runIfDue を呼ぶ。新しい Prefs キー4件は RESET_KEYS に追加済み。

### ビルド・検証
- 単体テスト: runUnitTestsDirect で **121件全て合格**（従来94件＋新規27件: ErrorLog / TtsRouting / TtsModel / DownloadControl / AutoExport）。ログ: test-port12.log。
- ビルドタグ 20261130-0217、versionName 0.3.15 / versionCode 15（コミット数由来）、package com.yyoo.echoshow5muse、minSdk 26 / targetSdk 34、native-code arm64-v8a + armeabi-v7a、タグ文字列は classes8.dex / classes9.dex に存在。
- APK: MuseHome.apk 99,607,434 バイト、SHA-256 ca2fc19dce357bfc7e2891d1141b11ca3e7814319fe9c65003005656484bff07。sherpa-onnx のネイティブライブラリ復活で 45MB 級 → 99.6MB に増加（単体版と同様）。同梱ダッシュボード index.html に新しい音声UIが入っていることを確認。

### 実機で要確認（未検証）
- 内蔵モデルの実ダウンロード（4分割の連結・照合）と、Echo（MT8163）での MeloTTS の可聴性・速度。
- 読み上げ停止ボタンの実動（両エンジン）とページャーとの重なり。
- 自動書き出しの実フォルダへの書き込み、設定リセットでペアリングが維持されること。

## 予約72件（第6〜42弾）の移植（2026-11-30、タグ 20261130-1145）

単体版（muse-echo-ja タグ 20261130-0529、コミット 9ea0d15..HEAD の64コミット・108ファイル）を統合版へ移植した。手法はファイル単位の3方向マージ（基準＝単体版 9ea0d15）。81ファイルは新規追加、22ファイルはそのまま差し替え、相違のあった4ファイル（MainActivity / GadgetService / MuseEchoApp / SetupPanel）は競合4か所を統合版の設計優先で解消した。

### 統合版向けの読み替え・対象外
- **読み上げボタン類の配置**: 単体版はホーム画面右下に縦積みだが、統合版の右下はページャー専有のため、停止（下66dp）の上に「次の文へ」「今日の予定」「明るさ」を 52dp 間隔・右端 20dp で積んだ。トークボタンは従来どおり無し。
- **更新前の自動バックアップ（PreUpdateBackup）**: 本体とテストは移植し、配線は統合版の実更新経路であるハブ経由（GadgetService の installUpdate 内）にのみ入れた。単体版の GitHub 経路（UpdateGate / SetupPanel の手動「更新を確認」ダイアログ）への配線は入れていない（統合版にその経路は無い。ui/UpdateGate.kt は無変更で、GithubUpdateGate は従来どおり未使用）。
- **更新確認の時間帯（UpdateWindow）**: 本体・Prefs・テストは移植したが、統合版には自動の更新確認自体が無い（GitHub 自動更新は無効化済み、ハブ確認は手動で単体版でも時間帯の対象外）ため、UI と配線は入れていない。設定項目は将来用に保持されるのみ。
- **初回ダイアログ（WakeModelGate）**: 単体版での変更（残り時間表示など）は、統合版に初回ダイアログ自体が無いため対象外。ダウンロードは従来どおりネイティブ設定のみで、残り時間・速度はそちらと通知に出る。
- **内蔵音声の軽量モデル**: 単体版で実装不可だった1件は引き続き無し（代わりの高速モードは移植済み）。
- **ダッシュボード設定タブ（MuseSettingsBridge）への追随**: 新しい設定もブリッジで読み書きできるようにした — get/set: ttsRateSystem / ttsRateBuiltin / ttsPitch / voiceMood（プリセット適用で3値を一括設定）/ ttsSentencePauseMs / ttsBuiltinBoost / ttsNormalize / ttsClarity / ttsFastMode / ttsPreload / bargeIn / ttsAutoVolume / timerVolume / timerCountdownVoice / wakePhrase2（保存時に applyWakeWord）/ wakeLowMemory / wakeAutoSensitivity / autoExportKeep / autoRestartWeekly。ページ側（tools-integration/muse_settings_tab.js と同梱 index.html の両方へ同じ編集、埋め込みが原文と一致・両スクリプトとも node --check 合格）にも、音声セクションへエンジン別の速さ・高さ・雰囲気プリセット・文の間・ブースト・正規化・明瞭化・高速モード・先読み、ウェイクワードへフレーズ2・感度の自動調整・省メモリ、動作へ割り込み・周囲の騒がしさ連動・タイマー音量・カウントダウン、バックアップへ保持件数・週1回自動再起動を追加した。モデルのバックアップ／復元、モデルのダウンロード、エラー記録、設定リセット等は従来どおりネイティブ SetupPanel のみ。

### ビルド・検証
- 単体テスト: runUnitTestsDirect で **285件全て合格**（従来121件＋新規164件。単体版 0529 と同数）。ログ: test-port14.log。
- ビルドタグ 20261130-1145、versionName 0.3.17 / versionCode 17（コミット数由来）、package com.yyoo.echoshow5muse、label「ミューズホーム」、application-icon → mipmap-anydpi-v26/ic_launcher.xml、minSdk 26 / targetSdk 34、native-code arm64-v8a + armeabi-v7a、タグ文字列は classes5.dex / classes8.dex / classes9.dex に存在。
- APK: MuseHome.apk 99,756,342 バイト、SHA-256 7b574919d399b5f599b108a0ef7b73318f8501e22f0ffa74d2feff273069497a。同梱ダッシュボード index.html はソースと md5 一致。

### 実機で要確認（未検証）
- ミューズ画面右下のボタン縦積み（停止・次の文へ・予定・明るさ）とページャーの重なり。
- ダッシュボード設定タブに追加した設定の読み書き（特にフレーズ2・雰囲気プリセット）。
- ハブ経由の更新で、更新前に設定バックアップが保存されること。
- 単体版 0529 と同じ各機能の実動（ウェイク一時停止・省メモリ・カスタム命令・スヌーズ等）。

## 単体版の変更3点の移植（2026-11-30、タグ 20261130-1631）

単体版（muse-echo-ja タグ 20261130-1239、コミット 6081ee4 / 5d364e8 / 78bd15c、計15ファイル）を統合版へ移植した。手法は前回と同じファイル単位の3方向マージ（基準＝単体版 b534bd4）。12ファイルはそのまま差し替え、相違のあった3ファイル（GadgetService / MuseEchoApp / SetupPanel）は競合なしでマージし、統合版の VoiceGate 条件は保持した。

- **マイク波形（MicWaveform）**: ウェイクワード聞き取りと録音ループが既に読んでいるバッファからレベルを取り、`GadgetState.micWave` 経由で表示する。表示場所はミューズ画面左上のステータス行（StatusTray の隣）で、単体版のホーム画面と同じ位置づけ。ダッシュボード側には出さない（音声応答はミューズ画面とダッシュボードホームだが、波形はミューズ画面のステータス行に統一）。
- **合図音の修正**: 考え中・エラーの合図音が「UI の音」（初期オフ）に連動して鳴らなかった問題の修正。専用設定 `thinking_cue` / `error_cue` / `pairing_cue`（いずれも初期オン、ThinkingCue/ErrorCue/PairingCue.DEFAULT_ON が Prefs 既定値）を新設し、Setup のトグルに加えてダッシュボード設定タブ（MuseSettingsBridge の get/set: thinkingCue / errorCue / pairingCue、ページ側は muse_settings_tab.js と同梱 index.html の両方に UI の音トグルの直後へ3トグル追加、埋め込みが原文と一致・node --check 合格）でも読み書きできるようにした。考え中の合図音は WAITING への 진입箇所（enterWaiting）から直接発火し、ThinkingCueGate で二重発火を防ぐ。トーンは音量50・200ms に引き上げ。
- **天気の場所のダイアログ選択**: Setup の47都道府県チップ一覧を廃止し、選択中の都道府県を表示するタップ可能な1行＋スクロール可能な一覧ダイアログにした（ダッシュボード側の都道府県セレクトは従来どおり無変更）。
- 統合版の自動更新には一切触れていない（update パッケージ無変更、手動の更新確認ボタンなし）。

### ビルド・検証
- 単体テスト: runUnitTestsDirect で **298件全て合格**（従来285件＋新規13件。単体版 1239 と同数）。ログ: test-port15.log。
- ビルドタグ 20261130-1631、versionName 0.3.18 / versionCode 18（コミット数由来）、package com.yyoo.echoshow5muse、label「ミューズホーム」、application-icon → mipmap-anydpi-v26/ic_launcher.xml、minSdk 26 / targetSdk 34、native-code arm64-v8a + armeabi-v7a。
- APK: MuseHome.apk 99,772,866 バイト、SHA-256 e3510a0aef759052a8b26ddeb907e9c3c38555ca0715100b134df8c18df6da24。タグ文字列は classes5.dex / classes8.dex / classes9.dex に存在。

### 実機で要確認（未検証）
- ミューズ画面のステータス行で波形が声に追従すること（VoiceGate が閉じている間はレベルが来ず自動で消えること）。
- 合図音3種が初期状態で鳴ること、ダッシュボード設定タブからの切り替えが効くこと。
- 天気の場所ダイアログの見え方と保存。

## ミューズエコー全削除＋曜日目覚まし追加（2026-12-06、タグ 20261206-0553）

ユーザー指示（2026-12-06）: 「ミューズホーム関連から全てミューズエコーを削除&コードも削除」「声の機能も全部消す」。ページャーのミューズ枠は目覚ましアイコンに替え、曜日ごとに設定できる目覚まし機能を追加。

### 削除したもの（ネイティブ）
- パッケージごと削除: gadget/（145ファイル。GadgetService・ChatClient・Vosk ウェイクワード・WakeModel・VoiceRecorder/MicInput・SenseVoice・Hub・EchoBackup のミューズ部分・ペアリングQR一式・ガジェット側タイマー/アラーム）、ble/、protocol/、noise/、integrations/。
- ui/ は DashboardScreen・ArticleViewer・UpdateGate・SetupPhase・CollectVisible のみ残し全削除（MuseEchoApp・SetupPanel・MuseSettingsBridge・ミューズ画面一式）。
- :stt モジュール（SttService）と sherpa-onnx AAR（app/libs、約48MB）を削除。build.gradle.kts から Vosk・JNA・CameraX・ZXing・BouncyCastle の依存も削除（ダッシュボードのスマホアップロードQRはネイティブカメラを使わないため影響なし）。
- マニフェスト: GadgetService/SttService/ExportJobService の登録を削除。権限は RECORD_AUDIO・CAMERA・BLUETOOTH系・FOREGROUND_SERVICE系・POST_NOTIFICATIONS・SYSTEM_ALERT_WINDOW・WRITE_SETTINGS・ストレージ系を全て削除。残った権限は INTERNET・ACCESS_NETWORK_STATE・ACCESS_WIFI_STATE・WAKE_LOCK・REQUEST_INSTALL_PACKAGES・RECEIVE_BOOT_COMPLETED と、目覚まし用の SCHEDULE_EXACT_ALARM・USE_EXACT_ALARM のみ。MainActivity は LAUNCHER＋HOME＋DEFAULT（HOME ランチャーのまま）。
- 初回起動は SetupPhase を「ダッシュボード設定のみ」に正規化（PAIRING/MODELS の値は履歴として残し、保存済みの値は DONE 以外すべて DASHBOARD_SETTINGS に読み替える）。#setupcover はダッシュボード専用フローで従来どおり動作。

### 削除したもの（ダッシュボードページ）
- 聞き取り画面（scr-listen）、マイクボタン（#micbtn）、ライブ字幕（#capbox / __museLive）、ページャーのミューズボタン、設定パネルのミューズ設定タブ一式、MuseBridge のミューズ系メソッド全て、初回ウィザードの呼びかけ節。
- ページ側に残したもの: ダッシュ・音楽・ラジオ・設定の各画面、天気、ニュース、カレンダー、スライドショー、スマホからのアップロード。ニュースの読み上げボタン用の speak() は残置（テキスト読み上げはページの音声合成を使う既存機能のため）。

### 残したもの
- GitHub 自動更新一式（update/ パッケージ）。Echo 端末で自動更新しない 0509 のゲート（DeviceKind 判定）もそのまま。自動更新スイッチの保存先（SharedPreferences "museecho" の github_auto_update）は UpdatePrefs が同じファイル・同じキーで読むため、既存端末の設定は引き継がれる。
- ダッシュボード設定の保存（ページ localStorage）は無変更。PhoneUpload（スマホからのアップロード）、記事ビューアも無変更。

### 追加したもの（曜日目覚まし、パッケージ alarm/）
- AlarmSchedule（次の発火日時の純関数。曜日は月=0..日=6、今より strictly 後で最も近い候補）、AlarmStore（SharedPreferences "alarm" に曜日ごとの on/時刻を保存。既定は全曜日オフ・7:00）、AlarmScheduler（AlarmManager の単一予約。setExactAndAllowWhileIdle、正確なアラームが許可されていない場合は setAndAllowWhileIdle にフォールバック）、AlarmReceiver（発火→次を予約→音開始→MainActivity 起動）、AlarmSound（RingtoneManager TYPE_ALARM をループ再生。端末音が無い場合は AudioTrack で 880Hz のビープを合成）、AlarmRingState（ページへの発火通知）、AlarmBridge（ページからの getAlarmState/setDay/stopRinging）。
- 再予約のタイミング: 設定変更のたび、発火のたび、BOOT_COMPLETED / MY_PACKAGE_REPLACED（BootReceiver）。
- ページ側: ページャー4枠目が目覚ましアイコン（既存ページャーと同じ単色ストローク様式）になり、目覚まし画面（曜日7行×オン/オフ＋時刻ステッパー。ページに使える時刻入力部品が無いためリマインダー画面と同じステッパー方式）を開く。発火時はステージ最前面の全画面オーバーレイ（#alarmring、大きな「とめる」ボタン）が出る。

### ビルド・検証
- 単体テスト: runUnitTestsDirect で **36件全て合格**（削除したガジェット系テスト 603 件分が減り、新規は AlarmScheduleTest 8件・SetupPhaseTest 書き直し5件・DeviceKindTest 4件を含む）。変更前ベースラインは 639 件合格。
- ページ: minify.js 通過（トークン列一致を自己検証）、smoke.js **269 assertions 全て合格**（ページャーが4件ちょうど・目覚まし画面の存在・削除したブリッジへの参照が無いことを含む）。実レンダリング（Firefox ヘッドレス 960×480）でダッシュ画面と目覚まし画面を目視確認済み。
- ビルドタグ 20261206-0553、versionName 0.3.55 / versionCode 55、package com.yyoo.echoshow5muse、minSdk 26 / targetSdk 34、native-code arm64-v8a + armeabi-v7a。
- APK: MuseHome.apk **18,610,554 バイト**（前版 100,665,181 バイトから約82MB減）、SHA-256 `c84c04f50a1dfe4c0ffc349a64b4cc57563a3c2c18850c56350691184d5cfbfa`。

### 実機で要確認（未検証）
- 目覚ましの発火・音・全画面表示・「とめる」での停止、再起動後の再予約。
- 既存端末への上書きインストール後に、ダッシュボード設定と自動更新スイッチが引き継がれること。
- HOME ランチャーとして選択できること（本版で HOME カテゴリを明示。0509 の実 APK には LAUNCHER のみ入っていたため、合わせて報告済み）。
