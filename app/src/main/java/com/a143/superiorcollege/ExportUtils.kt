// ExportUtils.kt
package com.a143.superiorcollege

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Environment
import android.widget.Toast
import com.google.firebase.firestore.firestore
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
object ExportUtils {
// In ExportUtils.kt

    fun saveFileToPublicDownloads(context: Context, fileName: String, extension: String, writeTask: (FileOutputStream) -> Unit) {
        try {
            // Target the PUBLIC Downloads folder
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadsDir.exists()) downloadsDir.mkdirs()

            val file = File(downloadsDir, "$fileName.$extension")
            val outputStream = FileOutputStream(file)

            writeTask(outputStream)

            outputStream.close()

            // CRITICAL: Tell Android to "scan" the file so it appears in the Downloads app immediately
            android.media.MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null)

            Toast.makeText(context, "Saved to Public Downloads: $fileName.$extension", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            e.printStackTrace()
        }
    }
    fun exportToExcel(context: Context, records: List<AttendanceRecord>, fileName: String, monthName: String) {
        try {
            val workbook = XSSFWorkbook()
            val sheet = workbook.createSheet("Attendance Report")

            // Create Header Row
            val headerRow = sheet.createRow(0)
            headerRow.createCell(0).setCellValue("Roll No")
            headerRow.createCell(1).setCellValue("Student Name")
            // Days 1 to 31
            for (i in 1..31) {
                headerRow.createCell(i + 1).setCellValue(i.toString())
            }
            headerRow.createCell(2).setCellValue("Total Present")
            headerRow.createCell(3).setCellValue("Total Absent")


            // 2. Add Student Data
            records.forEachIndexed { index, record ->
                val row = sheet.createRow(index + 1)
                row.createCell(0).setCellValue(record.rollNumber)
                row.createCell(1).setCellValue(record.studentName)
                for (day in 1..31) {
                    val dayKey = String.format("%02d", day)
                    val status = record.statusMap[dayKey] ?: ""
                    val displayText = when(status) {
                        "PRESENT" -> "P"
                        "ABSENT" -> "A"
                        else -> "-"
                    }
                    row.createCell(day + 1).setCellValue(displayText)
                }
                row.createCell(33).setCellValue(record.totalPresent.toDouble())
            }

            saveFileToPublicDownloads(context, fileName, "xlsx") { workbook.write(it) }
            workbook.close()
        } catch (e: Exception) {
            Toast.makeText(context, "Excel Error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun exportToPdf(context: Context, records: List<AttendanceRecord>, fileName: String) {
        val pdfDocument = PdfDocument()
        val paint = Paint()

        // Use a wider page for the 31-day matrix (Landscape feel)
        val pageInfo = PdfDocument.PageInfo.Builder(1200, 842, 1).create() // A4 Size
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas



        paint.textSize = 20f
        paint.isFakeBoldText = true
        canvas.drawText("Superior College Attendance Report", 50f, 50f, paint)

        paint.textSize = 12f
        var y = 100f

        // Draw Headers
        canvas.drawText("Roll No", 30f, y, paint)
        canvas.drawText("Student Name", 100f, y, paint)
        for (i in 1..31) {
            canvas.drawText(i.toString(), 250f + (i * 25f), y, paint)
        }
        canvas.drawText("Total", 1100f, y, paint)

        y += 20f
        paint.isFakeBoldText = false

        records.forEach { record ->
            canvas.drawText(record.rollNumber, 30f, y, paint)
            canvas.drawText(record.studentName, 100f, y, paint)

            for (day in 1..31) {
                val dayKey = String.format("%02d", day)
                val status = record.statusMap[dayKey] ?: ""
                val text = if(status == "PRESENT") "P" else if(status == "ABSENT") "A" else "-"
                canvas.drawText(text, 250f + (day * 25f), y, paint)
            }
            canvas.drawText(record.totalPresent.toString(), 1100f, y, paint)
            y += 20f

            // Handle page overflow if list is long
            if (y > 800f) return@forEach
        }

        pdfDocument.finishPage(page)

        saveFileToPublicDownloads(context, fileName, "pdf") { stream ->
            pdfDocument.writeTo(stream)
        }
        pdfDocument.close()
    }
}
fun saveFacultyAttendance(
    context: android.content.Context,
    teacherId: String,
    teacherName: String,
    department: String,
    status: String, // "PRESENT" or "ABSENT"
    date: String // format: "2026-02-20"
) {
    val db = com.google.firebase.Firebase.firestore
    val batch = db.batch()

    // 1. Prepare Keys
    val monthYear = date.substring(0, 7) // "2026-02"
    val dayKey = String.format("%02d", date.split("-").last().toInt()) // "20"

    // 2. Daily Reference
    val dailyRef = db.collection("faculty_attendance")
        .document(date)
        .collection("records")
        .document(teacherId)

    // 3. Monthly Summary Reference
    val monthlyRef = db.collection("faculty_monthly_summaries")
        .document(monthYear)
        .collection("records")
        .document(teacherId)

    val isPresent = if (status == "PRESENT") 1L else 0L

    // Data for daily log
    val dailyData = mapOf(
        "studentId" to teacherId, // Reusing ID field for compatibility with AttendanceRecord
        "studentName" to teacherName,
        "semester" to department, // Storing Dept in 'semester' field for your existing filters
        "status" to status,
        "timestamp" to com.google.firebase.Timestamp.now()
    )

    // Data for monthly summary (The Sheet View)
    val monthlyData = mutableMapOf<String, Any>(
        "studentId" to teacherId,
        "studentName" to teacherName,
        "semester" to department,
        "totalPresent" to com.google.firebase.firestore.FieldValue.increment(isPresent),
        "statusMap.$dayKey" to status // This creates the P/A in the grid
    )

    batch.set(dailyRef, dailyData)
    batch.set(monthlyRef, monthlyData, com.google.firebase.firestore.SetOptions.merge())

    batch.commit().addOnSuccessListener {
        android.widget.Toast.makeText(context, "Attendance Marked Successfully", android.widget.Toast.LENGTH_SHORT).show()
    }
}