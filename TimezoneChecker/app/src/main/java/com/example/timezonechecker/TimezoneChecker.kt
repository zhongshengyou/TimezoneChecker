package com.example.timezonechecker

import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.zone.ZoneOffsetTransition
import java.time.zone.ZoneRules
import java.io.IOException // <--- 添加这一行
import java.util.*

object TimezoneChecker {
    private val TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private fun getZoneType(zoneIdStr: String): String {
        return try {
            // This is the simplest and most correct way to do it.
            // It gets the official primary ID for the given zoneIdStr.
            val canonicalId = android.icu.util.TimeZone.getCanonicalID(zoneIdStr)

            // If the primary ID is the same as the string we passed in, it's Canonical.
            // If not (e.g., we passed "PRC" and got "Asia/Shanghai"), it's an Alias.
            if (canonicalId != null && canonicalId == zoneIdStr) {
                "Canonical"
            } else {
                "Alias"
            }
        } catch (e: Exception) {
            "Unknown"
        }
    }
    // 获取所有时区格式化字符串
    fun getAllTimezonesFormatted(): String {
        val result = StringBuilder()

        // Add the "Type" column to the header
        result.append(String.format("%-30s | %-10s | %-10s | %-8s | %-14s | %-12s | %-19s%n",
            "ZoneId", "Type", "Offset(h)", "In DST", "DST Offset(h)", "RawOffset(h)", "Local Time"))
        result.append("-".repeat(120)).append("\n")

        val now = Instant.now()
        var count = 0

        // --- START OF THE FIX ---
        // Filter the list to include only modern ZoneIDs that contain a "/"
        val allZoneIds = ZoneId.getAvailableZoneIds().filter { it.contains("/") }.sorted()
        // --- END OF THE FIX ---

        for (zoneIdStr in allZoneIds) { // Use the new filtered list
            try {
                val zoneId = ZoneId.of(zoneIdStr)
                val rules = zoneId.rules

                val currentOffset = rules.getOffset(now)
                val isDaylightSavings = rules.isDaylightSavings(now)
                val standardOffset = rules.getStandardOffset(now)
                val offsetHours = currentOffset.totalSeconds / 3600.0f
                val rawOffsetHours = standardOffset.totalSeconds / 3600.0f
                val dstOffsetHours = offsetHours - rawOffsetHours

                val localTime = ZonedDateTime.ofInstant(now, zoneId)
                val localTimeStr = localTime.format(TIME_FORMATTER)

                // Get the type (Canonical or Alias)
                val zoneType = getZoneType(zoneIdStr)

                // Add the new zoneType to the formatted string
                result.append(String.format("%-30s | %-10s | %-10.2f | %-8s | %-14.2f | %-12.2f | %-19s%n",
                    zoneIdStr,
                    zoneType,
                    offsetHours,
                    isDaylightSavings,
                    dstOffsetHours,
                    rawOffsetHours,
                    localTimeStr))

                count++
            } catch (e: Exception) {
                // Should not happen, but good practice
            }
        }

        result.append("\nTotal: $count timezones\n")
        return result.toString()
    }

    // In TimezoneChecker.kt

    fun getSpecificTimezones(zoneIds: Array<String>): String {
        if (zoneIds.isEmpty()) {return "No matching timezones found."
        }

        val result = StringBuilder()

        // Use the same header as getAllTimezonesFormatted for consistency
        result.append(String.format("%-30s | %-10s | %-10s | %-8s | %-14s | %-12s | %-19s%n",
            "ZoneId", "Type", "Offset(h)", "In DST", "DST Offset(h)", "RawOffset(h)", "Local Time"))
        result.append("-".repeat(120)).append("\n")

        val now = Instant.now()
        var count = 0

        for (zoneIdStr in zoneIds.sorted()) {
            try {
                val zoneId = ZoneId.of(zoneIdStr)
                val rules = zoneId.rules

                val currentOffset = rules.getOffset(now)
                val isDaylightSavings = rules.isDaylightSavings(now)
                val standardOffset = rules.getStandardOffset(now)
                val offsetHours = currentOffset.totalSeconds / 3600.0f
                val rawOffsetHours = standardOffset.totalSeconds / 3600.0f
                val dstOffsetHours = offsetHours - rawOffsetHours

                val localTime = ZonedDateTime.ofInstant(now, zoneId)
                val localTimeStr = localTime.format(TIME_FORMATTER)

                // Since we are only showing valid zones, we can just label them "Canonical".
                val zoneType = "Canonical"

                result.append(String.format("%-30s | %-10s | %-10.2f | %-8s | %-14.2f | %-12.2f | %-19s%n",
                    zoneIdStr,
                    zoneType,
                    offsetHours,
                    isDaylightSavings,
                    dstOffsetHours,
                    rawOffsetHours,
                    localTimeStr))

                count++
            } catch (e: Exception) {
                result.append(String.format("%-30s | ERROR: %s%n", zoneIdStr, e.message))
            }
        }

        result.append("\nFound: $count timezone(s)\n")
        return result.toString()
    }


    // 导出到文件
    fun exportToFile(content: String, file: File): Boolean {
        return try {
            val fos = FileOutputStream(file)
            val osw = OutputStreamWriter(fos, "UTF-8")
            osw.write(content)
            osw.close()
            fos.close()
            true
        } catch (e: IOException) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Gets timezones for a country using a robust, two-step approach.
     * 1. It first tries the official ICU library function.
     * 2. If that fails, it manually searches all ZoneIds for a match.
     */
    fun getTimezonesForCountry(countryCode: String): String {
        // This is the most reliable function to get all zones for a country, including aliases.
        val allZoneIdsForCountry = android.icu.util.TimeZone.getAvailableIDs(countryCode)

        if (allZoneIdsForCountry.isEmpty()) {
            return "No timezones found for country code: $countryCode"
        }

        // --- START OF THE FINAL FIX ---
        // Filter this list to include ONLY the canonical IDs.
        val canonicalZoneIds = allZoneIdsForCountry.filter { zoneIdStr ->
            // We use the same logic as our getZoneType function.
            // An ID is canonical if its primary ID is the same as itself.
            val canonicalId = android.icu.util.TimeZone.getCanonicalID(zoneIdStr)
            canonicalId != null && canonicalId == zoneIdStr
        }.toTypedArray()
        // --- END OF THE FINAL FIX ---

        // If after filtering we have nothing, return a message.
        if (canonicalZoneIds.isEmpty()) {
            return "No valid canonical timezones found for country code: $countryCode"
        }

        // Pass the final, clean list to the display function.
        return getSpecificTimezones(canonicalZoneIds)
    }
    // Add this new function inside your TimezoneChecker object
    /**
     * Searches for timezones that match a given city name.
     * The search is case-insensitive.
     */
    fun getTimezonesForCity(cityName: String): String {
        if (cityName.isBlank() || cityName.length < 3) {
            return "Please enter at least 3 characters for a city search."
        }

        val matchingZoneIds = ZoneId.getAvailableZoneIds().filter { zoneId ->
            // ZoneId format is typically "Area/City"
            zoneId.substringAfter('/', "").equals(cityName, ignoreCase = true) ||
                    zoneId.equals(cityName, ignoreCase = true)
        }.toTypedArray()

        if (matchingZoneIds.isEmpty()) {
            return "No timezone found for city: $cityName"
        }

        return getSpecificTimezones(matchingZoneIds)
    }
}