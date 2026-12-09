package com.holowindow.app.scenes

import com.holowindow.app.engine.Scene
import com.holowindow.app.engine.SceneContext

object SceneRegistry {
    /** Hebrew display names, in swipe order. */
    val names = listOf("הקופסה", "חלל", "אקווריום", "עיר ניאון", "הצופה")
    val count get() = names.size

    fun create(index: Int, ctx: SceneContext): Scene = when (index.mod(count)) {
        0 -> BoxScene(ctx)
        1 -> SpaceScene(ctx)
        2 -> AquariumScene(ctx)
        3 -> CityScene(ctx)
        else -> WatcherScene(ctx)
    }
}
