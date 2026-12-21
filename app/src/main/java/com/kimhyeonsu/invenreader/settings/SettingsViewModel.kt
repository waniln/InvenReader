package com.kimhyeonsu.invenreader.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SettingsRepository(application)

    val startUrl: StateFlow<String> = repository.startUrl
        .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsRepository.DEFAULT_START_URL)

    val favorites: StateFlow<List<FavoriteBoard>> = repository.favorites
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pronunciationDictionary: StateFlow<List<PronunciationEntry>> = repository.pronunciationDictionary
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun setStartUrl(url: String) = viewModelScope.launch { repository.setStartUrl(url) }

    fun addFavorite(url: String, name: String) = viewModelScope.launch {
        repository.addFavorite(FavoriteBoard(url = url, name = name))
    }

    fun removeFavorite(url: String) = viewModelScope.launch { repository.removeFavorite(url) }

    fun addPronunciationEntry(pattern: String, replacement: String) = viewModelScope.launch {
        repository.addPronunciationEntry(PronunciationEntry(pattern, replacement))
    }

    fun removePronunciationEntry(pattern: String) = viewModelScope.launch {
        repository.removePronunciationEntry(pattern)
    }
}
