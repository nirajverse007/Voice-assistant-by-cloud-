package com.sara.voiceassistant.system

import android.util.Log
import com.sara.voiceassistant.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import kotlin.math.roundToInt

/**
 * Fetches weather information from OpenWeatherMap API.
 * Requires WEATHER_API_KEY in BuildConfig.
 */
class WeatherService {

    companion object {
        private const val TAG = "WeatherService"
        private const val BASE_URL = "https://api.openweathermap.org/data/2.5/weather"
    }

    /**
     * Get weather for a city.
     * @param city City name
     * @return Human-readable weather string
     */
    suspend fun getWeather(city: String): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.WEATHER_API_KEY

        if (apiKey == "YOUR_OPENWEATHERMAP_API_KEY_HERE" || apiKey.isBlank()) {
            return@withContext "Weather feature requires an OpenWeatherMap API key. Please add it in settings."
        }

        try {
            val encodedCity = java.net.URLEncoder.encode(city, "UTF-8")
            val url = URL("$BASE_URL?q=$encodedCity&appid=$apiKey&units=metric")

            val connection = url.openConnection() as java.net.HttpURLConnection
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.requestMethod = "GET"

            val responseCode = connection.responseCode
            if (responseCode != 200) {
                return@withContext "I couldn't find weather data for $city. Please check the city name."
            }

            val response = connection.inputStream.bufferedReader().readText()
            connection.disconnect()

            parseWeatherResponse(response, city)
        } catch (e: Exception) {
            Log.e(TAG, "Weather fetch error: ${e.message}")
            "Sorry, I couldn't fetch the weather right now. Please check your internet connection."
        }
    }

    /**
     * Parse the OpenWeatherMap JSON response into a readable string.
     */
    private fun parseWeatherResponse(json: String, city: String): String {
        return try {
            val obj = JSONObject(json)
            val main = obj.getJSONObject("main")
            val weather = obj.getJSONArray("weather").getJSONObject(0)
            val wind = obj.getJSONObject("wind")

            val temp = main.getDouble("temp").roundToInt()
            val feelsLike = main.getDouble("feels_like").roundToInt()
            val humidity = main.getInt("humidity")
            val description = weather.getString("description").replaceFirstChar { it.uppercase() }
            val windSpeed = wind.getDouble("speed").roundToInt()
            val cityName = obj.getString("name")

            "Weather in $cityName: $description. Temperature is $temp degrees Celsius, " +
            "feels like $feelsLike degrees. Humidity is $humidity percent. " +
            "Wind speed is $windSpeed kilometers per hour."
        } catch (e: Exception) {
            Log.e(TAG, "Weather parse error: ${e.message}")
            "I received weather data but couldn't read it properly."
        }
    }
}
