package com.rusty.museecho.ui

/** What sits behind the home screen (Setup > Background). */
enum class AppBackground(val label: String, val blurb: String) {
    PLAIN("無地", "テーマの濃い単色"),
    AURORA("オーロラ", "柔らかい色の光がとてもゆっくり流れる"),
    CLOUDS("雲", "薄い雲が横切る"),
    PHOTO("写真", "フレームの写真をぼかして暗くし、1時間ごとに切り替え"),
    LAPTOP_WALLPAPER("ノートPCの壁紙", "ノートPCの現在の壁紙をぼかして暗く"),
    LAVA("ラバランプ", "大きな柔らかい色の塊がゆっくり昇り、混ざり、沈む"),
    ;

    companion object {
        fun of(name: String) = entries.firstOrNull { it.name == name } ?: PLAIN
    }
}
