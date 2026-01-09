package ch.sbebe.boardgames.data.local

import androidx.room.TypeConverter
import ch.sbebe.boardgames.data.local.entity.MatchType
import ch.sbebe.boardgames.data.local.entity.ScanStatus

class Converters {
    @TypeConverter
    fun fromScanStatus(status: ScanStatus): String = status.name

    @TypeConverter
    fun toScanStatus(value: String): ScanStatus = ScanStatus.valueOf(value)

    @TypeConverter
    fun fromMatchType(type: MatchType): String = type.name

    @TypeConverter
    fun toMatchType(value: String): MatchType = MatchType.valueOf(value)
}
