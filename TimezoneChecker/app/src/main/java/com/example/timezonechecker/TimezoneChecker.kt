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

    // 检查特定时区（如巴勒斯坦）
    fun getSpecificTimezones(zoneIds: Array<String>): String {
        val result = StringBuilder()
        result.append("特定时区检查 - ${Date()}\n")
        result.append(String.format("%-30s | %-10s | %-12s | %-8s | %-14s | %-19s%n",
            "ZoneId", "Offset(h)", "RawOffset(h)", "In DST", "DST Offset(h)", "Local Time"))
        result.append("-".repeat(105)).append("\n")

        val now = Instant.now()

        for (zoneIdStr in zoneIds) {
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

                result.append(String.format("%-30s | %-10.2f | %-12.2f | %-8s | %-14.2f | %-19s%n",
                    zoneIdStr, offsetHours, rawOffsetHours, isDaylightSavings, dstOffsetHours, localTimeStr))

                // 添加额外信息
                result.append("  标准偏移: $standardOffset\n")
                result.append("  当前偏移: $currentOffset\n")

                // 检查下一个转换点
                val nextTransition = rules.nextTransition(now)
                if (nextTransition != null) {
                    result.append("  下一个转换: ${
                        nextTransition.dateTimeBefore.format(TIME_FORMATTER)
                    } → ${nextTransition.offsetAfter}\n")
                }

                result.append("\n")

            } catch (e: Exception) {
                result.append(String.format("%-30s | ERROR: %s%n", zoneIdStr, e.message))
            }
        }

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
}