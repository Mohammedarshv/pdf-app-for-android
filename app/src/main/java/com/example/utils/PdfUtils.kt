package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

object PdfUtils {
    private const val TAG = "PdfUtils"

    /**
     * Initializes beautiful mock/guide PDFs so that the app starts with real, rich content immediately.
     */
    fun initDefaultPdfs(context: Context) {
        val storageDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
        if (!storageDir.exists()) {
            storageDir.mkdirs()
        }

        // Guide 1: Jetpack Compose Quick Guide
        val file1 = File(storageDir, "Compose_Cheatsheet.pdf")
        if (!file1.exists()) {
            createSamplePdf(
                context, file1, "Jetpack Compose Cheatsheet", listOf(
                    "1. Welcome to Jetpack Compose!",
                    "Compose is Android's modern toolkit for building native UI.",
                    "It simplifies and accelerates UI development with less code.",
                    "",
                    "2. Core Concepts:",
                    "- Declarative UI: UI updates reactively when state changes.",
                    "- Composables: Functions annotated with @Composable create UI.",
                    "- State Management: Use remember and mutableStateOf to hold state.",
                    "",
                    "3. Layouts:",
                    "- Column: Houses elements vertically.",
                    "- Row: Arranges children horizontally.",
                    "- Box: Overlays children on top of each other.",
                    "- Scaffold: Standard layout structure for Material 3.",
                    "",
                    "4. Best Practices:",
                    "- Keep composable functions small and focused.",
                    "- Minimize recompositions with derivedStateOf.",
                    "- Use rememberLauncherForActivityResult for system intents."
                )
            )
        }

        // Guide 2: PDF Tool Guide
        val file2 = File(storageDir, "PDF_Tool_User_Guide.pdf")
        if (!file2.exists()) {
            createSamplePdf(
                context, file2, "Android PDF Utility Guide", listOf(
                    "Thank you for using the PDF Reader & Manager App!",
                    "Here is a manual of advanced features supported natively:",
                    "",
                    "- READ PDFs: Scroll smoothly, zoom in/out with dual touch,",
                    "  navigate directly via page numbers, and search text.",
                    "",
                    "- MERGE PDFs: Combine multiple document files in any sequence",
                    "  to create a consolidated report.",
                    "",
                    "- SPLIT & EXTRACT: Specify specific page numbers or ranges",
                    "  to extract them into a brand-new file.",
                    "",
                    "- COMPRESS PDFs: Reduce document rendering density to shrink",
                    "  larger files for convenient email sharing.",
                    "",
                    "- WATERMARKING: Apply permanent branding using text watermarks",
                    "  or semi-transparent logos across page backgrounds.",
                    "",
                    "- IMAGE CONVERTER: Transform camera captures and gallery photos",
                    "  instantly into a multi-page PDF document saved directly."
                )
            )
        }

        // Guide 3: Sample Receipt
        val file3 = File(storageDir, "Business_Receipt_Sample.pdf")
        if (!file3.exists()) {
            createSamplePdf(
                context, file3, "Invoice INV-2026-004", listOf(
                    "ACME INDUSTRIES INTERNAL INVOICE",
                    "Date: June 11, 2026",
                    "Invoice Number: INV-026-004",
                    "Recipient: Vavoor Arsh (vavoor.arsh@gmail.com)",
                    "",
                    "Item Description                Qty     Price      Total",
                    "----------------------------------------------------------",
                    "1. PDF Reader Premium Core       1      $49.99     $49.99",
                    "2. Jetpack Compose Integration   1      $29.99     $29.99",
                    "3. Secure Room Persistence       1      $19.99     $19.99",
                    "----------------------------------------------------------",
                    "SUBTOTAL:                                         $99.97",
                    "TAX (8%):                                           $8.00",
                    "TOTAL DUE:                                       $107.97",
                    "",
                    "Payment Status: PAID via Credit Card",
                    "Thank you for your business!"
                )
            )
        }
    }

