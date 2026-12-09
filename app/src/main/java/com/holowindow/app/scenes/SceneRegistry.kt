package com.holowindow.app.scenes

import com.holowindow.app.engine.Scene
import com.holowindow.app.engine.SceneContext

object SceneRegistry {
    /** Hebrew display names, in swipe order. */
    val names = listOf("הקופסה", "מסדרון", "חדר", "מנהרה", "ספרייה", "חלל", "אקווריום", "עיר ניאון", "הצופה")
    val count get() = names.size

    fun create(index: Int, ctx: SceneContext): Scene = when (index.mod(count)) {
        0 -> BoxScene(ctx)
        1 -> CorridorScene(ctx)
        2 -> RoomScene(ctx)
        3 -> TunnelScene(ctx)
        4 -> LibraryScene(ctx)
        5 -> SpaceScene(ctx)
        6 -> AquariumScene(ctx)
        7 -> CityScene(ctx)
        else -> WatcherScene(ctx)
    }
}
