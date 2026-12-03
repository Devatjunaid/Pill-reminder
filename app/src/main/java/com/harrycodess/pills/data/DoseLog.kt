package com.harrycodess.pills.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** One logged dose. [slotAt] is the scheduled time it belongs to (or the time taken, for as-needed). */
@Entity(
    tableName = "dose_logs",
    foreignKeys = [
        ForeignKey(
            entity = Medication::class,
            parentColumns = ["id"],
            childColumns = ["medId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["medId", "slotAt"], unique = true), Index("slotAt")],
)
data class DoseLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medId: Long,
    val slotAt: Long,
    val takenAt: Long,
    /** What this dose actually took out of stock (less than the dose when stock ran out); undo puts it back. */
    val amount: Double,
)
