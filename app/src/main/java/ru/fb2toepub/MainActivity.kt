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
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.TimeZone
import java.util.concurrent.Executors
import java.util.zip.CRC32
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
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            startActivityForResult(intent, pickCode)
        }

        folderButton = makeButton("✧  ВЫБРАТЬ ПАПКУ СОХРАНЕНИЯ")
        folderButton.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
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

        progress = ProgressBar(
            this,
            null,
            android.R.attr.progressBarStyleHorizontal
        ).apply {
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

    @Deprecated("Deprecated in Android API, retained for compatibility")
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
                    val uri = clip.getItemAt(i).uri
                    files.add(uri)
                    try {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    } catch (_: Exception) {
                    }
                }
            } else {
                data.data?.let { uri ->
                    files.add(uri)
                    try {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    } catch (_: Exception) {
                    }
                }
            }
            status.text = "Выбрано книг: ${files.size}"
            updateButton()
        }

        if (requestCode == folderCode) {
            val selectedFolder = data.data ?: return
            folder = selectedFolder
            try {
                val flags = data.flags and
                    (Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                contentResolver.takePersistableUriPermission(selectedFolder, flags)
            } catch (_: Exception) {
            }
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
        val destination = folder ?: return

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
                    status.text = "Обрабатываю книгу ${index + 1} из ${queue.size}…"
                    progress.progress = index * 100 / queue.size
                }

                try {
                    val sourceBytes = contentResolver.openInputStream(uri)
                        ?.use { it.readBytes() }
                        ?: throw Exception("Не удалось прочитать файл")

                    val book = Fb2Parser.parse(sourceBytes)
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

                convertButton.isEnabled = files.isNotEmpty() && folder != null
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

    private fun saveToFolder(tree: Uri, filename: String, bytes: ByteArray) {
        val parent = DocumentsContract.buildDocumentUriUsingTree(
            tree,
            DocumentsContract.getTreeDocumentId(tree)
        )

        val existingNames = mutableSetOf<String>()
        contentResolver.query(
            parent,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            val column = cursor.getColumnIndex(
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            )
            if (column >= 0) {
                while (cursor.moveToNext()) {
                    existingNames.add(cursor.getString(column))
                }
            }
        }

        var finalName = filename
        var number = 1
        while (existingNames.contains(finalName)) {
            finalName = filename.removeSuffix(".epub") + "_$number.epub"
            number++
        }

        val document = DocumentsContract.createDocument(
            contentResolver,
            parent,
            "application/epub+zip",
            finalName
        ) ?: throw Exception("Не удалось создать файл $finalName")

        try {
            contentResolver.openOutputStream(document, "w")?.use {
                it.write(bytes)
                it.flush()
            } ?: throw Exception("Не удалось записать $finalName")
        } catch (e: Exception) {
            try {
                DocumentsContract.deleteDocument(contentResolver, document)
            } catch (_: Exception) {
            }
            throw e
        }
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
            0f,
            0f,
            width.toFloat(),
            height.toFloat(),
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

data class BookImage(
    val id: String,
    val bytes: ByteArray,
    val extension: String,
    val mimeType: String
)

data class Book(
    val title: String,
    val author: String,
    val html: String,
    val toc: List<TocEntry>,
    val cover: BookImage?,
    val images: List<BookImage>
)

object Fb2Parser {

    private fun esc(value: String): String =
        value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun imageHref(parser: XmlPullParser): String {
        return (parser.getAttributeValue(
            "http://www.w3.org/1999/xlink",
            "href"
        ) ?: parser.getAttributeValue(null, "href") ?: "").removePrefix("#")
    }

    fun parse(bytes: ByteArray): Book {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        // Потоковый ввод позволяет XML-парсеру учесть encoding из FB2-заголовка.
        parser.setInput(ByteArrayInputStream(bytes), null)

        var title = ""
        val authorParts = mutableListOf<String>()
        var inTitleInfo = false
        var inBookTitle = false
        var inAuthor = false
        var inBody = false
        var inCoverPage = false
        var coverRef = ""

        val body = StringBuilder()
        val toc = mutableListOf<TocEntry>()
        val binaries = linkedMapOf<String, ByteArray>()
        val sectionStack = ArrayDeque<String>()

        var paragraph: StringBuilder? = null
        var heading: StringBuilder? = null
        var binaryId = ""
        var inBinary = false
        val binaryText = StringBuilder()
        var sectionCounter = 0
        var headingCounter = 0
        var paragraphDepth = 0

        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "title-info" -> inTitleInfo = true
                        "book-title" -> if (inTitleInfo) inBookTitle = true
                        "author" -> if (inTitleInfo) {
                            inAuthor = true
                            authorParts.clear()
                        }
                        "first-name", "middle-name", "last-name", "nickname" ->
                            if (inAuthor) authorParts.add("")
                        "body" -> inBody = true
                        "coverpage" -> if (inTitleInfo) inCoverPage = true
                        "image" -> {
                            val ref = imageHref(parser)
                            if (inCoverPage && ref.isNotBlank()) coverRef = ref
                            if (inBody && ref.isNotBlank()) {
                                val safeId = ref.replace(Regex("[^A-Za-z0-9_.-]"), "_")
                                paragraph?.append(
                                    "<img src=\"images/${esc(safeId)}\" alt=\"Иллюстрация\"/>"
                                )
                            }
                        }
                        "section" -> if (inBody) {
                            sectionCounter++
                            val sectionId = "section$sectionCounter"
                            sectionStack.addLast(sectionId)
                            body.append("<section>")
                        }
                        "title" -> if (inBody) {
                            heading = StringBuilder()
                        }
                        "p" -> if (inBody) {
                            paragraph = StringBuilder()
                            paragraphDepth++
                        }
                        "empty-line" -> if (inBody) body.append("<p></p>")
                        "strong" -> paragraph?.append("<strong>")
                        "emphasis" -> paragraph?.append("<em>")
                        "strikethrough" -> paragraph?.append("<s>")
                        "sub" -> paragraph?.append("<sub>")
                        "sup" -> paragraph?.append("<sup>")
                        "code" -> paragraph?.append("<code>")
                        "a" -> {
                            val href = parser.getAttributeValue(
                                "http://www.w3.org/1999/xlink",
                                "href"
                            ) ?: parser.getAttributeValue(null, "href")
                            if (href != null && paragraph != null) {
                                paragraph.append("<a href=\"${esc(href)}\">")
                            }
                        }
                        "binary" -> {
                            inBinary = true
                            binaryId = parser.getAttributeValue(null, "id") ?: ""
                            binaryText.setLength(0)
                        }
                    }
                }

                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    val value = parser.text ?: ""
                    when {
                        inBinary -> binaryText.append(value)
                        paragraph != null -> paragraph.append(esc(value))
                        heading != null -> heading.append(esc(value))
                        inBookTitle -> title += value
                        inAuthor && authorParts.isNotEmpty() -> {
                            authorParts[authorParts.lastIndex] =
                                authorParts.last() + value
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "title-info" -> inTitleInfo = false
                        "book-title" -> inBookTitle = false
                        "author" -> inAuthor = false
                        "body" -> inBody = false
                        "coverpage" -> inCoverPage = false

                        "section" -> if (inBody && sectionStack.isNotEmpty()) {
                            body.append("</section>")
                            sectionStack.removeLast()
                        }

                        "title" -> if (heading != null) {
                            val headingText = heading.toString()
                                .replace(Regex("<[^>]*>"), "")
                                .trim()
                            headingCounter++
                            val id = "heading$headingCounter"
                            if (headingText.isNotBlank()) {
                                toc.add(
                                    TocEntry(
                                        id,
                                        headingText,
                                        sectionStack.size
                                    )
                                )
                            }
                            body.append("<h2 id=\"")
                                .append(id)
                                .append("\">")
                                .append(heading)
                                .append("</h2>")
                            heading = null
                        }

                        "p" -> if (paragraph != null) {
                            if (heading != null) {
                                heading.append(paragraph)
                            } else {
                                body.append("<p>")
                                    .append(paragraph)
                                    .append("</p>")
                            }
                            paragraph = null
                            if (paragraphDepth > 0) paragraphDepth--
                        }

                        "strong" -> paragraph?.append("</strong>")
                        "emphasis" -> paragraph?.append("</em>")
                        "strikethrough" -> paragraph?.append("</s>")
                        "sub" -> paragraph?.append("</sub>")
                        "sup" -> paragraph?.append("</sup>")
                        "code" -> paragraph?.append("</code>")
                        "a" -> paragraph?.append("</a>")

                        "binary" -> {
                            if (binaryId.isNotBlank()) {
                                try {
                                    val decoded = Base64.decode(
                                        binaryText.toString(),
                                        Base64.DEFAULT
                                    )
                                    if (decoded.isNotEmpty()) {
                                        binaries[binaryId] = decoded
                                    }
                                } catch (_: Exception) {
                                }
                            }
                            binaryId = ""
                            inBinary = false
                            binaryText.setLength(0)
                        }
                    }
                }
            }
            parser.next()
        }

        val imageList = binaries.map { (id, bytes) ->
            val detected = detectImage(bytes)
            BookImage(
                id = id.replace(Regex("[^A-Za-z0-9_.-]"), "_"),
                bytes = bytes,
                extension = detected.first,
                mimeType = detected.second
            )
        }

        val imageByOriginalId = binaries.keys.zip(imageList).toMap()
        val rewrittenHtml = body.toString().let { html ->
            var result = html
            for ((originalId, image) in imageByOriginalId) {
                val safeId = originalId.replace(Regex("[^A-Za-z0-9_.-]"), "_")
                result = result.replace(
                    "images/${esc(safeId)}\"",
                    "images/${esc(image.id)}.${image.extension}\""
                )
            }
            result
        }

        val cover = if (coverRef.isNotBlank()) {
            imageByOriginalId[coverRef]
        } else {
            null
        }

        val author = authorParts.map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString(" ")

        return Book(
            title = title.trim().ifBlank { "Без названия" },
            author = author,
            html = rewrittenHtml,
            toc = toc.distinctBy { it.id },
            cover = cover,
            images = imageList
        )
    }

    private fun detectImage(bytes: ByteArray): Pair<String, String> {
        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte()
        ) return "png" to "image/png"

        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte()
        ) return "jpg" to "image/jpeg"

        if (bytes.size >= 6 &&
            String(bytes, 0, 3, Charsets.US_ASCII) == "GIF"
        ) return "gif" to "image/gif"

        if (bytes.size >= 12 &&
            String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP"
        ) return "webp" to "image/webp"

        return "jpg" to "image/jpeg"
    }
}

