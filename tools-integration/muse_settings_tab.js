
/* ===== ミューズエコー設定（ダッシュボード設定パネル内のタブ） =====
   統合版では MuseBridge 経由でネイティブのミューズエコー設定を読み書きする。
   画面切り替えはせず、このパネルの他のタブと同じ部品・色で描く。 */
var museState = null;

function mEsc(s){
  return String(s == null ? "" : s).replace(/&/g, "&amp;").replace(/</g, "&lt;")
    .replace(/>/g, "&gt;").replace(/"/g, "&quot;");
}
function mBridgeOk(){
  return !!(window.MuseBridge && MuseBridge.getMuseSettings);
}
function museFetch(){
  if (!mBridgeOk()) return null;
  try { return JSON.parse(MuseBridge.getMuseSettings()); } catch(e) { return null; }
}
function mSec(t){ return '<h3 class="psec">' + mEsc(t) + '</h3>'; }
function mNote(t){ return '<p class="note">' + mEsc(t) + '</p>'; }
function mChoices(key, options, selected){
  var h = '<div class="row" data-mchoices="' + key + '">';
  options.forEach(function(o){
    h += '<button type="button" data-v="' + mEsc(o.v) + '"' +
      (String(o.v) === String(selected) ? ' class="sel"' : '') + '>' + mEsc(o.label) + '</button>';
  });
  return h + '</div>';
}
function mToggle(key, label, desc, on){
  var h = '<label style="display:flex;gap:8px;align-items:center;font-size:13.5px;opacity:1">' +
    '<input type="checkbox" data-mtoggle="' + key + '"' + (on ? ' checked' : '') +
    ' style="width:auto;margin:0"> ' + mEsc(label) + '</label>';
  if (desc) h += '<p class="note" style="margin-top:2px">' + mEsc(desc) + '</p>';
  return h;
}
function mPrefSelect(lat, lon){
  var idx = prefIndexOf({ lat: lat, lon: lon });
  var h = '<label>都道府県（天気の場所は県庁所在地になります）<select data-mtext="weatherPref">';
  PREFS.forEach(function(p, i){ h += '<option' + (i === idx ? ' selected' : '') + '>' + mEsc(p[0]) + '</option>'; });
  return h + '</select></label>';
}
function mText(key, label, value, placeholder){
  return '<label>' + mEsc(label) + '<input data-mtext="' + key + '" value="' + mEsc(value) + '"' +
    (placeholder ? ' placeholder="' + mEsc(placeholder) + '"' : '') + '></label>';
}
function mSaveRow(key, label){
  return '<div class="row"><button type="button" data-msave="' + key + '">' + mEsc(label || "保存") +
    '</button></div><p class="note" id="ms-msg-' + key + '"></p>';
}
function mAct(action, label, target){
  return '<button type="button" data-mact="' + action + '"' +
    (target ? ' data-mtarget="' + target + '"' : '') + '>' + mEsc(label) + '</button>';
}
function mSetText(id, text){
  var el = document.getElementById(id);
  if (el) el.textContent = text == null ? "" : String(text);
}
function mOptFind(options, v){
  for (var i = 0; i < (options || []).length; i++) if (String(options[i].v) === String(v)) return options[i];
  return null;
}
var M_ENERGY = [
  { v: "0", label: "穏やか", desc: "穏やか: ゆっくり呼吸し、1時間に1回くらい何かします。" },
  { v: "0.25", label: "のんびり", desc: "のんびり: 30分に1回くらい何かします。" },
  { v: "0.5", label: "普通", desc: "普通: 20分に1回くらい何かします。" },
  { v: "0.75", label: "活発", desc: "活発: 呼吸が速く、10分ごとに何かします。" },
  { v: "1", label: "ハイテンション", desc: "ハイテンション: 跳ね回って、数分ごとに何かします。" }
];
function mEnergySel(x){
  var best = "0.5", bd = 9;
  M_ENERGY.forEach(function(e){
    var d = Math.abs(Number(e.v) - Number(x));
    if (d < bd) { bd = d; best = e.v; }
  });
  return best;
}
function mSensDesc(v, phrase){
  if (v === "LOW") return '近距離ではっきりした "' + phrase + '" が必要です。誤作動が一番少ないです。';
  if (v === "MEDIUM") return "部屋の向こうからでも聞き取ります。フレーズ全体をはっきり言う必要があります。既定におすすめです。";
  return "一番起きやすいです。小さな声や遠くの声、最後の単語だけでも反応します。誤作動は一番多いです。";
}

function museBuildHtml(s){
  var h = '<p class="note" id="ms-action-msg"></p>';
  /* 接続・ペアリング */
  h += mSec("接続");
  h += '<label>この Echo Show は ' + mEsc(s.bleName) + '（' + mEsc(s.nodeId) + '）です</label>';
  if (s.paired) {
    h += '<label style="color:#9fd8c9">ペアリング済み ✓ <span id="ms-link-text">' + mEsc(s.linkText) + '</span></label>';
    h += '<div class="row">' + mAct("reconnect", "再接続") +
      '<button type="button" data-mact="unpairAsk" data-mtarget="ms-pair-msg">ペアリング解除</button></div>';
    h += '<div class="row"><button type="button" id="ms-show-pair">トークンとペアリング…</button></div>';
  }
  h += '<p class="note" id="ms-pair-msg"></p>';
  h += '<div id="ms-pairbox"' + (s.paired ? ' style="display:none"' : '') + '>';
  h += mSec("1 · SDKトークン");
  if (s.hasToken) h += '<label style="color:#9fd8c9">保存済み ✓ 下で差し替えられます</label>';
  else h += '<label>gadgets.muse.ai → Account → SDK tokens で取得して、ここに貼ってください</label>';
  h += '<div class="row">' + mAct("openTokenPage", "トークンの取得ページを開く（gadgets.muse.ai）") + '</div>';
  h += mNote("開いたページで Account → SDK tokens を選ぶと、トークンを発行してコピーできます。コピーしたら、この画面に戻って下の欄に貼ってください。");
  h += mText("token", "SDKトークン", "", "mgst_…");
  h += mSaveRow("token");
  h += mSec("2 · Muse アプリとペアリング");
  h += '<label id="ms-pair-help">' + mEsc(s.pairHelp) + '</label>';
  h += '<p class="note" id="ms-ble-detail">' + mEsc(s.bleDetail) + '</p>';
  h += '<div class="row">';
  if (s.ble === "ADVERTISING" || s.ble === "CONNECTED") {
    h += mAct("cancelPair", "ペアリングを止める");
  } else if (s.bleSupported) {
    h += '<button type="button" data-mact="pair" data-mtarget="ms-pair-msg"' +
      (s.hasToken ? '' : ' disabled style="opacity:.45"') + '>' + (s.paired ? "もう一度ペアリング" : "ペアリング開始") + '</button>';
  }
  h += '</div></div>';
  /* 画面での名前 */
  h += mSec("画面での名前");
  h += mNote("画面であなたの Muse を何と呼ぶか。Muse 自身も設定できます（display.set_profile）。");
  h += mText("museName", "名前", s.museName);
  h += mSaveRow("museName");
  /* ノートPC連携 */
  h += mSec("ノートPC連携");
  h += mNote(s.hasLaptopToken
    ? "設定済み ✓  Muse がノートPCのショートカットを実行できます。"
    : "Muse が Sofa のコーディングモードで使うノートPCのショートカットを実行できるようにします。ノートPCの ~/.config/sofa-laptop-companion/token のトークンを貼ってください。");
  h += mText("laptopHost", "ホスト:ポート", s.laptopHost);
  h += mText("laptopToken", "トークン", "");
  h += mSaveRow("laptop");
  /* クイックアクション */
  h += mSec("クイックアクション");
  h += mNote("ホーム画面のボタンです。各ボタンは " + s.museName + " にお願いを送ります。" + s.museName + " 側からも変更できます。");
  h += '<div class="grows">';
  s.quickActions.forEach(function(a, i){
    h += '<div class="grow"><input data-qa-label="' + i + '" value="' + mEsc(a.label) +
      '" placeholder="ボタン" style="flex:0 0 130px"><input data-qa-prompt="' + i + '" value="' +
      mEsc(a.prompt) + '" placeholder="お願い"></div>';
  });
  h += '</div>';
  h += '<div class="row"><button type="button" data-msave="quickActions">保存</button>' +
    '<button type="button" data-mqa-reset="1">既定に戻す</button></div><p class="note" id="ms-msg-quickActions"></p>';
  /* 時計の文字盤 */
  h += mSec("時計の文字盤");
  h += mChoices("clockFace", s.clockFaces, s.clockFace);
  /* フォトフレーム */
  h += mSec("フォトフレーム");
  h += mNote(s.photoCount === 0
    ? "まだ写真がありません。ノートPCの「Pictures/Echo Frame」に画像を入れると（Syncthing が 15分以内に運んできます）、または " + s.museName + " が追加できます（frame.add）。"
    : "写真 " + s.photoCount + " 枚。Echo がこの時間だけ何もなければ始まり、タップで終わります。ノートPCの「Pictures/Echo Frame」フォルダの新しい画像は自動で届きます。");
  h += '<label>スライドショー時計</label>';
  h += mChoices("frameClock", s.frameClocks, s.frameClock);
  h += '<div class="row">' + mAct("syncPhotos", "今すぐ写真を同期", "ms-sync-msg") + '</div>';
  h += '<p class="note" id="ms-sync-msg"></p>';
  h += '<label>何もなければ始まるまでの時間</label>';
  h += mChoices("frameDelayMin",
    [{v:"0",label:"オフ"},{v:"2",label:"2分"},{v:"5",label:"5分"},{v:"15",label:"15分"},{v:"30",label:"30分"}],
    String(s.frameDelayMin));
  /* 音声 */
  h += mSec("音声");
  h += '<p class="note" id="ms-voice-status">' + mEsc(s.voiceStatus) + '</p>';
  h += '<label>読み上げエンジン</label>';
  h += mChoices("ttsEngine", s.ttsEngineOptions, s.ttsEngine);
  h += mNote("自動は、日本語のシステム音声があるときはそれを使い、無いときは内蔵の声（MeloTTS）で読み上げます。内蔵の声は、端末に日本語の音声が無くても読み上げられます。");
  if (!s.systemJapanese && !s.builtinModel) {
    h += mNote("この端末には日本語の読み上げ音声がありません。このままでは Muse の返事は字幕だけで、声は出ません。内蔵モデルはネイティブ設定（ミューズエコー画面の設定）からダウンロードできます。");
  }
  if (s.ttsEngine !== "SYSTEM" || (!s.systemJapanese && !s.builtinModel)) {
    h += '<label>内蔵の声</label>';
    h += mChoices("builtinVoice", s.builtinVoiceOptions, s.builtinVoice);
    h += mNote(s.builtinModel ? "内蔵モデル：あり" : "内蔵モデル：なし（ネイティブ設定からダウンロードしてください）");
    h += '<label>内蔵音声の音量ブースト</label>';
    h += mChoices("ttsBuiltinBoost",
      [{v:"1",label:"なし"},{v:"1.5",label:"1.5倍"},{v:"2",label:"2倍"},{v:"3",label:"3倍"}],
      String(s.ttsBuiltinBoost));
    h += mToggle("ttsNormalize", "内蔵音声の音量をそろえる", "文ごとに音量が上下しないよう、文の音量を平均に寄せます", s.ttsNormalize);
    h += mToggle("ttsClarity", "内蔵音声をはっきりさせる", "高い音を少し強めて、声を聞き取りやすくします", s.ttsClarity);
    h += mToggle("ttsFastMode", "内蔵音声の高速モード", "速さ優先で合成します（声が少し速くなります）。遅い端末で返事が遅いときに", s.ttsFastMode);
    h += mToggle("ttsPreload", "内蔵の声を先読みする", "起動時に内蔵の声を読み込んで、最初の返事を速くします（メモリを使います）", s.ttsPreload);
  }
  h += '<label>読み上げの声</label>';
  if (s.ttsVoices && s.ttsVoices.length > 1) {
    h += mChoices("ttsVoice", s.ttsVoices, s.ttsVoice);
  } else {
    h += mNote("音声エンジンの準備ができてから、声を選べます（今は自動）。");
  }
  h += '<label>読み上げの速さ</label>';
  h += mChoices("ttsRate",
    [{v:"0.75",label:"0.75倍"},{v:"1",label:"1.0倍（普通）"},{v:"1.25",label:"1.25倍"},{v:"1.5",label:"1.5倍"}],
    String(s.ttsRate));
  h += '<label>システムの声の速さ</label>';
  h += mChoices("ttsRateSystem",
    [{v:"0.75",label:"0.75倍"},{v:"1",label:"1.0倍（普通）"},{v:"1.25",label:"1.25倍"},{v:"1.5",label:"1.5倍"}],
    String(s.ttsRateSystem));
  h += '<label>内蔵音声の速さ</label>';
  h += mChoices("ttsRateBuiltin",
    [{v:"0.75",label:"0.75倍"},{v:"1",label:"1.0倍（普通）"},{v:"1.25",label:"1.25倍"},{v:"1.5",label:"1.5倍"}],
    String(s.ttsRateBuiltin));
  h += '<label>読み上げの声の高さ（システムの声のみ）</label>';
  h += mChoices("ttsPitch",
    [{v:"0.5",label:"0.5倍（低い）"},{v:"0.75",label:"0.75倍"},{v:"1",label:"1.0倍（普通）"},{v:"1.25",label:"1.25倍"},{v:"1.5",label:"1.5倍（高い）"}],
    String(s.ttsPitch));
  h += '<label>声の雰囲気プリセット</label>';
  h += mChoices("voiceMood", s.voiceMoodOptions, s.voiceMood);
  h += mNote("速さと高さをまとめて変えます。あとから上の速さ・高さで細かく調整もできます。");
  h += '<label>文の間の間</label>';
  h += mChoices("ttsSentencePauseMs",
    [{v:"0",label:"なし"},{v:"300",label:"短い（0.3秒）"},{v:"600",label:"普通（0.6秒）"},{v:"1000",label:"長い（1秒）"}],
    String(s.ttsSentencePauseMs));
  h += '<div class="row">' + mAct("testSpeak", "試しに読み上げる", "ms-test-msg") + '</div>';
  h += '<p class="note" id="ms-test-msg"></p>';
  /* 静止 */
  h += mSec("静止");
  h += '<p class="note" id="ms-still-line">' + mEsc(s.stillOn
    ? s.stillText
    : s.blobCalled + " と友だちは、待機中に呼吸したり漂ったりそわそわします。しばらく止める:") + '</p>';
  h += mChoices("stillMin",
    [{v:"0",label:"オフ"},{v:"30",label:"30分"},{v:"60",label:"1時間"},{v:"120",label:"2時間"},{v:"-1",label:"自分でオフにするまで"}],
    s.stillOn ? "" : "0");
  /* 元気 */
  h += mSec(s.blobCalled + "の元気");
  h += mChoices("blobEnergy", M_ENERGY, mEnergySel(s.blobEnergy));
  var eSel = mOptFind(M_ENERGY, mEnergySel(s.blobEnergy));
  h += '<p class="note" id="ms-energy-note">' + mEsc(eSel ? eSel.desc : "") + '</p>';
  h += mToggle("blobSounds", s.blobCalled + "の音", "跳ねたり、あくびしたり、喜んだりするときの小さな音。おやすみ時間と会話中は鳴りません。", s.blobSounds);
  /* ウェイクワードの感度 */
  h += mSec("ウェイクワードの感度");
  h += mChoices("wakeSensitivity", s.wakeSensitivities, s.wakeSensitivity);
  h += '<p class="note" id="ms-sens-note">' + mEsc(mSensDesc(s.wakeSensitivity, s.wakePhrase)) + '</p>';
  /* ウェイクワード */
  h += mSec("ウェイクワード");
  h += mChoices("wakePhrase", s.wakePresets.map(function(p){ return { v: p, label: '"' + p + '"' }; }), s.wakePhrase);
  h += mNote(s.wakeModel
    ? "フレーズを言ってから話しかけてください。話し終わると送信されます。認識は Echo 上でオフラインで行います。"
    : "オフライン音声モデルがまだ Echo に入っていません。");
  h += mNote("フレーズは自由に変えられますが、Vosk日本語モデルの語彙に無い単語は検出できません。「ミューズ」だけでも使えますが、会話やテレビの音で誤作動しやすくなります。");
  h += mText("wakePhraseText", "フレーズ", s.wakePhrase);
  h += mToggle("wakeEnabled", "ウェイクワードを有効にする", "", s.wakeEnabled);
  h += '<div class="row"><button type="button" data-msave="wakePhrase">このフレーズを使う</button></div>';
  h += '<p class="note" id="ms-wake-msg"></p>';
  h += mText("wakePhrase2Text", "フレーズ2（任意）", s.wakePhrase2);
  h += mNote("2つ目のフレーズも登録できます。どちらを言っても反応します。空欄にすると1つだけになります。");
  h += '<div class="row"><button type="button" data-msave="wakePhrase2">フレーズ2を使う</button></div>';
  h += mToggle("wakeAutoSensitivity", "感度を自動で合わせる", "起動してしばらく経つと、部屋の静かさに合わせて感度を自動で選びます（静かな部屋では敏感に、騒がしい部屋では厳しめに）", s.wakeAutoSensitivity);
  h += mToggle("wakeLowMemory", "省メモリモード", "メモリの少ない端末向けに、聞き取りのメモリ使用を抑えます。再開した直後の反応が少し遅くなります", s.wakeLowMemory);
  /* 動作 */
  h += mSec("動作");
  h += mToggle("speakReplies", "Muse の返事を読み上げる", "読み上げエンジンが必要です（例: F-Droid の RHVoice）", s.speakReplies);
  h += '<label>字幕の大きさ</label>';
  h += mChoices("captionSize",
    [{v:"0.85",label:"小"},{v:"1",label:"中"},{v:"1.3",label:"大"}],
    String(s.captionSize));
  h += mToggle("comeToFront", "前面に出る", "Muse が何か表示したら他のアプリより前に出て、1分何もなければ戻ります", s.comeToFront);
  h += mToggle("autoBrightness", "明るさ自動調整", "部屋の明るさに合わせます。暗い所では暗く、明るい所では明るく", s.autoBrightness);
  h += mToggle("guestMode", "ゲストモード", "予定・メモ・履歴・リマインダーを4時間隠します（上の目のボタンでも同じ）", s.guestOn);
  h += mToggle("laptopNotifications", "ノートPCの通知", "ノートPCの通知を小さく表示します（おやすみ時間とゲストモードでは表示しません）", s.laptopNotifications);
  if (s.laptopNotifications) {
    if (!s.laptopApps.length) h += mNote("ノートPCが通知を送るとアプリがここに表示されます。不要なものはオフにしてください。");
    s.laptopApps.forEach(function(a){
      h += '<label style="display:flex;gap:8px;align-items:center;font-size:13.5px;opacity:1">' +
        '<input type="checkbox" data-mtoggle="laptopApp" data-app="' + mEsc(a.name) + '"' +
        (a.on ? ' checked' : '') + ' style="width:auto;margin:0"> ' + mEsc(a.name) + '</label>';
    });
  }
  h += mNote("Change all of this from the laptop too: open http://" + s.hubHost + "/settings");
  h += mToggle("returnToFront", "前面を保つ", "他のアプリ（やうっかりタップ）で画面が変わっても、1分で戻ります", s.returnToFront);
  h += mToggle("followUp", "続けて聞き取り", s.museName + " が答えた後、数秒間はウェイクワードなしで返事を聞き取ります", s.followUp);
  h += mToggle("showMuseInitiated", s.museName + " からのメッセージ", "リマインダーのように " + s.museName + " が自分から送るものを表示して読み上げます", s.showMuseInitiated);
  h += mToggle("showServerPill", "サーバー状態の表示", "接続表示の隣に Latitude の状態を表示します", s.showServerPill);
  h += mToggle("showGadgetAlerts", "ガジェット通知", "他のガジェット（サーバー）からのメッセージと " + s.museName + " の答えを知らせます", s.showGadgetAlerts);
  h += mToggle("morningBrief", "朝のブリーフィング", "おやすみ時間が終わって最初の \"" + s.wakePhrase + "\" で、天気・今日の予定・サーバー状態を伝えます（太陽アイコンのタップでも）", s.morningBrief);
  h += mToggle("bargeIn", "読み上げ中の割り込み", "読み上げ中に「ストップ」や呼びかけで止めて、そのまま聞き取りを始めます", s.bargeIn);
  h += mToggle("ttsAutoVolume", "周囲の騒がしさで音量を自動調整", "静かな部屋では読み上げを少し小さくし、騒がしい部屋では通常の音量にします", s.ttsAutoVolume);
  h += '<label>タイマーとアラームの音量</label>';
  h += mChoices("timerVolume",
    [{v:"0.25",label:"25%"},{v:"0.5",label:"50%"},{v:"0.75",label:"75%"},{v:"1",label:"100%"}],
    String(s.timerVolume));
  h += mToggle("timerCountdownVoice", "タイマーの最後を声でカウントダウン", "タイマーが終わる3秒前から「三、二、一」と声で数えます（おやすみ時間中は数えません）", s.timerCountdownVoice);
  /* 天気の場所 */
  h += mSec("天気の場所");
  h += mPrefSelect(s.weatherLat, s.weatherLon);
  h += mSaveRow("weather");
  /* アップデート */
  h += mSec("アップデート");
  h += mNote("新しいビルドは Latitude の echo-hub から来ます。インストールのたびに Android が確認します。これはバージョン " + s.versionName + " です。");
  h += mText("hubHost", "echo-hub", s.hubHost);
  h += '<div class="row"><button type="button" data-msave="hubCheck">今すぐ確認</button>' +
    (s.pendingUpdate ? mAct("installUpdate", "インストール", "ms-update-msg") : '') + '</div>';
  h += '<p class="note" id="ms-update-msg">' +
    (s.pendingUpdate ? "新しいバージョン " + mEsc(s.pendingUpdate) + " があります。" : '') + '</p>';
  /* バックアップ */
  h += mSec("バックアップ");
  if (s.lastBackupMs) {
    var bd = new Date(s.lastBackupMs);
    h += mNote("毎晩 Latitude にバックアップしています。最終: " + (bd.getMonth() + 1) + "月" + bd.getDate() +
      "日（" + "日月火水木金土"[bd.getDay()] + "）" + bd.getHours() + ":" + ("0" + bd.getMinutes()).slice(-2));
  } else {
    h += mNote("設定・ペアリング・メモなどを毎晩（午前3時ごろ）Latitude にバックアップします。まだバックアップがありません。");
  }
  h += '<div class="row">' + mAct("backupNow", "今すぐバックアップ", "ms-backup-msg") +
    '<button type="button" data-mact="restoreAsk">バックアップから復元…</button></div>';
  h += '<div id="ms-restore-confirm" style="display:none">' +
    mNote("この Echo の設定・ペアリング・メモを、Latitude の最新バックアップで置き換えますか？アプリが再起動します。") +
    '<div class="row">' + mAct("restoreBackup", "復元", "ms-backup-msg") +
    '<button type="button" data-mact="restoreCancel">キャンセル</button></div></div>';
  h += '<p class="note" id="ms-backup-msg"></p>';
  h += '<label>設定の自動書き出し</label>';
  h += mChoices("autoExportFreq", s.autoExportFreqOptions, s.autoExportFreq);
  h += '<label>自動書き出しの保持件数</label>';
  h += mChoices("autoExportKeep",
    [{v:"3",label:"3件"},{v:"5",label:"5件"},{v:"10",label:"10件"},{v:"20",label:"20件"}],
    String(s.autoExportKeep));
  h += mToggle("autoRestartWeekly", "週に1回の自動再起動", "おやすみ時間中に、1週間以上動いていたら自動で再起動します", s.autoRestartWeekly);
  h += mNote(s.autoExportFolderSet
    ? (s.autoExportLastMs ? "前回の自動書き出し: " + new Date(s.autoExportLastMs).toLocaleString("ja-JP") : "保存先フォルダは設定済みです。")
    : "保存先フォルダはネイティブ設定（ミューズエコー画面の設定）の「自動書き出し」で選んでください。");
  /* テーマ・背景 */
  h += mSec("テーマ");
  h += mChoices("theme", s.themes, s.theme);
  h += mSec("背景");
  h += mChoices("background", s.backgrounds, s.background);
  h += '<p class="note" id="ms-bg-blurb">' + mEsc(s.backgroundBlurb) + '</p>';
  if (s.theme === "LAPTOP_COLOURS" || s.background === "LAPTOP_WALLPAPER") {
    h += mNote("ノートPCは muse-echo リポジトリの tools/desktop-sync でこれらを送ります（そこの install.sh）。");
  }
  /* ページ */
  h += mSec("ページ");
  h += mNote("時計からスワイプして行くページです。↑ ↓ で並び替え、オフにすると隠れます。");
  s.pages.forEach(function(pg, i){
    h += '<div class="nset-row"><span style="flex:none;width:2em">' + (i + 1) + '.</span>' +
      '<span style="flex:1">' + mEsc(pg.label) + '</span>' +
      '<button type="button" data-mpage-up="' + mEsc(pg.name) + '"' + (i === 0 ? ' disabled' : '') + '>↑</button>' +
      '<button type="button" data-mpage-down="' + mEsc(pg.name) + '"' + (i === s.pages.length - 1 ? ' disabled' : '') + '>↓</button>' +
      '<label style="margin:0;display:flex;align-items:center;gap:4px;font-size:12.5px">' +
      '<input type="checkbox" data-mpage-vis="' + mEsc(pg.name) + '"' + (pg.hidden ? '' : ' checked') +
      ' style="width:auto;margin:0">表示</label></div>';
  });
  /* ホームと部屋 */
  h += mSec("ホームと部屋");
  h += mText("blobName", s.blobName ? "名前" : "ブロブの名前", s.blobName);
  h += mSaveRow("blobName");
  if (!s.blobName) h += mNote("空のままだと、" + s.museName + " がそのうち名前を決めます。");
  h += mToggle("roomSense", "部屋の明るさ感知", "夜に電気が消えると Echo が眠ります。朝に電気がつくと " + s.blobCalled + " が起きます。", s.roomSense);
  h += mToggle("diary", s.blobCalled + "の日記", "毎晩 " + s.museName + " が " + s.blobCalled + " の一日を書きます", s.diary);
  h += mToggle("dailyThing", "今日のひとこと", "毎朝、小さな看板に言葉・豆知識・歴史のひとつ", s.dailyThing);
  h += mToggle("blobRoom", s.blobCalled + "の部屋", "週を重ねて集めたものが、後ろに薄く描かれます", s.blobRoom);
  h += mToggle("blobFriend", "友だちの訪問", "友だちがおしゃべりやゲーム、昼寝に立ち寄ります", s.blobFriend);
  h += mToggle("laptopBreak", "ノートPCの休憩", "ノートPCを2時間使うと声かけ、夜更けには切り上げのヒント", s.laptopBreak);
  h += mToggle("warmEvenings", "夕方の暖色", "日没から日の出まで画面が少し暖かい色になります", s.warmEvenings);
  h += mToggle("dayNightLook", "昼と夜の見た目", "明るい部屋では軽やかに、暗い部屋では深くまぶしさ控えめに（光センサーから）", s.dayNightLook);
  h += mToggle("ambience", "雰囲気", "昼は薄い塵、夕方はホタル、冬は雪", s.ambience);
  h += mToggle("weatherAccents", "天気の色", "雨では青く、晴れでは金色に、雪では冷たい白にアクセントが寄ります", s.weatherAccents);
  h += mToggle("uiSounds", "UI の音", "柔らかいクリック、ページ間の風の音、カードのチャイム（おやすみ時間は鳴りません）", s.uiSounds);
  h += mToggle("thinkingCue", "考え中の合図音", "返事を待っている間に短い音で知らせます（おやすみ時間は鳴りません）", s.thinkingCue);
  h += mToggle("errorCue", "エラーの合図音", "エラーが記録されたときに短い音で知らせます（おやすみ時間は鳴りません）", s.errorCue);
  h += mToggle("pairingCue", "ペアリング完了の合図音", "ペアリングが終わったときに音で知らせます（おやすみ時間は鳴りません）", s.pairingCue);
  h += mToggle("bedtimeHint", "就寝リマインダー", "普段電気が消える時間を覚え、それよりずっと遅くまで起きていると声をかけます", s.bedtimeHint);
  h += mNote("おかえり機能: ノートPCの設定ページ（http://" + s.hubHost + "/settings）でスマホを選んでください。");
  /* 健康リマインダー */
  h += mSec("健康リマインダー");
  h += mToggle("wellnessWater", "水を飲む", "1時間ごと", s.wellnessWater);
  h += mToggle("wellnessStretch", "立って伸びをする", "50分ごと", s.wellnessStretch);
  h += mToggle("wellnessEyes", "目を休める", "20分ごと（20秒間、遠くを見る）", s.wellnessEyes);
  h += mNote(s.wellnessStart + "時から " + s.wellnessEnd + "時まで。" + s.blobCalled + " からの吹き出しのみで、読み上げません。");
  h += mChoices("wellnessStart",
    [{v:"8",label:"8 時から"},{v:"9",label:"9 時から"},{v:"10",label:"10 時から"},{v:"12",label:"12 時から"}],
    String(s.wellnessStart));
  h += mChoices("wellnessEnd",
    [{v:"17",label:"17 時まで"},{v:"19",label:"19 時まで"},{v:"21",label:"21 時まで"},{v:"23",label:"23 時まで"}],
    String(s.wellnessEnd));
  /* 夜間画面 */
  h += mSec("夜間画面");
  h += mChoices("nightScene", s.nightScenes, s.nightScene);
  h += '<p class="note" id="ms-night-blurb">' + mEsc(s.nightBlurb) + '。夜に画面が眠っている間の表示です。タップで起きます。</p>';
  /* おやすみ時間 */
  h += mSec("おやすみ時間");
  h += mNote("ウェイクワードなし、読み上げなし、画面は暗く、タイマーの音は小さく。アラームは鳴ります。");
  h += mText("quietStart", "開始", s.quietStart);
  h += mText("quietEnd", "終了", s.quietEnd);
  h += mText("quietStartWeekend", "週末の開始", s.quietStartWeekend);
  h += mText("quietEndWeekend", "週末の終了", s.quietEndWeekend);
  h += mNote("週末（土・日）は別の時間にできます。空欄なら平日と同じです。上の「保存」で一緒に保存されます。");
  h += mSaveRow("quietTimes");
  h += mToggle("quietEnabled", "おやすみ時間を有効にする", "", s.quietEnabled);
  h += mToggle("quietDim", "おやすみ時間中は画面を暗くする", "おやすみ時間に入ると画面の明るさを約15%に下げ、終わると元の明るさに戻します", s.quietDim);
  h += '<label>おやすみ時間中、何も操作がなければ画面をオフにするまでの時間:</label>';
  h += mChoices("nightOffMin",
    [{v:"0",label:"しない（暗くするだけ）"},{v:"2",label:"2分"},{v:"5",label:"5分"},{v:"15",label:"15分"}],
    String(s.nightOffMin));
  /* ログ */
  h += mSec("ログ");
  h += '<div id="ms-log" style="font-family:monospace;font-size:11.5px;line-height:1.6;opacity:.85;white-space:pre-wrap;word-break:break-all">' +
    s.log.map(mEsc).join("<br>") + '</div>';
  return h;
}

function museRender(){
  var box = document.getElementById("muse-settings");
  if (!box) return;
  if (!mBridgeOk()) {
    box.innerHTML = '<p class="note">この画面は統合版アプリでのみ使えます。</p>';
    return;
  }
  var s = museFetch();
  if (!s) {
    box.innerHTML = '<p class="note">読み込めませんでした。</p>';
    return;
  }
  museState = s;
  box.innerHTML = museBuildHtml(s);
}

function mInput(key){
  return document.querySelector('[data-mtext="' + key + '"]');
}
function mMsg(key, msg){
  mSetText("ms-msg-" + key, msg || "保存しました");
}

var museBoxEl = document.getElementById("muse-settings");
museBoxEl.addEventListener("click", function(ev){
  var t = ev.target;
  if (!t || !t.getAttribute) return;
  /* ページの並び替え */
  var up = t.getAttribute("data-mpage-up"), down = t.getAttribute("data-mpage-down");
  if (up || down) {
    MuseBridge.setMuseSetting("pageMove",
      JSON.stringify({ name: up || down, dir: up ? -1 : 1 }));
    museRender();
    return;
  }
  if (t.id === "ms-show-pair") {
    var pb = document.getElementById("ms-pairbox");
    if (pb) pb.style.display = (pb.style.display === "none") ? "" : "none";
    return;
  }
  if (t.getAttribute("data-mqa-reset")) {
    if (museState) {
      museState.qaDefaults.forEach(function(a, i){
        var l = document.querySelector('[data-qa-label="' + i + '"]');
        var p = document.querySelector('[data-qa-prompt="' + i + '"]');
        if (l) l.value = a.label;
        if (p) p.value = a.prompt;
      });
      mSetText("ms-msg-quickActions", "既定に戻しました。保存すると確定します");
    }
    return;
  }
  /* 選択肢 */
  var row = t.parentNode;
  if (t.tagName === "BUTTON" && row && row.getAttribute && row.getAttribute("data-mchoices")) {
    var key = row.getAttribute("data-mchoices");
    var v = t.getAttribute("data-v");
    var msg = MuseBridge.setMuseSetting(key, v);
    var btns = row.querySelectorAll("button");
    for (var i = 0; i < btns.length; i++) btns[i].classList.toggle("sel", btns[i] === t);
    if (key === "wakeSensitivity") mSetText("ms-sens-note", mSensDesc(v, mInput("wakePhraseText") ? mInput("wakePhraseText").value : ""));
    if (key === "wakePhrase") { var wi = mInput("wakePhraseText"); if (wi) wi.value = v; if (msg) mSetText("ms-wake-msg", msg); }
    if (key === "background") { var bo = museState && mOptFind(museState.backgrounds, v); if (bo) mSetText("ms-bg-blurb", bo.blurb); }
    if (key === "nightScene") { var no = museState && mOptFind(museState.nightScenes, v); if (no) mSetText("ms-night-blurb", no.blurb + "。夜に画面が眠っている間の表示です。タップで起きます。"); }
    if (key === "blobEnergy") { var eo = mOptFind(M_ENERGY, v); if (eo) mSetText("ms-energy-note", eo.desc); }
    if (key === "stillMin") setTimeout(musePollOnce, 400);
    return;
  }
  /* 保存ボタン */
  var saveKey = t.getAttribute("data-msave");
  if (saveKey) {
    var msg2 = "";
    if (saveKey === "token") {
      msg2 = MuseBridge.setMuseSetting("token", mInput("token").value);
      if (msg2 === "保存しました") { mInput("token").value = ""; setTimeout(museRender, 400); }
      mMsg("token", msg2);
    } else if (saveKey === "museName") {
      mMsg("museName", MuseBridge.setMuseSetting("museName", mInput("museName").value));
    } else if (saveKey === "blobName") {
      mMsg("blobName", MuseBridge.setMuseSetting("blobName", mInput("blobName").value));
    } else if (saveKey === "laptop") {
      mMsg("laptop", MuseBridge.setMuseSetting("laptop", JSON.stringify({
        host: mInput("laptopHost").value, token: mInput("laptopToken").value })));
      mInput("laptopToken").value = "";
    } else if (saveKey === "quickActions") {
      var list = [];
      for (var qi = 0; qi < 4; qi++) {
        list.push({
          label: document.querySelector('[data-qa-label="' + qi + '"]').value,
          prompt: document.querySelector('[data-qa-prompt="' + qi + '"]').value });
      }
      mMsg("quickActions", MuseBridge.setMuseSetting("quickActions", JSON.stringify(list)));
    } else if (saveKey === "weather") {
      var _ps = document.querySelector('[data-mtext="weatherPref"]');
      var _pv = PREFS[_ps ? _ps.selectedIndex : 12] || PREFS[12];
      mMsg("weather", MuseBridge.setMuseSetting("weather", JSON.stringify({
        lat: String(_pv[1]), lon: String(_pv[2]) })));
    } else if (saveKey === "quietTimes") {
      mMsg("quietTimes", MuseBridge.setMuseSetting("quietTimes", JSON.stringify({
        start: mInput("quietStart").value, end: mInput("quietEnd").value,
        startWeekend: mInput("quietStartWeekend").value, endWeekend: mInput("quietEndWeekend").value })));
    } else if (saveKey === "hubCheck") {
      MuseBridge.setMuseSetting("hubHost", mInput("hubHost").value);
      mSetText("ms-update-msg", "確認中…");
      mSetText("ms-update-msg", MuseBridge.museAction("checkUpdate", ""));
      setTimeout(museRender, 400);
    } else if (saveKey === "wakePhrase") {
      var wm = MuseBridge.setMuseSetting("wakePhrase", mInput("wakePhraseText").value);
      mSetText("ms-wake-msg", wm || "保存しました");
    } else if (saveKey === "wakePhrase2") {
      var wm2 = MuseBridge.setMuseSetting("wakePhrase2", mInput("wakePhrase2Text").value);
      mSetText("ms-wake-msg", wm2 || "保存しました");
    }
    return;
  }
  /* アクション */
  var act = t.getAttribute("data-mact");
  if (act) {
    if (act === "unpairAsk") {
      t.textContent = "本当に解除する";
      t.setAttribute("data-mact", "unpair");
      return;
    }
    if (act === "restoreAsk") {
      var rc = document.getElementById("ms-restore-confirm");
      if (rc) rc.style.display = "";
      return;
    }
    if (act === "restoreCancel") {
      var rc2 = document.getElementById("ms-restore-confirm");
      if (rc2) rc2.style.display = "none";
      return;
    }
    var arg = "";
    var target = t.getAttribute("data-mtarget");
    if (target) mSetText(target, "…");
    var res = MuseBridge.museAction(act, arg);
    if (target) mSetText(target, res);
    if (act === "pair" || act === "cancelPair" || act === "unpair" || act === "reconnect") {
      setTimeout(museRender, 700);
    }
    return;
  }
});
museBoxEl.addEventListener("change", function(ev){
  var t = ev.target;
  if (!t || !t.getAttribute) return;
  var vis = t.getAttribute("data-mpage-vis");
  if (vis) {
    MuseBridge.setMuseSetting("pageHidden",
      JSON.stringify({ name: vis, hidden: !t.checked }));
    return;
  }
  var key = t.getAttribute("data-mtoggle");
  if (!key) return;
  if (key === "guestMode") {
    MuseBridge.setMuseSetting("guestMode", t.checked ? "4" : "0");
  } else if (key === "laptopApp") {
    MuseBridge.setMuseSetting("laptopApp",
      JSON.stringify({ app: t.getAttribute("data-app"), on: t.checked }));
  } else if (key === "wakeEnabled") {
    var wm = MuseBridge.setMuseSetting("wakeEnabled", t.checked ? "1" : "0");
    if (wm) mSetText("ms-wake-msg", wm);
  } else {
    MuseBridge.setMuseSetting(key, t.checked ? "1" : "0");
  }
});

/* 状態表示だけを定期更新（入力中の欄は壊さない） */
function musePollOnce(){
  if (!museState) return;
  var s = museFetch();
  if (!s) return;
  if (s.paired !== museState.paired || s.hasToken !== museState.hasToken ||
      (s.pendingUpdate || "") !== (museState.pendingUpdate || "")) {
    var ae = document.activeElement;
    if (!(ae && museBoxEl.contains(ae) && ae.tagName === "INPUT")) museRender();
    return;
  }
  museState = s;
  mSetText("ms-link-text", s.linkText);
  mSetText("ms-ble-detail", s.bleDetail);
  mSetText("ms-voice-status", s.voiceStatus);
  if (s.actionMessage) mSetText("ms-action-msg", s.actionMessage);
  var log = document.getElementById("ms-log");
  if (log) log.innerHTML = s.log.map(mEsc).join("<br>");
}
setInterval(function(){
  var tab = document.getElementById("tab-muse");
  if (!tab || tab.style.display === "none") return;
  if (!document.getElementById("panel").classList.contains("on")) return;
  musePollOnce();
}, 3000);
/* ===== 初回設定（統合版の初回起動フェーズ0） =====
   ネイティブが window.__openMuseFirstRun() を呼ぶと、設定パネルを
   ミューズエコー設定だけの初回モードで開く。見出しは「ミューズエコーの設定」、
   タブ列（ホーム/音楽/ラジオ/聞き取り/ミューズエコー）は出さない。
   下の「保存して閉じる」「閉じる」は通常の保存処理ではなく初回の閉じ処理に
   横取りされ、閉じたら MuseBridge.onFirstRunMuseClosed() でネイティブへ
   知らせる（ネイティブは次にダッシュボードの設定を開く）。 */
var museFirstRun = false;
window.__openMuseFirstRun = function(){
  if (museFirstRun || window.__museFirstRunDone) return "done";
  var panel = document.getElementById("panel");
  var gear = document.getElementById("gear");
  if (!panel || !gear || typeof showSetTab !== "function") return "wait";
  /* ページ自身の初回ウィザードが前面に出ていたら退ける（順番はミューズ設定が先） */
  var wiz = document.getElementById("wizard");
  if (wiz && wiz.classList.contains("on")) closeWizard();
  gear.click();
  museFirstRun = true;
  window.__museFirstRunDone = true;
  var h2 = panel.getElementsByTagName("h2")[0];
  if (h2) h2.textContent = "ミューズエコーの設定";
  var tabs = document.getElementById("set-tabs");
  if (tabs) tabs.style.display = "none";
  var wz = document.getElementById("btn-wizard");
  if (wz) wz.style.display = "none";
  showSetTab("muse");
  return "done";
};
/* 「保存して閉じる」用: 入力欄に残っている未保存の値を、通常の保存と同じ経路で書き込む */
function museCommitPending(){
  if (!museState || !mBridgeOk()) return;
  var v;
  var tk = mInput("token");
  if (tk && tk.value.trim()) MuseBridge.setMuseSetting("token", tk.value);
  v = mInput("museName");
  if (v && v.value !== museState.museName) MuseBridge.setMuseSetting("museName", v.value);
  v = mInput("blobName");
  if (v && v.value !== museState.blobName) MuseBridge.setMuseSetting("blobName", v.value);
  var lh = mInput("laptopHost"), lt = mInput("laptopToken");
  if ((lh && lh.value !== museState.laptopHost) || (lt && lt.value.trim())) {
    MuseBridge.setMuseSetting("laptop", JSON.stringify({
      host: lh ? lh.value : "", token: lt ? lt.value : "" }));
  }
  var _ps2 = document.querySelector('[data-mtext="weatherPref"]');
  if (_ps2) {
    var _pv2 = PREFS[_ps2.selectedIndex] || PREFS[12];
    if (String(_pv2[1]) !== museState.weatherLat || String(_pv2[2]) !== museState.weatherLon) {
      MuseBridge.setMuseSetting("weather", JSON.stringify({
        lat: String(_pv2[1]), lon: String(_pv2[2]) }));
    }
  }
  var qs = mInput("quietStart"), qe = mInput("quietEnd");
  var qsw = mInput("quietStartWeekend"), qew = mInput("quietEndWeekend");
  if ((qs && qs.value !== museState.quietStart) || (qe && qe.value !== museState.quietEnd) ||
      (qsw && qsw.value !== (museState.quietStartWeekend || "")) ||
      (qew && qew.value !== (museState.quietEndWeekend || ""))) {
    MuseBridge.setMuseSetting("quietTimes", JSON.stringify({
      start: qs ? qs.value : "", end: qe ? qe.value : "",
      startWeekend: qsw ? qsw.value : "", endWeekend: qew ? qew.value : "" }));
  }
  v = mInput("wakePhraseText");
  if (v && v.value !== museState.wakePhrase) MuseBridge.setMuseSetting("wakePhrase", v.value);
  v = mInput("wakePhrase2Text");
  if (v && v.value !== (museState.wakePhrase2 || "")) MuseBridge.setMuseSetting("wakePhrase2", v.value);
  v = mInput("hubHost");
  if (v && v.value !== museState.hubHost) MuseBridge.setMuseSetting("hubHost", v.value);
  var qaList = [], qaDirty = false, qaOk = true;
  for (var qi = 0; qi < 4; qi++) {
    var ql = document.querySelector('[data-qa-label="' + qi + '"]');
    var qp = document.querySelector('[data-qa-prompt="' + qi + '"]');
    if (!ql || !qp) { qaOk = false; break; }
    qaList.push({ label: ql.value, prompt: qp.value });
    var cur = (museState.quickActions || [])[qi] || {};
    if (ql.value !== (cur.label || "") || qp.value !== (cur.prompt || "")) qaDirty = true;
  }
  if (qaOk && qaDirty) MuseBridge.setMuseSetting("quickActions", JSON.stringify(qaList));
}
function museFirstRunClose(save){
  if (save) museCommitPending();
  museFirstRun = false;
  var panel = document.getElementById("panel");
  var h2 = panel.getElementsByTagName("h2")[0];
  if (h2) h2.textContent = "設定";
  var tabs = document.getElementById("set-tabs");
  if (tabs) tabs.style.display = "";
  var wz = document.getElementById("btn-wizard");
  if (wz) wz.style.display = "";
  showSetTab("home");
  panel.classList.remove("on");
  startWake();
  if (window.MuseBridge && MuseBridge.onFirstRunMuseClosed) MuseBridge.onFirstRunMuseClosed();
}
/* 初回モードの間だけ、パネル下の2ボタンを本来の処理より先に横取りする */
document.getElementById("panel").addEventListener("click", function(ev){
  if (!museFirstRun) return;
  var id = ev.target && ev.target.id;
  if (id !== "btn-save" && id !== "btn-close") return;
  ev.stopPropagation();
  ev.preventDefault();
  museFirstRunClose(id === "btn-save");
}, true);
