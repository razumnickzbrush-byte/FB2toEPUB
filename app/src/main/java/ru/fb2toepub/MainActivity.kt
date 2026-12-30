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
        val sectionLevels = ArrayDeque<Int>()

        var paragraph: StringBuilder? = null
        var heading: StringBuilder? = null
        var inSectionTitle = false
        var inTitleParagraph = false
        var binaryId = ""
        var inBinary = false
        val binaryText = StringBuilder()
        var sectionCounter = 0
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
                            if (inBody && ref.isNotBlank() && !inSectionTitle) {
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
                            val level = sectionStack.size
                            sectionLevels.addLast(level)
                            body.append("<section id=\"$sectionId\">")
                        }
                        "title" -> if (inBody) {
                            inSectionTitle = true
                            heading = StringBuilder()
                        }
                        "p" -> if (inBody) {
                            if (inSectionTitle) {
                                inTitleParagraph = true
                                heading?.append(" ")
                            } else {
                                paragraph = StringBuilder()
                                paragraphDepth++
                            }
                        }
                        "empty-line" -> if (inBody && !inSectionTitle) body.append("<p></p>")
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
                        inSectionTitle -> heading?.append(esc(value))
                        paragraph != null -> paragraph.append(esc(value))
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
                        "author" -> if (inAuthor) inAuthor = false
                        "body" -> inBody = false
                        "coverpage" -> inCoverPage = false
                        "title" -> if (inBody && inSectionTitle) {
                            val text = heading?.toString()?.trim().orEmpty()
                            val sectionId = sectionStack.lastOrNull()
                            val level = sectionLevels.lastOrNull() ?: 1
                            if (text.isNotEmpty() && sectionId != null) {
                                toc.add(TocEntry(sectionId, text, level))
                            }
                            inSectionTitle = false
                            inTitleParagraph = false
                            heading = null
                        }
                        "p" -> if (inBody) {
                            if (inTitleParagraph) {
                                inTitleParagraph = false
                            } else if (paragraph != null) {
                                body.append("<p>")
                                body.append(paragraph.toString())
                                body.append("</p>")
                                paragraph = null
                                if (paragraphDepth > 0) paragraphDepth--
                            }
                        }
                        "section" -> if (inBody) {
                            body.append("</section>")
                            sectionStack.removeLastOrNull()
                            sectionLevels.removeLastOrNull()
                        }
                        "binary" -> if (inBinary) {
                            inBinary = false
                            val clean = binaryText.toString().replace(Regex("\\s"), "")
                            try {
                                val decoded = Base64.decode(clean, Base64.DEFAULT)
                                if (binaryId.isNotBlank()) {
                                    binaries[binaryId] = decoded
                                }
                            } catch (_: Exception) {
                            }
                            binaryText.setLength(0)
                        }
                    }
                }
            }
            parser.next()
        }

        val images = mutableListOf<BookImage>()
        for ((id, data) in binaries) {
            val lower = id.lowercase()
            val ext = when {
                lower.contains("png") -> "png"
                lower.contains("gif") -> "gif"
                else -> "jpg"
            }
            val mime = when (ext) {
                "png" -> "image/png"
                "gif" -> "image/gif"
                else -> "image/jpeg"
            }
            val safeId = id.replace(Regex("[^A-Za-z0-9_.-]"), "_")
            images.add(BookImage(safeId, data, ext, mime))
        }

        var cover: BookImage? = null
        if (coverRef.isNotBlank()) {
            val safeRef = coverRef.replace(Regex("[^A-Za-z0-9_.-]"), "_")
            cover = images.firstOrNull { it.id == safeRef }
        }

        val author = authorParts
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .trim()

        val html = body.toString()
            .ifBlank { "<section><p>Текст книги отсутствует.</p></section>" }

        return Book(
            title = title.trim().ifBlank { "Без названия" },
            author = author.ifBlank { "Неизвестный автор" },
            html = html,
            toc = toc,
            cover = cover,
            images = images
        )
    }
}

