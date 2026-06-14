package com.napper.mvi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NapperViewModel @Inject constructor() : ViewModel() {

    private val _state = MutableStateFlow(NapperState())
    val state: StateFlow<NapperState> = _state.asStateFlow()

    private val _effects = Channel<NapperEffect>(Channel.BUFFERED)
    val effects: Flow<NapperEffect> = _effects.receiveAsFlow()

    fun dispatch(intent: NapperIntent) {
        val (newState, effects) = napperReducer(_state.value, intent)
        _state.value = newState
        viewModelScope.launch {
            effects.forEach { effect ->
                _effects.send(effect)
            }
        }
    }
}
