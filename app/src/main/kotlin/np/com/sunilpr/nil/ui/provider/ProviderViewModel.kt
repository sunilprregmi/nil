package np.com.sunilpr.nil.ui.provider

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.data.Backup
import np.com.sunilpr.nil.data.ImportException
import np.com.sunilpr.nil.data.PlaylistLoader
import np.com.sunilpr.nil.data.Provider
import np.com.sunilpr.nil.data.SourceType
import np.com.sunilpr.nil.data.UpdateWorker

sealed interface SaveState {
  data object Idle : SaveState
  data object Loading : SaveState
  data object Done : SaveState
  data class Error(val message: String) : SaveState
}

class ProviderViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = (application as NilApp).repository
  private val _state = MutableStateFlow<SaveState>(SaveState.Idle)
  val state = _state.asStateFlow()

  suspend fun load(id: Long): Provider? = repository.getProvider(id)

  fun save(provider: Provider) {
    if (_state.value == SaveState.Loading) return
    _state.value = SaveState.Loading
    viewModelScope.launch {
      _state.value = try {
        if (provider.sourceType == SourceType.URL) {
          val key = Backup.sourceKey(provider.source)
          repository.allProviders()
            .firstOrNull { it.id != provider.id && it.sourceType == SourceType.URL && Backup.sourceKey(it.source) == key }
            ?.let { throw ImportException("This playlist is already added as \"${it.name}\"") }
        }
        val old = if (provider.id == 0L) null else repository.getProvider(provider.id)
        val provider = if (old != null) provider.copy(isFavourite = old.isFavourite) else provider
        val id = if (old != null && old.source == provider.source && old.sourceType == provider.sourceType &&
          old.userAgentMode == provider.userAgentMode && old.userAgent == provider.userAgent &&
          old.proxyType == provider.proxyType && old.proxyHost == provider.proxyHost && old.proxyPort == provider.proxyPort &&
          old.proxyUser == provider.proxyUser && old.proxyPass == provider.proxyPass) {
          repository.updateProvider(provider)
          provider.id
        } else {
          repository.save(provider, PlaylistLoader.load(getApplication<Application>(), provider))
        }
        UpdateWorker.schedule(getApplication<Application>(), id, provider.updateMinutes)
        SaveState.Done
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        SaveState.Error(PlaylistLoader.errorMessage(e, provider.sourceType))
      }
    }
  }
}
