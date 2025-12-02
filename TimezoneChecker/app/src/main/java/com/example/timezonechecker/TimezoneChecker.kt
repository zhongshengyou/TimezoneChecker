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

    // 获取所有时区格式化字符串
    fun getAllTimezonesFormatted(): String {
        val result = StringBuilder()

        // 表头
        result.append(String.format("%-30s | %-10s | %-12s | %-8s | %-14s | %-19s%n",
            "ZoneId", "Offset(h)", "RawOffset(h)", "In DST", "DST Offset(h)", "Local Time"))
        result.append("-".repeat(105)).append("\n")

        // 获取并排序所有时区ID
        val zoneIds = ZoneId.getAvailableZoneIds()
        val sortedZoneIds = zoneIds.sorted()

        val now = Instant.now()
        var count = 0

        for (zoneIdStr in sortedZoneIds) {
            try {
                val zoneId = ZoneId.of(zoneIdStr)
                val rules = zoneId.rules

                // 获取偏移信息
                val currentOffset = rules.getOffset(now)
                val isDaylightSavings = rules.isDaylightSavings(now)
                val standardOffset = rules.getStandardOffset(now)

                // 计算小时数
                val offsetHours = currentOffset.totalSeconds / 3600.0f
                val rawOffsetHours = standardOffset.totalSeconds / 3600.0f
                val dstOffsetHours = offsetHours - rawOffsetHours

                // 获取本地时间
                val localTime = ZonedDateTime.ofInstant(now, zoneId)
                val localTimeStr = localTime.format(TIME_FORMATTER)

                // 格式化行
                result.append(String.format("%-30s | %-10.2f | %-12.2f | %-8s | %-14.2f | %-19s%n",
                    zoneIdStr,
                    offsetHours,
                    rawOffsetHours,
                    isDaylightSavings,
                    dstOffsetHours,
                    localTimeStr))

                count++

            } catch (e: Exception) {
                result.append(String.format("%-30s | ERROR: %s%n", zoneIdStr, e.message))
            }
        }

        result.append("\n总计: $count 个时区\n")
        return result.toString()
    }

    // In TimezoneChecker.kt

    fun getSpecificTimezones(zoneIds: Array<String>): String {
        if (zoneIds.isEmpty()) {
            return "No matching timezones found."
        }

        val result = StringBuilder()

        // Create the table header
        result.append(String.format("%-30s | %-10s | %-12s | %-8s | %-14s | %-19s%n",
            "ZoneId", "Offset(h)", "RawOffset(h)", "In DST", "DST Offset(h)", "Local Time"))
        result.append("-".repeat(105)).append("\n")

        val now = Instant.now()
        var count = 0

        // **START OF THE MISSING CODE**
        // Loop through the provided zone IDs and process each one
        for (zoneIdStr in zoneIds.sorted()) { // Sorting the array for consistent order
            try {
                val zoneId = ZoneId.of(zoneIdStr)
                val rules = zoneId.rules

                // Get offset information
                val currentOffset = rules.getOffset(now)
                val isDaylightSavings = rules.isDaylightSavings(now)
                val standardOffset = rules.getStandardOffset(now)

                // Calculate hours
                val offsetHours = currentOffset.totalSeconds / 3600.0f
                val rawOffsetHours = standardOffset.totalSeconds / 3600.0f
                val dstOffsetHours = offsetHours - rawOffsetHours

                // Get local time
                val localTime = ZonedDateTime.ofInstant(now, zoneId)
                val localTimeStr = localTime.format(TIME_FORMATTER)

                // Format the row and add it to the result
                result.append(String.format("%-30s | %-10.2f | %-12.2f | %-8s | %-14.2f | %-19s%n",
                    zoneIdStr,
                    offsetHours,
                    rawOffsetHours,
                    isDaylightSavings,
                    dstOffsetHours,
                    localTimeStr))

                count++

            } catch (e: Exception) {
                result.append(String.format("%-30s | ERROR: %s%n", zoneIdStr, e.message))
            }
        }
        // **END OF THE MISSING CODE**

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
        // Step 1: Try the standard ICU method
        val icuTimezones = android.icu.util.TimeZone.getAvailableIDs(countryCode)

        // Step 2: Manually search all ZoneIds as a fallback
        // This is crucial for countries like Samoa ("WS") where the ICU method fails.
        val allMatchingZoneIds = ZoneId.getAvailableZoneIds().filter { zoneId ->
            // Check if the ZoneId's country code matches.
            val zoneCountry = android.icu.util.TimeZone.getRegion(zoneId)
            zoneCountry.equals(countryCode, ignoreCase = true)
        }.toSet() // Use a Set to automatically handle duplicates

        // Combine results from both methods
        val combinedZoneIds = (icuTimezones.toSet() + allMatchingZoneIds).toTypedArray()

        if (combinedZoneIds.isEmpty()) {
            return "No timezones found for country code: $countryCode"
        }

        // Pass the final, complete list to the formatting function
        return getSpecificTimezones(combinedZoneIds)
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