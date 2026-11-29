package com.hesham.pos.core.security

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Thin Hilt wrapper so AppNavHost's plain Composable can reach [PinManager] (synchronous SharedPreferences, no Flow needed). */
@HiltViewModel
class PinGateViewModel @Inject constructor(private val pinManager: PinManager) : ViewModel() {
    fun isPinSet(): Boolean = pinManager.isPinSet()
    fun verifyPin(pin: String): Boolean = pinManager.verifyPin(pin)
}
