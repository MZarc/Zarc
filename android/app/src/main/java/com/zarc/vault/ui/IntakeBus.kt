package com.zarc.vault.ui

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * The in-process channel that tells a running gallery about new media.
 *
 * The share sheet imports into the vault without opening the app, so the
 * gallery - when it is already on screen - has to be told that the index
 * changed. A process scoped flow is the smallest mechanism that does it: no
 * broadcast permission, no content provider, nothing that survives the
 * process, which is exactly the lifetime this needs.
 */
object IntakeBus {

    private val _intakes = MutableSharedFlow<Int>(extraBufferCapacity = 4)

    /** Emitted with the number of items that just entered the vault. */
    val intakes: SharedFlow<Int> = _intakes.asSharedFlow()

    fun announce(count: Int) {
        _intakes.tryEmit(count)
    }
}