object EpubWriter {

    private fun esc(value: String): String =
        value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    fun create(book: Book): ByteArray {
        val output = ByteArrayOutputStream()
        val zip = ZipOutputStream(output)

        try {
            val mimetype = "application/epub+zip".toByteArray(Charsets.UTF_8)
            val crc = CRC32().apply { update(mimetype) }
            val mimeEntry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimetype.size.toLong()
                compressedSize = mimetype.size.toLong()
                this.crc = crc.value
            }
            zip.putNextEntry(mimeEntry)
            zip.write(mimetype)
            zip.closeEntry()

            val uid = "urn:uuid:${UUID.randomUUID()}"
            val cover = book.cover
            val coverManifest = if (cover != null) {
                """<item id="cover-image" href="images/${esc(cover.id)}.${cover.extension}" media-type="${cover.mimeType}" properties="cover-image"/>"""
            } else ""

            val coverPageManifest = if (cover != null) {
                """<item id="cover-page" href="cover.xhtml" media-type="application/xhtml+xml"/>"""
            } else ""

            val coverSpine = if (cover != null) {
                """<itemref idref="cover-page"/>"""
            } else ""

            val imageManifest = book.images.joinToString("\n") { image ->
                """<item id="img-${esc(image.id)}" href="images/${esc(image.id)}.${image.extension}" media-type="${image.mimeType}"/>"""
            }

            val navItems = book.toc.joinToString("\n") { item ->
                val indent = "  ".repeat((item.level - 1).coerceAtLeast(0))
                """<li><a href="book.xhtml#${esc(item.id)}">${
                    esc(item.title)
                }</a></li>""".let { "$indent$it" }
            }

            val coverPage = if (cover != null) {
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <html xmlns="http://www.w3.org/1999/xhtml">
                <head>
                    <title>Обложка</title>
                    <meta charset="UTF-8"/>
                    <style>
                        html, body { margin: 0; padding: 0; text-align: center; }
                        img { max-width: 100%; max-height: 98vh; object-fit: contain; }
                    </style>
                </head>
                <body>
                    <img src="images/${esc(cover.id)}.${cover.extension}" alt="Обложка книги"/>
                </body>
                </html>
                """.trimIndent()
            } else ""

            val container = """
                <?xml version="1.0" encoding="UTF-8"?>
                <container version="1.0"
                    xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                    <rootfiles>
                        <rootfile full-path="OEBPS/content.opf"
                            media-type="application/oebps-package+xml"/>
                    </rootfiles>
                </container>
            """.trimIndent()

            val nav = """
                <?xml version="1.0" encoding="UTF-8"?>
                <html xmlns="http://www.w3.org/1999/xhtml"
                    xmlns:epub="http://www.idpf.org/2007/ops">
                <head>
                    <title>Содержание</title>
                    <meta charset="UTF-8"/>
                </head>
                <body>
                    <nav epub:type="toc" id="toc">
                        <h1>Содержание</h1>
                        <ol>
                            $navItems
                        </ol>
                    </nav>
                </body>
                </html>
            """.trimIndent()

            val content = """
                <?xml version="1.0" encoding="UTF-8"?>
                <html xmlns="http://www.w3.org/1999/xhtml">
                <head>
                    <title>${esc(book.title)}</title>
                    <meta charset="UTF-8"/>
                    <style>
                        body {
                            font-family: serif;
                            line-height: 1.5;
                            margin: 5%;
                            text-align: justify;
                        }
                        h1, h2, h3 {
                            text-align: center;
                            margin-top: 1.5em;
                        }
                        p {
                            text-indent: 1.5em;
                            margin: 0.5em 0;
                        }
                        img {
                            max-width: 100%;
                            max-height: 90vh;
                            height: auto;
                        }
                        section { page-break-before: auto; }
                    </style>
                </head>
                <body>
                    <h1>${esc(book.title)}</h1>
                    ${
                        if (book.author.isNotBlank()) {
                            "<p style=\"text-align:center\">${esc(book.author)}</p>"
                        } else ""
                    }
                    ${book.html}
                </body>
                </html>
            """.trimIndent()

            val dateFormat = SimpleDateFormat(
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                Locale.US
            ).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val modified = dateFormat.format(Date())

            val opf = """
                <?xml version="1.0" encoding="UTF-8"?>
                <package xmlns="http://www.idpf.org/2007/opf"
                    version="3.0"
                    unique-identifier="book-id"
                    xml:lang="ru">
                    <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                        <dc:identifier id="book-id">$uid</dc:identifier>
                        <dc:title>${esc(book.title)}</dc:title>
                        <dc:language>ru</dc:language>
                        ${
                            if (book.author.isNotBlank()) {
                                "<dc:creator>${esc(book.author)}</dc:creator>"
                            } else ""
                        }
                        <meta property="dcterms:modified">$modified</meta>
                    </metadata>
                    <manifest>
                        <item id="nav" href="nav.xhtml"
                            media-type="application/xhtml+xml"
                            properties="nav"/>
                        <item id="book" href="book.xhtml"
                            media-type="application/xhtml+xml"/>
                        $coverPageManifest
                        $coverManifest
                        $imageManifest
                    </manifest>
                    <spine>
                        $coverSpine
                        <itemref idref="book"/>
                    </spine>
                </package>
            """.trimIndent()

            fun addEntry(path: String, data: ByteArray) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(data)
                zip.closeEntry()
            }

            addEntry(
                "META-INF/container.xml",
                container.toByteArray(Charsets.UTF_8)
            )
            addEntry(
                "OEBPS/content.opf",
                opf.toByteArray(Charsets.UTF_8)
            )
            addEntry(
                "OEBPS/nav.xhtml",
                nav.toByteArray(Charsets.UTF_8)
            )
            addEntry(
                "OEBPS/book.xhtml",
                content.toByteArray(Charsets.UTF_8)
            )

            if (cover != null) {
                addEntry(
                    "OEBPS/cover.xhtml",
                    coverPage.toByteArray(Charsets.UTF_8)
                )
            }

            for (image in book.images) {
                addEntry(
                    "OEBPS/images/${image.id}.${image.extension}",
                    image.bytes
                )
            }

            zip.finish()
        } finally {
            zip.close()
        }

        return output.toByteArray()
    }
}