    private fun createSamplePdf(context: Context, file: File, title: String, content: List<String>) {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 Size (595 x 842 pt)
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        val paint = Paint()
        paint.color = Color.WHITE
        canvas.drawRect(0f, 0f, 595f, 842f, paint)

        // Draw header
        paint.color = Color.rgb(33, 150, 243) // Modern blue
        canvas.drawRect(0f, 0f, 595f, 130f, paint)

        paint.color = Color.WHITE
        paint.textSize = 24f
        paint.isFakeBoldText = true
        canvas.drawText(title, 40f, 75f, paint)

        paint.textSize = 12f
        paint.isFakeBoldText = false
        paint.color = Color.rgb(200, 230, 255)
        canvas.drawText("Generated natively by PDF Manager on Android", 40f, 105f, paint)

        // Body content
        paint.color = Color.BLACK
        paint.textSize = 13f
        var y = 180f
        val lineSpacing = 24f

        for (line in content) {
            if (line.isEmpty()) {
                y += 12f
                continue
            }
            if (line.startsWith("-") || line.first().isDigit()) {
                paint.color = Color.rgb(50, 50, 50)
                paint.isFakeBoldText = false
            } else if (line.uppercase() == line && line.length > 5 && !line.contains(":")) {
                paint.color = Color.rgb(10, 10, 10)
                paint.isFakeBoldText = true
                paint.textSize = 15f
                y += 6f
            } else {
                paint.color = Color.rgb(90, 90, 90)
                paint.isFakeBoldText = false
                paint.textSize = 13f
            }

            canvas.drawText(line, 40f, y, paint)
            y += lineSpacing
        }

        // Draw footer
        paint.color = Color.rgb(220, 220, 220)
        canvas.drawLine(40f, 780f, 555f, 780f, paint)

        paint.color = Color.GRAY
        paint.textSize = 10f
        paint.isFakeBoldText = false
        canvas.drawText("Page 1 of 1", 40f, 805f, paint)
        canvas.drawText("Confidential Document Reader Console", 350f, 805f, paint)

        pdfDocument.finishPage(page)

        try {
            FileOutputStream(file).use { out ->
                pdfDocument.writeTo(out)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error writing sample PDF", e)
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Scans both internal app storage, external scoped directories, and public storage directories.
     */
    fun scanPdfFiles(context: Context): List<File> {
        val filesList = mutableListOf<File>()

        // 1. Scoped documents folder - always accessible
        val scopedDocs = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
        if (scopedDocs != null && scopedDocs.exists()) {
            scopedDocs.listFiles()?.filter { it.name.endsWith(".pdf", true) }?.forEach {
                filesList.add(it)
            }
        }

        // 2. Normal filesDir
        context.filesDir.listFiles()?.filter { it.name.endsWith(".pdf", true) }?.forEach {
            filesList.add(it)
        }

        // 3. User public downloads & documents folders if authorized
        try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (downloadsDir != null && downloadsDir.exists()) {
                downloadsDir.listFiles()?.filter { it.name.endsWith(".pdf", true) }?.forEach {
                    if (!filesList.contains(it)) {
                        filesList.add(it)
                    }
                }
            }
            val docsPublicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            if (docsPublicDir != null && docsPublicDir.exists()) {
                docsPublicDir.listFiles()?.filter { it.name.endsWith(".pdf", true) }?.forEach {
                    if (!filesList.contains(it)) {
                        filesList.add(it)
                    }
                }
            }
        } catch (e: Exception) {
            // Permission not granted or restricted access
            Log.w(TAG, "Could not access public directories: ${e.message}")
        }

        return filesList.sortedByDescending { it.lastModified() }
    }

    /**
     * Gets the page count of a PDF file safely.
     */
    fun getPageCount(file: File): Int {
        var pageCount = 0
        try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pageCount = renderer.pageCount
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting page count of ${file.name}", e)
        }
        return pageCount
    }

    /**
     * Standard PDF Merging via rendering source pages to high-quality bitmaps and recomposing them.
     */
    fun mergePdfs(context: Context, srcFiles: List<File>, destFile: File): Boolean {
        if (srcFiles.isEmpty()) return false
        val pdfDocument = PdfDocument()
        var totalPageNo = 1

        try {
            for (file in srcFiles) {
                if (!file.exists()) continue
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        for (i in 0 until renderer.pageCount) {
                            val srcPage = renderer.openPage(i)
                            
                            // High fidelity scaling
                            val bitmap = Bitmap.createBitmap(srcPage.width, srcPage.height, Bitmap.Config.ARGB_8888)
                            srcPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            srcPage.close()

                            val pageInfo = PdfDocument.PageInfo.Builder(srcPage.width, srcPage.height, totalPageNo).create()
                            val destPage = pdfDocument.startPage(pageInfo)
                            val canvas = destPage.canvas
                            canvas.drawBitmap(bitmap, 0f, 0f, null)
                            pdfDocument.finishPage(destPage)

                            bitmap.recycle()
                            totalPageNo++
                        }
                    }
                }
            }
            FileOutputStream(destFile).use { out ->
                pdfDocument.writeTo(out)
            }
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error merging PDF files", e)
            return false
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Split PDF by saving a custom range of pages.
     */
    fun splitPdf(context: Context, srcFile: File, rangeStart: Int, rangeEnd: Int, destFile: File): Boolean {
        if (rangeStart < 1 || rangeEnd < rangeStart) return false
        val pdfDocument = PdfDocument()
        var newPageNo = 1

        try {
            ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val totalPages = renderer.pageCount
                    val endPage = kotlin.math.min(rangeEnd, totalPages)
                    
                    for (i in (rangeStart - 1) until endPage) {
                        val srcPage = renderer.openPage(i)
                        val bitmap = Bitmap.createBitmap(srcPage.width, srcPage.height, Bitmap.Config.ARGB_8888)
                        srcPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        srcPage.close()

                        val pageInfo = PdfDocument.PageInfo.Builder(srcPage.width, srcPage.height, newPageNo).create()
                        val destPage = pdfDocument.startPage(pageInfo)
                        destPage.canvas.drawBitmap(bitmap, 0f, 0f, null)
                        pdfDocument.finishPage(destPage)

                        bitmap.recycle()
                        newPageNo++
                    }
                }
            }
            if (newPageNo <= 1) return false
            FileOutputStream(destFile).use { out ->
                pdfDocument.writeTo(out)
            }
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error splitting PDF", e)
            return false
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Extracts exactly the listed pages into a brand new PDF.
     */
    fun extractPages(context: Context, srcFile: File, pageIndices: List<Int>, destFile: File): Boolean {
        val pdfDocument = PdfDocument()
        var newPageNo = 1

        try {
            ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val totalPages = renderer.pageCount
                    for (idx in pageIndices) {
                        if (idx < 0 || idx >= totalPages) continue
                        val srcPage = renderer.openPage(idx)
                        val bitmap = Bitmap.createBitmap(srcPage.width, srcPage.height, Bitmap.Config.ARGB_8888)
                        srcPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        srcPage.close()

                        val pageInfo = PdfDocument.PageInfo.Builder(srcPage.width, srcPage.height, newPageNo).create()
                        val destPage = pdfDocument.startPage(pageInfo)
                        destPage.canvas.drawBitmap(bitmap, 0f, 0f, null)
                        pdfDocument.finishPage(destPage)

                        bitmap.recycle()
                        newPageNo++
                    }
                }
            }
            if (newPageNo <= 1) return false
            FileOutputStream(destFile).use { out ->
                pdfDocument.writeTo(out)
            }
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error extracting pages", e)
            return false
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Compress PDF by downsizing bitmap layouts on redrawing.
     */
    fun compressPdf(context: Context, srcFile: File, destFile: File, qualityRatio: Float = 0.6f): Boolean {
        val pdfDocument = PdfDocument()
        var pageNo = 1

        try {
            ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        val srcPage = renderer.openPage(i)
                        
                        // Downscale dimensions to compress
                        val newWidth = (srcPage.width * qualityRatio).toInt()
                        val newHeight = (srcPage.height * qualityRatio).toInt()
                        
                        val bitmap = Bitmap.createBitmap(newWidth, newHeight, Bitmap.Config.ARGB_8888)
                        
                        // Set linear transformation bounds
                        srcPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        srcPage.close()

                        // Create destination A4 layout but scale bitmap to fit
                        val pageInfo = PdfDocument.PageInfo.Builder(srcPage.width, srcPage.height, pageNo).create()
                        val destPage = pdfDocument.startPage(pageInfo)
                        
                        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                        val rect = android.graphics.Rect(0, 0, srcPage.width, srcPage.height)
                        destPage.canvas.drawBitmap(bitmap, null, rect, paint)
                        pdfDocument.finishPage(destPage)

                        bitmap.recycle()
                        pageNo++
                    }
                }
            }
            FileOutputStream(destFile).use { out ->
                pdfDocument.writeTo(out)
            }
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error compressing PDF", e)
            return false
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Adds a custom text overlay watermark at a 45 degree angle.
     */
    fun addTextWatermark(context: Context, srcFile: File, destFile: File, watermarkText: String): Boolean {
        val pdfDocument = PdfDocument()
        var pageNo = 1

        try {
            ParcelFileDescriptor.open(srcFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        val srcPage = renderer.openPage(i)
                        val bitmap = Bitmap.createBitmap(srcPage.width, srcPage.height, Bitmap.Config.ARGB_8888)
                        srcPage.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        srcPage.close()

                        val pageInfo = PdfDocument.PageInfo.Builder(srcPage.width, srcPage.height, pageNo).create()
                        val destPage = pdfDocument.startPage(pageInfo)
                        val canvas = destPage.canvas
                        
                        // Draw background page
                        canvas.drawBitmap(bitmap, 0f, 0f, null)

                        // Overwrite with rotated custom text watermark
                        val paint = Paint().apply {
                            color = Color.RED
                            alpha = 64 // semi-transparent
                            textSize = 45f
                            isFakeBoldText = true
                            isAntiAlias = true
                            style = Paint.Style.FILL
                        }

                        canvas.save()
                        canvas.rotate(-40f, srcPage.width / 2f, srcPage.height / 2f)
                        canvas.drawText(watermarkText, srcPage.width / 4f, srcPage.height / 2f, paint)
                        canvas.restore()

                        pdfDocument.finishPage(destPage)
                        bitmap.recycle()
                        pageNo++
                    }
                }
            }
            FileOutputStream(destFile).use { out ->
                pdfDocument.writeTo(out)
            }
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error text watermarking PDF", e)
            return false
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Converts a collection of images/bitmaps directly into a PDF document.
     */
    fun convertImagesToPdf(bitmaps: List<Bitmap>, destFile: File): Boolean {
        if (bitmaps.isEmpty()) return false
        val pdfDocument = PdfDocument()

        try {
            for ((index, bitmap) in bitmaps.withIndex()) {
                val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, index + 1).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawBitmap(bitmap, 0f, 0f, null)
                pdfDocument.finishPage(page)
            }
            FileOutputStream(destFile).use { out ->
                pdfDocument.writeTo(out)
            }
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error in image conversion to PDF", e)
            return false
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Renders a specific page index to a BitMap for display/preview.
     */
    fun renderPageToBitmap(context: Context, file: File, pageIndex: Int): Bitmap? {
        try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex < 0 || pageIndex >= renderer.pageCount) return null
                    val page = renderer.openPage(pageIndex)
                    
                    // Render fitting dimensions
                    val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    return bitmap
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error rendering page to bitmap", e)
        }
        return null
    }

    /**
     * Export selected page index as a PNG image in app files.
     */
    fun exportPageAsImage(context: Context, file: File, pageIndex: Int): File? {
        val bitmap = renderPageToBitmap(context, file, pageIndex) ?: return null
        try {
            val outputDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
            if (!outputDir.exists()) outputDir.mkdirs()
            
            val outputFile = File(outputDir, "${file.nameWithoutExtension}_page_${pageIndex + 1}.png")
            FileOutputStream(outputFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()
            return outputFile
        } catch (e: Exception) {
            Log.e(TAG, "Error exporting page as image", e)
        }
        return null
    }
}
