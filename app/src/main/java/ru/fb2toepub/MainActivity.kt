
package ru.fb2toepub

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import android.provider.DocumentsContract
import android.util.Xml
import android.util.Base64
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.ArrayDeque
import java.util.concurrent.Executors
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MainActivity : Activity() {

    private val files = mutableListOf<Uri>()
    private var folder: Uri? = null
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private lateinit var convertButton: Button
    private lateinit var folderButton: Button
    private lateinit var fileButton: Button

    private val executor = Executors.newSingleThreadExecutor()
    private val pickCode = 100
    private val folderCode = 101

    private val brown = Color.rgb(78, 43, 23)
    private val darkBrown = Color.rgb(48, 25, 14)
    private val gold = Color.rgb(177, 127, 55)
    private val parchment = Color.rgb(225, 195, 139)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 24, 22, 24)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.rgb(65, 36, 20),
                    Color.rgb(111, 68, 34),
                    Color.rgb(55, 29, 17)
                )
            )
        }

        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val parchmentView = ParchmentView(this)
        val paper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 28, 22, 28)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.rgb(239, 218, 172),
                    Color.rgb(216, 184, 124),
                    Color.rgb(235, 207, 155)
                )
            ).apply {
                cornerRadius = 12f
                setStroke(3, gold)
            }
        }

        paper.addView(TextView(this).apply {
            text = "✦"
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(gold)
        })

        paper.addView(TextView(this).apply {
            text = "FB2  to  EPUB"
            textSize = 30f
            gravity = Gravity.CENTER
            typeface = Typeface.create("serif", Typeface.BOLD)
            setTextColor(darkBrown)
        })

        paper.addView(TextView(this).apply {
            text = "СТАРИННАЯ КНИЖНАЯ МАСТЕРСКАЯ"
            textSize = 11f
            gravity = Gravity.CENTER
            letterSpacing = 0.12f
            setTextColor(brown)
            setPadding(0, 8, 0, 24)
        })

        fileButton = makeButton("✧  ВЫБРАТЬ КНИГИ FB2")
        fileButton.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
            startActivityForResult(intent, pickCode)
        }

        folderButton = makeButton("✧  ВЫБРАТЬ ПАПКУ СОХРАНЕНИЯ")
        folderButton.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            startActivityForResult(intent, folderCode)
        }

        status = TextView(this).apply {
            text = "Выберите книги для превращения в EPUB"
            textSize = 15f
            gravity = Gravity.CENTER
            typeface = Typeface.SERIF
            setTextColor(darkBrown)
            setPadding(4, 22, 4, 18)
        }

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(brown)
            progressBackgroundTintList =
                android.content.res.ColorStateList.valueOf(Color.rgb(188, 156, 105))
        }

        convertButton = makeButton("✦  НАЧАТЬ КОНВЕРТАЦИЮ  ✦")
        convertButton.isEnabled = false
        convertButton.alpha = 0.55f
        convertButton.setOnClickListener { startConversion() }

        paper.addView(fileButton)
        paper.addView(folderButton)
        paper.addView(status)
        paper.addView(progress)
        paper.addView(convertButton)

        paper.addView(TextView(this).apply {
            text = "\n❧  LIBRARY OF DIGITAL BOOKS  ❧"
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(brown)
            typeface = Typeface.SERIF
        })

        content.addView(
            paper,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        scroll.addView(content)
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        setContentView(root)
    }

    private fun makeButton(label: String): Button {
        return Button(this).apply {
            text = label
            textSize = 13f
            typeface = Typeface.create("serif", Typeface.BOLD)
            setTextColor(Color.rgb(247, 226, 179))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.rgb(116, 72, 35),
                    Color.rgb(66, 36, 19)
                )
            ).apply {
                cornerRadius = 9f
                setStroke(2, gold)
            }
            isAllCaps = false
            setPadding(10, 12, 10, 12)
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 7, 0, 7)
            layoutParams = params
        }
    }

    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (resultCode != RESULT_OK || data == null) return

        if (requestCode == pickCode) {
            files.clear()

            val clip = data.clipData
            if (clip != null) {
                for (i in 0 until clip.itemCount) {
                    files.add(clip.getItemAt(i).uri)
                }
            } else {
                data.data?.let { files.add(it) }
            }

            status.text = "Выбрано книг: ${files.size}"
            updateButton()
        }

        if (requestCode == folderCode) {
            folder = data.data
            try {
                contentResolver.takePersistableUriPermission(
                    data.data!!,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {}

            folderButton.text = "✓  ПАПКА СОХРАНЕНИЯ ВЫБРАНА"
            updateButton()
        }
    }

    private fun updateButton() {
        val ready = files.isNotEmpty() && folder != null
        convertButton.isEnabled = ready
        convertButton.alpha = if (ready) 1f else 0.55f
    }

    private fun startConversion() {
        if (files.isEmpty() || folder == null) return

        val queue = files.toList()
        val destination = folder!!

        convertButton.isEnabled = false
        fileButton.isEnabled = false
        folderButton.isEnabled = false
        progress.progress = 0

        executor.execute {
            var success = 0
            var failed = 0
            val errors = mutableListOf<String>()

            for ((index, uri) in queue.withIndex()) {
                runOnUiThread {
                    status.text =
                        "Обрабатываю книгу ${index + 1} из ${queue.size}…"
                    progress.progress = index * 100 / queue.size
                }

                try {
                    val xml = contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: throw Exception("Не удалось прочитать файл")

                    val book = Fb2Parser.parse(xml)
                    val epub = EpubWriter.create(book)
                    val filename = safeFilename(book.title) + ".epub"

                    saveToFolder(destination, filename, epub)
                    success++
                } catch (e: Exception) {
                    failed++
                    errors.add(
                        "${index + 1}. ${e.message ?: "Неизвестная ошибка"}"
                    )
                }

                runOnUiThread {
                    progress.progress = (index + 1) * 100 / queue.size
                }
            }

            runOnUiThread {
                status.text =
                    "КОНВЕРТАЦИЯ ЗАВЕРШЕНА\n\n" +
                    "Успешно: $success\n" +
                    "Ошибок: $failed\n\n" +
                    if (errors.isEmpty()) {
                        "Все книги сохранены!"
                    } else {
                        errors.take(8).joinToString("\n")
                    }

                convertButton.isEnabled = true
                fileButton.isEnabled = true
                folderButton.isEnabled = true

                Toast.makeText(
                    this,
                    "Готово! Создано книг: $success",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun safeFilename(name: String): String {
        return name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim()
            .take(100)
            .ifBlank { "book" }
    }

    private fun saveToFolder(
        tree: Uri,
        filename: String,
        bytes: ByteArray
    ) {
        val parent = DocumentsContract.buildDocumentUriUsingTree(
            tree,
            DocumentsContract.getTreeDocumentId(tree)
        )

        val existing = contentResolver.query(
            parent,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null
        )

        var finalName = filename
        var number = 1

        existing?.use { cursor ->
            val column = cursor.getColumnIndex(
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            )
            while (cursor.moveToNext()) {
                if (column >= 0 && cursor.getString(column) == finalName) {
                    finalName = filename.removeSuffix(".epub") +
                        "_$number.epub"
                    number++
                }
            }
        }

        val document = DocumentsContract.createDocument(
            contentResolver,
            parent,
            "application/epub+zip",
            finalName
        ) ?: throw Exception("Не удалось создать файл $finalName")

        contentResolver.openOutputStream(document, "w")?.use {
            it.write(bytes)
        } ?: throw Exception("Не удалось записать $finalName")
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
    }
}

class ParchmentView(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        paint.shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(
                Color.rgb(239, 217, 168),
                Color.rgb(204, 165, 104),
                Color.rgb(235, 210, 161)
            ),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
    }
}

data class TocEntry(
    val id: String,
    val title: String,
    val level: Int
)

data class Book(
    val title: String,
    val author: String,
    val html: String,
    val toc: List<TocEntry>,
    val cover: ByteArray?
)

object Fb2Parser {

    private fun esc(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    fun parse(xml: String): Book {
        val p = Xml.newPullParser()
        p.setInput(xml.reader())

        var title = ""
        var author = ""
        var coverRef = ""
        var cover: ByteArray? = null

        val body = StringBuilder()
        val toc = mutableListOf<TocEntry>()
        val binaries = HashMap<String, ByteArray>()

        var inBody = false
        var inTitle = false
        var inAuthor = false
        var inParagraph = false
        var inHeading = false
        var inBinary = false

        val paragraph = StringBuilder()
        val heading = StringBuilder()
        val binaryText = StringBuilder()
        var binaryId = ""

        var sectionLevel = 0
        var sectionCounter = 0
        val sectionIds = ArrayDeque<String>()

        while (p.eventType != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> {
                    when (p.name) {
                        "book-title" -> inTitle = true
                        "author" -> inAuthor = true
                        "body" -> inBody = true

                        "section" -> if (inBody) {
                            sectionLevel++
                            sectionCounter++
                            val id = "section$sectionCounter"
                            sectionIds.push(id)
                            body.append("<section>")
                        }

                        "title" -> if (inBody) {
                            inHeading = true
                            heading.setLength(0)
                        }

                        "p" -> if (inBody) {
                            inParagraph = true
                            paragraph.setLength(0)
                        }

                        "empty-line" -> if (inBody) {
                            body.append("<p></p>")
                        }

                        "strong" -> if (inParagraph) paragraph.append("<strong>")
                        "emphasis" -> if (inParagraph) paragraph.append("<em>")
                        "strikethrough" -> if (inParagraph) paragraph.append("<s>")
                        "sub" -> if (inParagraph) paragraph.append("<sub>")
                        "sup" -> if (inParagraph) paragraph.append("<sup>")
                        "code" -> if (inParagraph) paragraph.append("<code>")

                        "image" -> {
                            if (coverRef.isEmpty()) {
                                coverRef = p.getAttributeValue(
                                    "http://www.w3.org/1999/xlink",
                                    "href"
                                )?.removePrefix("#") ?: ""
                            }
                        }

                        "binary" -> {
                            inBinary = true
                            binaryId = p.getAttributeValue(null, "id") ?: ""
                            binaryText.setLength(0)
                        }
                    }
                }

                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    val t = p.text ?: ""
                    when {
                        inBinary -> binaryText.append(t)
                        inTitle -> title += t
                        inAuthor -> author += t
                        inParagraph -> paragraph.append(esc(t))
                        inHeading -> heading.append(esc(t))
                    }
                }

                XmlPullParser.END_TAG -> {
                    when (p.name) {
                        "book-title" -> inTitle = false
                        "author" -> inAuthor = false
                        "body" -> inBody = false

                        "section" -> if (inBody && sectionLevel > 0) {
                            body.append("</section>")
                            if (!sectionIds.isEmpty()) sectionIds.pop()
                            sectionLevel--
                        }

                        "title" -> if (inHeading) {
                            val headingText = heading.toString()
                                .replace(Regex("<[^>]*>"), "")
                            val id = if (!sectionIds.isEmpty()) {
                                sectionIds.peek()
                            } else {
                                "heading${toc.size + 1}"
                            }

                            if (headingText.isNotBlank()) {
                                toc.add(
                                    TocEntry(
                                        id,
                                        headingText,
                                        sectionLevel
                                    )
                                )
                            }

                            body.append("<h2 id=\"")
                                .append(id)
                                .append("\">")
                                .append(heading)
                                .append("</h2>")
                            inHeading = false
                        }

                        "p" -> if (inParagraph) {
                            body.append("<p>")
                                .append(paragraph)
                                .append("</p>")
                            inParagraph = false
                        }

                        "strong" -> if (inParagraph) paragraph.append("</strong>")
                        "emphasis" -> if (inParagraph) paragraph.append("</em>")
                        "strikethrough" -> if (inParagraph) paragraph.append("</s>")
                        "sub" -> if (inParagraph) paragraph.append("</sub>")
                        "sup" -> if (inParagraph) paragraph.append("</sup>")
                        "code" -> if (inParagraph) paragraph.append("</code>")

                        "binary" -> {
                            try {
                                binaries[binaryId] = Base64.decode(
                                    binaryText.toString(),
                                    Base64.DEFAULT
                                )
                            } catch (_: Exception) {}
                            inBinary = false
                        }
                    }
                }
            }
            p.next()
        }

        cover = binaries[coverRef]

        return Book(
            title.trim().ifBlank { "Без названия" },
            author.trim(),
            body.toString(),
            toc,
            cover
        )
    }
}

object EpubWriter {

    private fun esc(s: String): St