package np.com.sunilpr.nil.ui.provider

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import np.com.sunilpr.nil.NilApp
import np.com.sunilpr.nil.data.PlaylistLoader
import np.com.sunilpr.nil.data.Provider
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
        val old = if (provider.id == 0L) null else repository.getProvider(provider.id)
        val provider = if (old != null) provider.copy(isFavourite = old.isFavourite) else provider
        val id = if (old != null && old.source == provider.source && old.sourceType == provider.sourceType &&
          old.userAgentMode == provider.userAgentMode && old.userAgent == provider.userAgent) {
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
