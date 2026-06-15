// AttendanceUtils.kt
package com.a143.superiorcollege

import android.content.Context
import android.widget.Toast
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore

fun globalSaveAttendance(
    context: Context,
    className: String,
    subLevel: String,
    records: List<AttendanceRecord>,
    date: String,
    onComplete: (Boolean) -> Unit = {}
) {
    val db = Firebase.firestore
    val batch = db.batch()
    val monthYear = if (date.length >= 7) date.substring(0, 7) else "Unknown"
    // Create a 2-digit day key (e.g., "05" instead of "5") to match UI lookups
    val dayParts = date.split("-")
    val rawDay = dayParts.last().toInt()
    val dayKey = String.format("%02d", rawDay)


    records.forEach { record ->
        // 1. Path for Daily Records (attendance -> Date -> ClassName -> StudentID)
        val dailyRef = db.collection("attendance").document(date)
            .collection(className).document(record.studentId)
        batch.set(dailyRef, record)

        // 2. Path for Monthly Summaries (monthly_summaries -> 2026-02 -> BBA -> StudentID)
        val monthlyRef = db.collection("monthly_summaries").document(monthYear)
            .collection(className).document(record.studentId)

        val isPresentInc = if (record.status == "PRESENT") 1L else 0L
        val isAbsentInc = if (record.status == "ABSENT") 1L else 0L



        val summaryUpdate = mutableMapOf<String, Any>(
            "studentName" to record.studentName,
            "className" to className,
            "subLevel" to subLevel,
            "status" to record.status,
            "date" to date,
            "rollNumber" to record.rollNumber,
            "totalPresent" to FieldValue.increment(isPresentInc),
            "totalAbsent" to FieldValue.increment(isAbsentInc),
            "slotsFilled" to FieldValue.increment(1L),
            "lastUpdated" to Timestamp.now(),

        )
        // CRITICAL: Explicitly update the statusMap using dot notation for the specific day
        summaryUpdate["statusMap.$dayKey"] = record.status

        // Set with merge ensures we update the map without overwriting other days
        batch.set(monthlyRef, summaryUpdate, SetOptions.merge())
    }

    batch.commit().addOnSuccessListener {
        Toast.makeText(context, "Attendance saved successfully!", Toast.LENGTH_SHORT).show()
        onComplete(true)
    }.addOnFailureListener { e ->
        Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
        onComplete(false)
    }
}
private fun getStartTimestamp(year: Int, month: Int): com.google.firebase.Timestamp {
    val calendar = java.util.Calendar.getInstance()
    calendar.set(year, month - 1, 1, 0, 0, 0)
    calendar.set(java.util.Calendar.MILLISECOND, 0)
    return com.google.firebase.Timestamp(calendar.time)
}

private fun getEndTimestamp(year: Int, month: Int): com.google.firebase.Timestamp {
    val calendar = java.util.Calendar.getInstance()
    calendar.set(year, month - 1, 1, 23, 59, 59)
    val lastDay = calendar.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
    calendar.set(java.util.Calendar.DAY_OF_MONTH, lastDay)
    return com.google.firebase.Timestamp(calendar.time)
}