object EpubWriter {

    private const val CONTAINER_XML = """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles>
    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
  </rootfiles>
</container>
"""

    private fun esc(value: String): String =
        value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    fun create(book: Book): ByteArray {
        val uuid = "urn:uuid:" + UUID.randomUUID().toString()
        val now = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date())

        val htmlContent = buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?>""")
            append("""<!DOCTYPE html>""")
            append("""<html xmlns="http://www.w3.org/1999/xhtml">""")
            append("""<head><meta charset="UTF-8"/>""")
            append("""<title>${esc(book.title)}</title>""")
            append("""<link rel="stylesheet" type="text/css" href="style.css"/>""")
            append("""</head><body>""")
            append(book.html)
            append("</body></html>")
        }

        val manifestItems = StringBuilder()
        manifestItems.append("""<item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>""")
        manifestItems.append("""<item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>""")
        manifestItems.append("""<item id="style" href="style.css" media-type="text/css"/>""")
        manifestItems.append("""<item id="text" href="text.xhtml" media-type="application/xhtml+xml"/>""")

        val imageItems = mutableListOf<ZipEntryData>()
        for (img in book.images) {
            val itemId = "img_" + img.id.replace(Regex("[^A-Za-z0-9_]"), "_")
            manifestItems.append(
                """<item id="$itemId" href="images/${esc(img.id)}" media-type="${img.mimeType}"/>"""
            )
            imageItems.add(ZipEntryData("OEBPS/images/${img.id}", img.bytes))
        }

        val coverMeta = if (book.cover != null) {
            """<meta name="cover" content="img_${book.cover.id.replace(Regex("[^A-Za-z0-9_]"), "_")}"/>"""
        } else ""

        val opf = buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?>""")
            append("""<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="bookid">""")
            append("""<metadata xmlns:dc="http://purl.org/dc/elements/1.1/">""")
            append("""<dc:identifier id="bookid">$uuid</dc:identifier>""")
            append("""<dc:title>${esc(book.title)}</dc:title>""")
            append("""<dc:creator>${esc(book.author)}</dc:creator>""")
            append("""<dc:language>ru</dc:language>""")
            append("""<dc:date>$now</dc:date>""")
            append(coverMeta)
            append("""</metadata>""")
            append("""<manifest>""")
            append(manifestItems)
            append("""</manifest>""")
            append("""<spine toc="ncx">""")
            append("""<itemref idref="text"/>""")
            append("""</spine>""")
            append("""</package>""")
        }

        val nav = buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?>""")
            append("""<!DOCTYPE html>""")
            append("""<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">""")
            append("""<head><meta charset="UTF-8"/><title>Оглавление</title>""")
            append("""<link rel="stylesheet" type="text/css" href="style.css"/></head><body>""")
            append("""<nav epub:type="toc" id="toc"><h1>Оглавление</h1><ol>""")
            if (book.toc.isEmpty()) {
                append("""<li><a href="text.xhtml">Начало</a></li>""")
            } else {
                append(buildNavList(book.toc, 0, 1))
            }
            append("""</ol></nav></body></html>""")
        }

        val maxDepth = if (book.toc.isEmpty()) 1 else book.toc.maxOf { it.level }
        val ncx = buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?>""")
            append("""<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">""")
            append("""<head>""")
            append("""<meta name="dtb:uid" content="$uuid"/>""")
            append("""<meta name="dtb:depth" content="$maxDepth"/>""")
            append("""<meta name="dtb:totalPageCount" content="0"/>""")
            append("""<meta name="dtb:maxPageNumber" content="0"/>""")
            append("""</head>""")
            append("""<docTitle><text>${esc(book.title)}</text></docTitle>""")
            append("""<docAuthor><text>${esc(book.author)}</text></docAuthor>""")
            append("""<navMap>""")
            if (book.toc.isEmpty()) {
                append("""<navPoint id="navPoint-1" playOrder="1"><navLabel><text>Начало</text></navLabel><content src="text.xhtml"/></navPoint>""")
            } else {
                append(buildNcxPoints(book.toc))
            }
            append("""</navMap></ncx>""")
        }

        val style = """
            body { font-family: serif; line-height: 1.5; margin: 1em; }
            h1, h2, h3, h4, h5, h6 { font-family: serif; margin-top: 1.2em; margin-bottom: 0.6em; }
            p { text-align: justify; text-indent: 1.5em; margin: 0.4em 0; }
            img { max-width: 100%; height: auto; }
            section { margin-bottom: 1.5em; }
        """.trimIndent()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            fun put(name: String, bytes: ByteArray) {
                val entry = ZipEntry(name)
                entry.method = ZipEntry.STORED
                entry.size = bytes.size.toLong()
                entry.compressedSize = bytes.size.toLong()
                val crc = CRC32()
                crc.update(bytes)
                entry.crc = crc.value
                zip.putNextEntry(entry)
                zip.write(bytes)
                zip.closeEntry()
            }

            put("mimetype", "application/epub+zip".toByteArray(Charsets.UTF_8))
            put("META-INF/container.xml", CONTAINER_XML.toByteArray(Charsets.UTF_8))
            put("OEBPS/content.opf", opf.toByteArray(Charsets.UTF_8))
            put("OEBPS/nav.xhtml", nav.toByteArray(Charsets.UTF_8))
            put("OEBPS/toc.ncx", ncx.toByteArray(Charsets.UTF_8))
            put("OEBPS/style.css", style.toByteArray(Charsets.UTF_8))
            put("OEBPS/text.xhtml", htmlContent.toByteArray(Charsets.UTF_8))
            for (item in imageItems) {
                put(item.name, item.bytes)
            }
        }
        return baos.toByteArray()
    }

    private data class ZipEntryData(val name: String, val bytes: ByteArray)

    private fun buildNavList(toc: List<TocEntry>, startIndex: Int, level: Int): String {
        val sb = StringBuilder()
        var i = startIndex
        while (i < toc.size) {
            val entry = toc[i]
            if (entry.level < level) break
            if (entry.level > level) {
                i++
                continue
            }
            sb.append("<li><a href=\"text.xhtml#${esc(entry.id)}\">${esc(entry.title)}</a>")
            val nextIndex = i + 1
            if (nextIndex < toc.size && toc[nextIndex].level > level) {
                sb.append("<ol>")
                sb.append(buildNavList(toc, nextIndex, level + 1))
                sb.append("</ol>")
                i = findNextAtOrAbove(toc, nextIndex, level)
            } else {
                i = nextIndex
            }
            sb.append("</li>")
        }
        return sb.toString()
    }

    private fun findNextAtOrAbove(toc: List<TocEntry>, startIndex: Int, level: Int): Int {
        var i = startIndex
        while (i < toc.size && toc[i].level > level) {
            i++
        }
        return i
    }

    private fun buildNcxPoints(toc: List<TocEntry>): String {
        val sb = StringBuilder()
        var playOrder = 0
        fun emit(startIndex: Int, level: Int): Int {
            var i = startIndex
            while (i < toc.size) {
                val entry = toc[i]
                if (entry.level < level) break
                if (entry.level > level) {
                    i++
                    continue
                }
                playOrder++
                val id = "navPoint-$playOrder"
                sb.append("""<navPoint id="$id" playOrder="$playOrder">""")
                sb.append("""<navLabel><text>${esc(entry.title)}</text></navLabel>""")
                sb.append("""<content src="text.xhtml#${esc(entry.id)}"/>""")
                val nextIndex = i + 1
                if (nextIndex < toc.size && toc[nextIndex].level > level) {
                    i = emit(nextIndex, level + 1)
                } else {
                    i = nextIndex
                }
                sb.append("</navPoint>")
            }
            return i
        }
        emit(0, 1)
        return sb.toString()
    }
}