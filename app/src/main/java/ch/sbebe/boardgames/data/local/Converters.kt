package ch.sbebe.boardgames.data.local

import androidx.room.TypeConverter
import ch.sbebe.boardgames.data.local.entity.MatchType
import ch.sbebe.boardgames.data.local.entity.ScanStatus

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class Converters {
    @TypeConverter
    fun namesToText(names: List<String>?): String? = names?.let { Json.encodeToString(it) }

    @TypeConverter
    fun textToNames(value: String?): List<String>? = value?.let { Json.decodeFromString<List<String>>(it) }


    @TypeConverter
    fun fromScanStatus(status: ScanStatus): String = status.name

    @TypeConverter
    fun toScanStatus(value: String): ScanStatus = ScanStatus.valueOf(value)

    @TypeConverter
    fun fromMatchType(type: MatchType): String = type.name

    @TypeConverter
    fun toMatchType(value: String): MatchType = MatchType.valueOf(value)
}
