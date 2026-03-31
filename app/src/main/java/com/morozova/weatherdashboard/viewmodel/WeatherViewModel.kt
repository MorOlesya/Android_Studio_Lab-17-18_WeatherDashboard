package com.morozova.weatherdashboard.viewmodel
import androidx.compose.material3.darkColorScheme
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.morozova.weatherdashboard.data.WeatherData
import com.morozova.weatherdashboard.data.WeatherRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow

class WeatherViewModel : ViewModel() {
    private val repository = WeatherRepository()
    private val _weatherState = MutableStateFlow(WeatherData())
    val weatherState: StateFlow<WeatherData> = _weatherState.asStateFlow()

    init {
        loadWeatherData()
        startAutoRefresh()
        //viewModelScope автоматически отменяет корутину при onCleared()
    }
    /**
     * Демонстрация работы диспетчеров:
     *
     * viewModelScope.launch - запускается на Dispatchers.Main
     *   > coroutineScope { } └─
     *       > async { fetchTemperature() } - выполняется на Dispatchers.IO (внутри repository) └─
     *       > async { fetchHumidity() } - выполняется на Dispatchers.IO └─
     *       > async { fetchWindSpeed() } - выполняется на Dispatchers.IO └─
     *       > calculateWeatherIndex() - переключается на Dispatchers.Default └─
     *   > обновление _weatherState - происходит на Dispatchers.Main └─
     *
     * Результат: UI никогда не блокируется!
     */
    fun loadWeatherData() {
        viewModelScope.launch {
            _weatherState.value = _weatherState.value.copy(
                isLoading = true,
                error = null
            )

            try {
                coroutineScope {
                    _weatherState.value = _weatherState.value.copy(
                        loadingProgress = "Загружаем температуру, влажность, скорость ветра..."
                    )

                    val tempDeferred = async { repository.fetchTemperature() }
                    val humDeferred = async { repository.fetchHumidity() }
                    val windDeferred = async { repository.fetchWindSpeed() }
                    val temperature = tempDeferred.await()
                    val humidity = humDeferred.await()
                    val windSpeed = windDeferred.await()

                    _weatherState.value = _weatherState.value.copy(
                        loadingProgress = "Вычисление яндекса погоды..."
                    )

                    val weatherIndex = repository.calculateWeatherIndex(
                        temperature,
                        humidity,
                        windSpeed
                    )

                    _weatherState.value = WeatherData(
                        temperature = temperature,
                        humidity = humidity,
                        windSpeed = windSpeed,
                        weatherIndex = weatherIndex,
                        isLoading = false,
                        error = null,
                        loadingProgress = "Загрузка завершена!"
                    )
                }
            } catch (e: Exception) {
                _weatherState.value = _weatherState.value.copy(
                    isLoading = false,
                    error = "Ошибка загрузки: ${e.message}",
                    loadingProgress = ""
                )
            }
        }
    }

    fun toggleErrorSimulation() {
        repository.toggleErrorSimulation()
    }

    private fun startAutoRefresh() {
        viewModelScope.launch {
            flow {
                while (true) {
                    delay(10000)
                    emit(Unit)
                }
            }.collect {
                loadWeatherData()
            }
        }
    }
}