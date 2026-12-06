package com.example.data.repository

import com.example.data.remote.OpenMeteoGeocodingApi
import com.example.util.MarineLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocationSearchRepository(
    private val geocodingApi: OpenMeteoGeocodingApi,
) {
    suspend fun search(query: String): Result<List<MarineLocation>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@runCatching emptyList()
            val response = geocodingApi.searchLocations(query = trimmed, count = 10)
            response.results.orEmpty().map { dto ->
                MarineLocation(
                    name = dto.name,
                    region = dto.admin1.orEmpty(),
                    country = dto.country.orEmpty(),
                    countryCode = dto.countryCode.orEmpty(),
                    latitude = dto.latitude,
                    longitude = dto.longitude,
                    timezoneId = dto.timezone ?: "UTC",
                )
            }
        }
    }
}
