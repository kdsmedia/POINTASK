package com.altomedia.pointask

/** Unit iklan test resmi AdMob dipakai saat debug; build release memakai unit produksi. */
object AdIds {
    private const val TEST_BANNER = "ca-app-pub-3940256099942544/9214589741"
    private const val TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917"

    val banner: String get() = if (BuildConfig.DEBUG) TEST_BANNER else BuildConfig.BANNER_ID
    val rewarded: String get() = if (BuildConfig.DEBUG) TEST_REWARDED else BuildConfig.REWARD_ID
}
