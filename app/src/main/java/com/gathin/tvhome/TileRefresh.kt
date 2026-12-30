package com.gathin.tvhome

/** Coalesce background app updates, preserving a cheap refocus when the catalogue is current. */
class TileRefresh {
    enum class Action {
        NOTHING,
        REFOCUS,
        REBUILD,
    }

    private var started = false
    private var stale = true
    private var refocus = false

    fun onStart() {
        started = true
    }

    fun onStop() {
        started = false
        refocus = true
    }

    fun onHomeAgain() {
        refocus = true
    }

    fun invalidate() {
        stale = true
    }

    fun onPackagesChanged(): Boolean {
        if (!started) stale = true
        return started
    }

    fun onResume(changedMeanwhile: Boolean): Action {
        val action =
            when {
                stale || changedMeanwhile -> Action.REBUILD
                refocus -> Action.REFOCUS
                else -> Action.NOTHING
            }
        stale = false
        refocus = false
        return action
    }
}
