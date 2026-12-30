package com.gathin.tvhome

/** A newer catalogue load inherits a pending request to show the library. */
class LibraryLoads {
    private var latest = 0
    private var revealPending = false

    fun start(reveal: Boolean): Int {
        revealPending = revealPending || reveal
        return ++latest
    }

    fun isLatest(load: Int) = load == latest

    fun takeReveal() = revealPending.also { revealPending = false }
}
