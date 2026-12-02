p='app/src/main/kotlin/com/convx/music/ui/player/FloatingMiniPlayer.kt'
s=open(p).read()
a="""    val autoSwipeThreshold = remember(swipeSensitivity, configuration.screenWidthDp, densityScale) {
        val screenWidthPx = configuration.screenWidthDp * densityScale
        (screenWidthPx * (0.45f - 0.33f * swipeSensitivity.coerceIn(0f, 1f))).roundToInt()
    }"""
b="""    val swipeDistancePercent by rememberPreference(com.convx.music.constants.SwipeDistanceKey, 30)
    val autoSwipeThreshold = remember(swipeDistancePercent, configuration.screenWidthDp, densityScale) {
        val screenWidthPx = configuration.screenWidthDp * densityScale
        (screenWidthPx * swipeDistancePercent.coerceIn(10, 100) / 100f).roundToInt()
    }"""
assert a in s
s=s.replace(a,b)
a="val allowSwipe = swipeEnabled && isEdgeZone"
assert a in s
s=s.replace(a,"val allowSwipe = swipeEnabled")
open(p,'w').write(s)
print("ok")
