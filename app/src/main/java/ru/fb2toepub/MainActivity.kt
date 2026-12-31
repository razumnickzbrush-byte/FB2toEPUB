package ru.fb2toepub

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.MotionEvent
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
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.random.Random

class MainActivity : Activity() {

    private val files = mutableListOf<Uri>()
    private var folder: Uri? = null
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private lateinit var convertButton: Button
    private lateinit var folderButton: Button
    private lateinit var fileFb2Button: Button
    private lateinit var fileEpubButton: Button
    private lateinit var bionicButton: Button
    private lateinit var thickButton: Button
    private var bionicEnabled = false
    private var thickEnabled = false
    private var epubMode = false
    private val executor = Executors.newSingleThreadExecutor()
    private val pickFb2Code = 100
    private val pickEpubCode = 102
    private val folderCode = 101

    private val brown = Color.rgb(78, 43, 23)
    private val darkBrown = Color.rgb(48, 25, 14)
    private val gold = Color.rgb(177, 127, 55)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
    }

    private fun buildInterface() {
        val root = FrameLayout(this)

        root.addView(
            ParchmentView(this),
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(26, 42, 26, 42)
        }

        content.addView(makeOrnament())

        content.addView(TextView(this).apply {
            text = "FB2  →  EPUB"
            textSize = 34f
            gravity = Gravity.CENTER
            typeface = Typeface.create("serif", Typeface.BOLD)
            setTextColor(darkBrown)
            setShadowLayer(1.5f, 0f, 1.5f, Color.argb(90, 0, 0, 0))
            setPadding(0, 6, 0, 2)
        })

        content.addView(TextView(this).apply {
            text = "СТАРИННАЯ КНИЖНАЯ МАСТЕРСКАЯ"
            textSize = 11f
            gravity = Gravity.CENTER
            letterSpacing = 0.16f
            setTextColor(brown)
            setPadding(0, 0, 0, 6)
        })

        content.addView(makeDivider())

        fileFb2Button = makeVintageButton("✧  ВЫБРАТЬ FB2 → EPUB  ✧")
        fileFb2Button.setOnClickListener {
            epubMode = false
            bionicButton.isEnabled = true
            bionicButton.alpha = 1f
            bionicButton.text = if (bionicEnabled)
                "✦  БИОНИЧЕСКИЙ ШРИФТ: ВКЛ  ✦"
            else
                "✧  БИОНИЧЕСКИЙ ШРИФТ: ВЫКЛ  ✧"
            pickFiles(pickFb2Code)
        }

        fileEpubButton = makeVintageButton("✧  ВЫБРАТЬ EPUB → EPUB (БИОНИКА)  ✧")
        fileEpubButton.setOnClickListener {
            epubMode = true
            bionicButton.isEnabled = false
            bionicButton.alpha = 0.55f
            bionicButton.text = "✦  БИОНИЧЕСКИЙ ШРИФТ: ВКЛ  ✦"
            pickFiles(pickEpubCode)
        }

        folderButton = makeVintageButton("✧  ВЫБРАТЬ ПАПКУ СОХРАНЕНИЯ  ✧")
        folderButton.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            startActivityForResult(intent, folderCode)
        }

        bionicButton = makeVintageButton("✧  БИОНИЧЕСКИЙ ШРИФТ: ВЫКЛ  ✧")
        bionicButton.setOnClickListener {
            bionicEnabled = !bionicEnabled
            bionicButton.text = if (bionicEnabled)
                "✦  БИОНИЧЕСКИЙ ШРИФТ: ВКЛ  ✦"
            else
                "✧  БИОНИЧЕСКИЙ ШРИФТ: ВЫКЛ  ✧"
        }

        thickButton = makeVintageButton("✧  ЖИРНОСТЬ: КЛАССИЧЕСКАЯ  ✧")
        thickButton.setOnClickListener {
            thickEnabled = !thickEnabled
            thickButton.text = if (thickEnabled)
                "✦  ЖИРНОСТЬ: УТОЛЩЁННАЯ  ✦"
            else
                "✧  ЖИРНОСТЬ: КЛАССИЧЕСКАЯ  ✧"
        }

        status = TextView(this).apply {
            text = "Выберите книги для превращения в EPUB"
            textSize = 15f
            gravity = Gravity.CENTER
            typeface = Typeface.create("serif", Typeface.ITALIC)
            setTextColor(darkBrown)
            setPadding(4, 26, 4, 18)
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
                android.content.res.ColorStateList.valueOf(Color.rgb(168, 134, 84))
        }

        convertButton = makeVintageButton("✦  НАЧАТЬ КОНВЕРТАЦИЮ  ✦")
        convertButton.isEnabled = false
        convertButton.alpha = 0.55f
        convertButton.setOnClickListener { startConversion() }

        content.addView(fileFb2Button)
        content.addView(fileEpubButton)
        content.addView(folderButton)
        content.addView(bionicButton)
        content.addView(thickButton)
        content.addView(status)
        content.addView(progress)
        content.addView(convertButton)

        content.addView(makeDivider())

        content.addView(TextView(this).apply {
            text = "❧  LIBRARY OF DIGITAL BOOKS  ❧"
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(brown)
            typeface = Typeface.SERIF
            setPadding(0, 4, 0, 0)
        })

        scroll.addView(content)
        root.addView(
            scroll,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        setContentView(root)
    }

    private fun pickFiles(requestCode: Int) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, requestCode)
    }

    private fun makeDivider(): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                2
            ).apply { setMargins(18, 10, 18, 18) }
            background = object : Drawable() {
                private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(140, 78, 43, 23)
                    strokeWidth = 2f
                }
                override fun draw(canvas: Canvas) {
                    val y = bounds.height() / 2f
                    canvas.drawLine(0f, y, bounds.width().toFloat(), y, p)
                }
                override fun setAlpha(alpha: Int) {}
                override fun setColorFilter(cf: ColorFilter?) {}
                @Deprecated("")
                override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
            }
        }
    }

    private fun makeOrnament(): TextView {
        return TextView(this).apply {
            text = "❦"
            textSize = 26f
            gravity = Gravity.CENTER
            setTextColor(brown)
            setPadding(0, 0, 0, 2)
        }
    }

    private fun makeVintageButton(label: String): Button {
        val b = Button(this).apply {
            text = label
            textSize = 13f
            typeface = Typeface.create("serif", Typeface.BOLD)
            setTextColor(Color.rgb(247, 226, 179))
            isAllCaps = false
            stateListAnimator = null
            setPadding(14, 14, 14, 14)
            letterSpacing = 0.05f
            background = VintageButtonDrawable(false)
            setShadowLayer(2f, 0f, 2f, Color.argb(120, 0, 0, 0))
        }
        b.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.background = VintageButtonDrawable(true)
                    v.translationY = 1.5f
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.background = VintageButtonDrawable(false)
                    v.translationY = 0f
                }
            }
            false
        }
        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        params.setMargins(0, 8, 0, 8)
        b.layoutParams = params
        return b
    }

    @Deprecated("Deprecated in Android API, retained for compatibility")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return

        if (requestCode == pickFb2Code || requestCode == pickEpubCode) {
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
                    } catch (_: Exception) {}
                }
            } else {
                data.data?.let { uri ->
                    files.add(uri)
                    try {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    } catch (_: Exception) {}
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
        val destination = folder ?: return
        val useEpubMode = epubMode
        val useBionic = bionicEnabled
        val useThick = thickEnabled

        convertButton.isEnabled = false
        fileFb2Button.isEnabled = false
        fileEpubButton.isEnabled = false
        folderButton.isEnabled = false
        bionicButton.isEnabled = false
        thickButton.isEnabled = false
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

                    val isZip = sourceBytes.size >= 4 &&
                            sourceBytes[0] == 'P'.code.toByte() &&
                            sourceBytes[1] == 'K'.code.toByte()

                    if (useEpubMode || isZip) {
                        if (!isZip) {
                            throw Exception("Файл не является EPUB (ZIP)")
                        }
                        val outBytes = EpubBionic.bionizeEpub(sourceBytes, thick = useThick)
                        val baseName = uri.lastPathSegment
                            ?.substringAfterLast('/')
                            ?.substringAfterLast(':')
                            ?.removeSuffix(".epub")
                            ?.ifBlank { "book" } ?: "book"
                        val filename = safeFilename(baseName) + "_bionic.epub"
                        saveToFolder(destination, filename, outBytes)
                    } else {
                        val book = Fb2Parser.parse(sourceBytes, bionic = useBionic)
                        val epub = EpubWriter.create(book, thick = useThick)
                        val filename = safeFilename(book.title) + ".epub"
                        saveToFolder(destination, filename, epub)
                    }
                    success++
                } catch (e: Exception) {
                    failed++
                    errors.add("${index + 1}. ${e.message ?: "Неизвестная ошибка"}")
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
                            if (errors.isEmpty()) "Все книги сохранены!"
                            else errors.take(8).joinToString("\n")

                convertButton.isEnabled = files.isNotEmpty() && folder != null
                fileFb2Button.isEnabled = true
                fileEpubButton.isEnabled = true
                folderButton.isEnabled = true
                bionicButton.isEnabled = !epubMode
                thickButton.isEnabled = true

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
            null, null, null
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
            contentResolver, parent, "application/epub+zip", finalName
        ) ?: throw Exception("Не удалось создать файл $finalName")

        try {
            contentResolver.openOutputStream(document, "w")?.use {
                it.write(bytes); it.flush()
            } ?: throw Exception("Не удалось записать $finalName")
        } catch (e: Exception) {
            try { DocumentsContract.deleteDocument(contentResolver, document) }
            catch (_: Exception) {}
            throw e
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
    }
}

/* ---------- Пергамент с опалёнными краями ---------- */

class ParchmentView(context: android.content.Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val burnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val path = Path()
    private var cachedW = 0
    private var cachedH = 0

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        if (cachedW != width || cachedH != height) {
            rebuild(w, h)
            cachedW = width
            cachedH = height
        }

        paint.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(
                Color.rgb(239, 218, 172),
                Color.rgb(222, 192, 132),
                Color.rgb(199, 160, 100),
                Color.rgb(230, 204, 152)
            ),
            floatArrayOf(0f, 0.35f, 0.7f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, paint)
        paint.shader = null

        val rnd = Random(1337)
        for (i in 0 until 14) {
            val cx = rnd.nextFloat() * w
            val cy = rnd.nextFloat() * h
            val r = 40f + rnd.nextFloat() * 140f
            val radial = RadialGradient(
                cx, cy, r,
                intArrayOf(
                    Color.argb(30, 120, 78, 40),
                    Color.argb(0, 120, 78, 40)
                ),
                null, Shader.TileMode.CLAMP
            )
            paint.shader = radial
            canvas.drawCircle(cx, cy, r, paint)
        }
        paint.shader = null

        burnPaint.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(
                Color.argb(180, 30, 15, 5),
                Color.argb(120, 60, 30, 12),
                Color.argb(180, 30, 15, 5)
            ),
            null, Shader.TileMode.CLAMP
        )
        burnPaint.strokeWidth = 28f
        canvas.drawPath(path, burnPaint)
        burnPaint.strokeWidth = 12f
        canvas.drawPath(path, burnPaint)
        burnPaint.shader = null

        holePaint.color = Color.argb(140, 40, 20, 8)
        val edgeRnd = Random(4242)
        for (i in 0 until 9) {
            val cx = edgeRnd.nextFloat() * w
            val cy = if (edgeRnd.nextBoolean()) 4f else h - 4f
            canvas.drawCircle(cx, cy, 2f + edgeRnd.nextFloat() * 5f, holePaint)
        }
    }

    private fun rebuild(w: Float, h: Float) {
        path.reset()
        val rnd = Random(2024)
        val margin = 12f
        val step = 26f

        val pts = mutableListOf<PointF>()
        var x = margin
        while (x < w - margin) {
            pts.add(PointF(x, margin + rnd.nextFloat() * 10f - 5f))
            x += step
        }
        var y = margin
        while (y < h - margin) {
            pts.add(PointF(w - margin + rnd.nextFloat() * 10f - 5f, y))
            y += step
        }
        x = w - margin
        while (x > margin) {
            pts.add(PointF(x, h - margin + rnd.nextFloat() * 10f - 5f))
            x -= step
        }
        y = h - margin
        while (y > margin) {
            pts.add(PointF(margin + rnd.nextFloat() * 10f - 5f, y))
            y -= step
        }

        if (pts.isEmpty()) return
        path.moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) {
            val p0 = pts[i - 1]
            val p1 = pts[i]
            path.quadTo(p0.x, p0.y, (p0.x + p1.x) / 2f, (p0.y + p1.y) / 2f)
        }
        path.close()
    }
}

/* ---------- Винтажная кнопка ---------- */

class VintageButtonDrawable(private val pressed: Boolean) : Drawable() {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val path = Path()
    private val innerPath = Path()

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0 || h <= 0) return

        buildPath(path, 0f, 0f, w, h, 14f)
        buildPath(innerPath, 5f, 5f, w - 5f, h - 5f, 10f)

        val top = if (pressed) Color.rgb(52, 27, 14) else Color.rgb(96, 58, 28)
        val bottom = if (pressed) Color.rgb(78, 43, 23) else Color.rgb(58, 32, 16)

        fillPaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(top, bottom, top),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, fillPaint)
        fillPaint.shader = null

        glossPaint.shader = LinearGradient(
            0f, 0f, 0f, h * 0.45f,
            intArrayOf(Color.argb(90, 255, 235, 190), Color.argb(0, 255, 235, 190)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(innerPath, glossPaint)
        glossPaint.shader = null

        strokePaint.color = Color.rgb(190, 140, 60)
        strokePaint.strokeWidth = 2.5f
        canvas.drawPath(path, strokePaint)
        strokePaint.color = Color.argb(130, 240, 200, 120)
        strokePaint.strokeWidth = 1.2f
        canvas.drawPath(innerPath, strokePaint)
    }

    private fun buildPath(p: Path, l: Float, t: Float, r: Float, b: Float, cut: Float) {
        p.reset()
        p.moveTo(l + cut, t)
        p.lineTo(r - cut, t)
        p.lineTo(r, t + cut)
        p.lineTo(r, b - cut)
        p.lineTo(r - cut, b)
        p.lineTo(l + cut, b)
        p.lineTo(l, b - cut)
        p.lineTo(l, t + cut)
        p.close()
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}
    @Deprecated("")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/* ---------- Модели ---------- */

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
    val notesHtml: String,
    val toc: List<TocEntry>,
    val cover: BookImage?,
    val images: List<BookImage>
)

/* ---------- Парсер FB2 ---------- */

object Fb2Parser {

    private fun esc(value: String): String =
        value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    internal fun bionize(text: String): String {
        if (text.isBlank()) return esc(text)
        val sb = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c.isLetterOrDigit()) {
                var j = i
                while (j < text.length && (text[j].isLetterOrDigit() || text[j] == '\'' || text[j] == '-')) {
                    j++
                }
                val word = text.substring(i, j)
                val boldLen = when {
                    word.length <= 1 -> word.length
                    word.length <= 3 -> 1
                    word.length <= 6 -> 2
                    word.length <= 10 -> 3
                    else -> (word.length * 0.4).toInt().coerceAtLeast(3)
                }
                sb.append("<b>").append(esc(word.substring(0, boldLen))).append("</b>")
                sb.append(esc(word.substring(boldLen)))
                i = j
            } else {
                sb.append(esc(c.toString()))
                i++
            }
        }
        return sb.toString()
    }

    private fun imageHref(parser: XmlPullParser): String {
        return (parser.getAttributeValue(
            "http://www.w3.org/1999/xlink", "href"
        ) ?: parser.getAttributeValue(null, "href") ?: "").removePrefix("#")
    }

    private fun linkHref(parser: XmlPullParser): String {
        return parser.getAttributeValue(
            "http://www.w3.org/1999/xlink", "href"
        ) ?: parser.getAttributeValue(null, "href") ?: ""
    }

    fun parse(bytes: ByteArray, bionic: Boolean = false): Book {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(ByteArrayInputStream(bytes), null)

        var title = ""
        val authorParts = mutableListOf<String>()
        var inTitleInfo = false
        var inBookTitle = false
        var inAuthor = false
        var inBody = false
        var currentBodyName = ""
        var inNotesBody = false
        var inCoverPage = false
        var coverRef = ""

        val body = StringBuilder()
        val notesBody = StringBuilder()
        val toc = mutableListOf<TocEntry>()
        val binaries = linkedMapOf<String, ByteArray>()
        val sectionStack = ArrayDeque<String>()
        val sectionLevels = ArrayDeque<Int>()

        var paragraph: StringBuilder? = null
        var heading: StringBuilder? = null
        var subtitleBuf: StringBuilder? = null
        var inSectionTitle = false
        var inSubtitle = false
        var inTitleParagraph = false
        var binaryId = ""
        var inBinary = false
        val binaryText = StringBuilder()
        var sectionCounter = 0
        var subtitleCounter = 0
        var paragraphDepth = 0
        var bodySectionOpened = false

        val noteRefMap = LinkedHashMap<String, Int>()
        var noteCounter = 0

        fun appendToCurrent(s: String) {
            if (inNotesBody) notesBody.append(s) else body.append(s)
        }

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
                        "body" -> {
                            inBody = true
                            currentBodyName = parser.getAttributeValue(null, "name") ?: ""
                            inNotesBody = currentBodyName == "notes"
                            bodySectionOpened = false
                            if (inNotesBody) {
                                notesBody.append("<section id=\"notes\">")
                            }
                        }
                        "coverpage" -> if (inTitleInfo) inCoverPage = true
                        "image" -> {
                            val ref = imageHref(parser)
                            if (inCoverPage && ref.isNotBlank()) coverRef = ref
                            if (inBody && !inNotesBody && ref.isNotBlank() && !inSectionTitle) {
                                val safeId = ref.replace(Regex("[^A-Za-z0-9_.-]"), "_")
                                val imgTag = "<img src=\"images/${esc(safeId)}\" alt=\"Иллюстрация\"/>"
                                if (paragraph != null) {
                                    paragraph.append(imgTag)
                                } else {
                                    if (!bodySectionOpened) {
                                        appendToCurrent("<section>")
                                        bodySectionOpened = true
                                    }
                                    appendToCurrent(imgTag)
                                }
                            }
                        }
                        "section" -> if (inBody) {
                            sectionCounter++
                            val sectionId = "section$sectionCounter"
                            sectionStack.addLast(sectionId)
                            val level = sectionStack.size
                            sectionLevels.addLast(level)
                            appendToCurrent("<section id=\"$sectionId\">")
                        }
                        "title" -> if (inBody && !inNotesBody) {
                            inSectionTitle = true
                            heading = StringBuilder()
                        }
                        "subtitle" -> if (inBody && !inNotesBody) {
                            inSubtitle = true
                            subtitleBuf = StringBuilder()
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
                        "empty-line" -> if (inBody && !inSectionTitle) {
                            appendToCurrent("<p></p>")
                        }
                        "strong" -> paragraph?.append("<strong>")
                        "emphasis" -> paragraph?.append("<em>")
                        "strikethrough" -> paragraph?.append("<s>")
                        "sub" -> paragraph?.append("<sub>")
                        "sup" -> paragraph?.append("<sup>")
                        "code" -> paragraph?.append("<code>")
                        "a" -> {
                            val href = linkHref(parser)
                            val type = parser.getAttributeValue(null, "type") ?: ""
                            if (href.isNotBlank() && paragraph != null) {
                                if (type == "note" && inBody && !inNotesBody) {
                                    val refId = href.removePrefix("#")
                                    val num = noteRefMap.getOrPut(refId) {
                                        noteCounter++
                                        noteCounter
                                    }
                                    paragraph.append(
                                        "<a epub:type=\"noteref\" id=\"ref-$num\" " +
                                                "href=\"#note-$num\">[$num]</a>"
                                    )
                                } else {
                                    paragraph.append("<a href=\"${esc(href)}\">")
                                }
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
                        inSubtitle -> subtitleBuf?.append(esc(value))
                        inSectionTitle -> heading?.append(esc(value))
                        paragraph != null -> paragraph.append(
                            if (bionic) bionize(value) else esc(value)
                        )
                        inBody && !inNotesBody && value.isNotBlank() -> {
                            // текст вне <p> (например, вступление)
                            if (!bodySectionOpened) {
                                appendToCurrent("<section>")
                                bodySectionOpened = true
                            }
                            appendToCurrent("<p>")
                            appendToCurrent(if (bionic) bionize(value) else esc(value))
                            appendToCurrent("</p>")
                        }
                        inNotesBody && value.isNotBlank() -> {
                            appendToCurrent("<p>")
                            appendToCurrent(esc(value))
                            appendToCurrent("</p>")
                        }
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
                        "body" -> {
                            if (inNotesBody) {
                                notesBody.append("</section>")
                            } else if (bodySectionOpened) {
                                body.append("</section>")
                            }
                            inBody = false
                            inNotesBody = false
                            currentBodyName = ""
                            bodySectionOpened = false
                        }
                        "coverpage" -> inCoverPage = false
                        "title" -> if (inBody && inSectionTitle) {
                            val text = heading?.toString()?.trim().orEmpty()
                            val sectionId = sectionStack.lastOrNull()
                            val level = sectionLevels.lastOrNull() ?: 1
                            if (text.isNotEmpty() && sectionId != null) {
                                toc.add(TocEntry(sectionId, text, level))
                                appendToCurrent("<h1>$text</h1>")
                            }
                            inSectionTitle = false
                            inTitleParagraph = false
                            heading = null
                        }
                        "subtitle" -> if (inBody && inSubtitle) {
                            val text = subtitleBuf?.toString()?.trim().orEmpty()
                            if (text.isNotEmpty()) {
                                subtitleCounter++
                                val subId = "subtitle$subtitleCounter"
                                val level = (sectionLevels.lastOrNull() ?: 1) + 1
                                toc.add(TocEntry(subId, text, level))
                                appendToCurrent("<h2 class=\"subtitle\" id=\"$subId\">$text</h2>")
                            }
                            inSubtitle = false
                            subtitleBuf = null
                        }
                        "p" -> if (inBody) {
                            if (inTitleParagraph) {
                                inTitleParagraph = false
                            } else if (paragraph != null) {
                                appendToCurrent("<p>")
                                appendToCurrent(paragraph.toString())
                                appendToCurrent("</p>")
                                paragraph = null
                                if (paragraphDepth > 0) paragraphDepth--
                            }
                        }
                        "section" -> if (inBody) {
                            appendToCurrent("</section>")
                            sectionStack.removeLastOrNull()
                            sectionLevels.removeLastOrNull()
                        }
                        "binary" -> if (inBinary) {
                            inBinary = false
                            val clean = binaryText.toString().replace(Regex("\\s"), "")
                            try {
                                val decoded = Base64.decode(clean, Base64.DEFAULT)
                                if (binaryId.isNotBlank()) binaries[binaryId] = decoded
                            } catch (_: Exception) {}
                            binaryText.setLength(0)
                        }
                    }
                }
            }
            parser.next()
        }

        var notesHtml = ""
        if (notesBody.isNotEmpty()) {
            var counter = 0
            val transformed = notesBody.toString().replace(
                Regex("<section[^>]*>")
            ) {
                counter++
                "<div class=\"note\" id=\"note-$counter\">"
            }.replace(
                Regex("</section>")
            ) {
                val n = counter
                "<a class=\"backref\" href=\"#ref-$n\">↩</a></div>"
            }
            notesHtml = transformed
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
            notesHtml = notesHtml,
            toc = toc,
            cover = cover,
            images = images
        )
    }
}

/* ---------- Генератор EPUB ---------- */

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

    fun create(book: Book, thick: Boolean = false): ByteArray {
        val uuid = "urn:uuid:" + UUID.randomUUID().toString()
        val now = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date())

        // Проставляем якоря страниц каждые ~1800 символов
        val (pagedHtml, pageCount) = injectPageAnchors(book.html, 1800)

        val htmlContent = buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?>""")
            append("""<!DOCTYPE html>""")
            append("""<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">""")
            append("""<head><meta charset="UTF-8"/>""")
            append("""<title>${esc(book.title)}</title>""")
            append("""<link rel="stylesheet" type="text/css" href="style.css"/>""")
            append("""</head><body>""")
            append(pagedHtml)
            append(book.notesHtml)
            append("</body></html>")
        }

        val coverHtml = if (book.cover != null) {
            buildString {
                append("""<?xml version="1.0" encoding="UTF-8"?>""")
                append("""<!DOCTYPE html>""")
                append("""<html xmlns="http://www.w3.org/1999/xhtml">""")
                append("""<head><meta charset="UTF-8"/><title>Обложка</title>""")
                append("""<link rel="stylesheet" type="text/css" href="style.css"/></head><body>""")
                append("""<div style="text-align:center; margin:0; padding:0;">""")
                append("""<img src="images/${esc(book.cover.id)}" alt="Обложка" style="max-width:100%; max-height:100%;"/></div>""")
                append("""</body></html>""")
            }
        } else null

        val manifestItems = StringBuilder()
        manifestItems.append("""<item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>""")
        manifestItems.append("""<item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>""")
        manifestItems.append("""<item id="style" href="style.css" media-type="text/css"/>""")
        manifestItems.append("""<item id="text" href="text.xhtml" media-type="application/xhtml+xml"/>""")
        if (coverHtml != null) {
            manifestItems.append("""<item id="coverpage" href="cover.xhtml" media-type="application/xhtml+xml"/>""")
        }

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
            append("""<meta name="page-progression-direction" content="ltr"/>""")
            append(coverMeta)
            append("""</metadata>""")
            append("""<manifest>""")
            append(manifestItems)
            append("""</manifest>""")
            append("""<spine toc="ncx">""")
            if (coverHtml != null) {
                append("""<itemref idref="coverpage" linear="yes"/>""")
            }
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
            append("""</ol></nav>""")
            if (book.notesHtml.isNotBlank()) {
                append("""<nav epub:type="landmarks" hidden="hidden"><ol>""")
                append("""<li><a epub:type="notes" href="text.xhtml#notes">Сноски</a></li>""")
                append("""</ol></nav>""")
            }
            append("""</body></html>""")
        }

        val maxDepth = if (book.toc.isEmpty()) 1 else book.toc.maxOf { it.level }
        val ncx = buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?>""")
            append("""<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">""")
            append("""<head>""")
            append("""<meta name="dtb:uid" content="$uuid"/>""")
            append("""<meta name="dtb:depth" content="$maxDepth"/>""")
            append("""<meta name="dtb:totalPageCount" content="$pageCount"/>""")
            append("""<meta name="dtb:maxPageNumber" content="$pageCount"/>""")
            append("""</head>""")
            append("""<docTitle><text>${esc(book.title)}</text></docTitle>""")
            append("""<docAuthor><text>${esc(book.author)}</text></docAuthor>""")
            append("""<navMap>""")
            if (book.toc.isEmpty()) {
                append("""<navPoint id="navPoint-1" playOrder="1"><navLabel><text>Начало</text></navLabel><content src="text.xhtml"/></navPoint>""")
            } else {
                append(buildNcxPoints(book.toc))
            }
            append("""</navMap>""")
            if (pageCount > 0) {
                append("""<pageList>""")
                for (p in 1..pageCount) {
                    append("""<pageTarget id="page-$p" type="normal" value="$p">""")
                    append("""<navLabel><text>$p</text></navLabel>""")
                    append("""<content src="text.xhtml#page-$p"/>""")
                    append("""</pageTarget>""")
                }
                append("""</pageList>""")
            }
            append("""</ncx>""")
        }

        val boldWeight = if (thick) "900" else "700"
        val boldExtra = if (thick) "text-shadow: 0 0 0.3px currentColor;" else ""

        val style = """
            body { font-family: serif; line-height: 1.5; margin: 1em; }
            h1 { font-family: serif; margin-top: 1.2em; margin-bottom: 0.6em; }
            h2.subtitle { font-family: serif; font-size: 1.15em; font-style: italic; margin: 0.9em 0 0.5em 0; }
            p { text-align: justify; text-indent: 1.5em; margin: 0.4em 0; }
            img { max-width: 100%; height: auto; }
            section { margin-bottom: 1.5em; }
            b { font-weight: $boldWeight; $boldExtra }
            a[epub|type~="noteref"] { text-decoration: none; vertical-align: super; font-size: 0.75em; }
            div.note { margin: 0.5em 0; padding-left: 1em; border-left: 2px solid #999; font-size: 0.9em; }
            a.backref { text-decoration: none; margin-left: 0.4em; font-size: 0.9em; }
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
            if (coverHtml != null) {
                put("OEBPS/cover.xhtml", coverHtml.toByteArray(Charsets.UTF_8))
            }
            for (item in imageItems) put(item.name, item.bytes)
        }
        return baos.toByteArray()
    }

    /**
     * Вставляет <a id="page-N"/> в HTML примерно каждые step символов,
     * не разрывая теги. Возвращает (новый HTML, количество страниц).
     */
    private fun injectPageAnchors(html: String, step: Int): Pair<String, Int> {
        val sb = StringBuilder(html.length + html.length / 50)
        var sinceLast = 0
        var page = 0
        var inTag = false
        var i = 0
        while (i < html.length) {
            val c = html[i]
            if (!inTag) {
                if (c == '<') {
                    inTag = true
                    sb.append(c)
                } else {
                    if (sinceLast >= step) {
                        page++
                        sb.append("<a id=\"page-$page\"></a>")
                        sinceLast = 0
                    }
                    sb.append(c)
                    sinceLast++
                }
            } else {
                sb.append(c)
                if (c == '>') inTag = false
            }
            i++
        }
        if (page == 0) {
            page = 1
            sb.insert(0, "<a id=\"page-1\"></a>")
        }
        return sb.toString() to page
    }

    private data class ZipEntryData(val name: String, val bytes: ByteArray)

    private fun buildNavList(toc: List<TocEntry>, startIndex: Int, level: Int): String {
        val sb = StringBuilder()
        var i = startIndex
        while (i < toc.size) {
            val entry = toc[i]
            if (entry.level < level) break
            if (entry.level > level) { i++; continue }
            sb.append("<li><a href=\"text.xhtml#${esc(entry.id)}\">${esc(entry.title)}</a>")
            val nextIndex = i + 1
            if (nextIndex < toc.size && toc[nextIndex].level > level) {
                sb.append("<ol>")
                sb.append(buildNavList(toc, nextIndex, level + 1))
                sb.append("</ol>")
                i = findNextAtOrAbove(toc, nextIndex, level)
            } else i = nextIndex
            sb.append("</li>")
        }
        return sb.toString()
    }

    private fun findNextAtOrAbove(toc: List<TocEntry>, startIndex: Int, level: Int): Int {
        var i = startIndex
        while (i < toc.size && toc[i].level > level) i++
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
                if (entry.level > level) { i++; continue }
                playOrder++
                val id = "navPoint-$playOrder"
                sb.append("""<navPoint id="$id" playOrder="$playOrder">""")
                sb.append("""<navLabel><text>${esc(entry.title)}</text></navLabel>""")
                sb.append("""<content src="text.xhtml#${esc(entry.id)}"/>""")
                val nextIndex = i + 1
                if (nextIndex < toc.size && toc[nextIndex].level > level) {
                    i = emit(nextIndex, level + 1)
                } else i = nextIndex
                sb.append("</navPoint>")
            }
            return i
        }
        emit(0, 1)
        return sb.toString()
    }
}

/* ---------- EPUB → EPUB с бионическим выделением ---------- */

object EpubBionic {

    private val SKIP_TAGS = setOf(
        "script", "style", "title", "head", "meta", "link",
        "b", "strong", "code", "pre", "img", "br", "hr", "a"
    )

    fun bionizeEpub(bytes: ByteArray, thick: Boolean = false): ByteArray {
        val entries = mutableListOf<Pair<String, ByteArray>>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                val name = e.name
                val data = readAll(zis)
                entries.add(name to data)
                zis.closeEntry()
                e = zis.nextEntry
            }
        }

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            var mimetypeWritten = false
            for ((name, data) in entries) {
                val newData = when {
                    name.equals("mimetype", ignoreCase = true) -> data
                    name.endsWith(".xhtml", true) || name.endsWith(".html", true) ->
                        bionizeHtml(String(data, Charsets.UTF_8)).toByteArray(Charsets.UTF_8)
                    name.endsWith(".css", true) ->
                        adjustCss(String(data, Charsets.UTF_8), thick).toByteArray(Charsets.UTF_8)
                    else -> data
                }

                val entry = ZipEntry(name)
                if (name.equals("mimetype", ignoreCase = true)) {
                    entry.method = ZipEntry.STORED
                    entry.size = newData.size.toLong()
                    entry.compressedSize = newData.size.toLong()
                    val crc = CRC32()
                    crc.update(newData)
                    entry.crc = crc.value
                    mimetypeWritten = true
                } else {
                    entry.method = ZipEntry.DEFLATED
                }
                zos.putNextEntry(entry)
                zos.write(newData)
                zos.closeEntry()
            }
            if (!mimetypeWritten) {
                val data = "application/epub+zip".toByteArray(Charsets.UTF_8)
                val entry = ZipEntry("mimetype")
                entry.method = ZipEntry.STORED
                entry.size = data.size.toLong()
                entry.compressedSize = data.size.toLong()
                val crc = CRC32(); crc.update(data); entry.crc = crc.value
                zos.putNextEntry(entry)
                zos.write(data)
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun readAll(zis: ZipInputStream): ByteArray {
        val bos = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = zis.read(buf)
            if (n <= 0) break
            bos.write(buf, 0, n)
        }
        return bos.toByteArray()
    }

    private fun adjustCss(css: String, thick: Boolean): String {
        val boldRule = if (thick)
            "b { font-weight: 900; text-shadow: 0 0 0.3px currentColor; }"
        else
            "b { font-weight: 700; }"
        val regex = Regex("""b\s*\{[^{}]*font-weight\s*:[^{}]*\}""")
        if (regex.containsMatchIn(css)) {
            return css.replace(regex, boldRule)
        }
        return css + "\n" + boldRule + "\n"
    }

    private fun bionizeHtml(html: String): String {
        val out = StringBuilder(html.length + html.length / 4)
        var i = 0
        var skipDepth = 0
        var inTag = false
        var tagName = StringBuilder()
        var isClosing = false
        val textBuf = StringBuilder()

        fun flushText() {
            if (textBuf.isEmpty()) return
            val text = textBuf.toString()
            textBuf.setLength(0)
            if (skipDepth == 0) {
                out.append(bionizePlain(text))
            } else {
                out.append(text)
            }
        }

        while (i < html.length) {
            val c = html[i]
            if (!inTag) {
                if (c == '<') {
                    flushText()
                    inTag = true
                    tagName.setLength(0)
                    isClosing = false
                    out.append(c)
                } else {
                    textBuf.append(c)
                }
            } else {
                out.append(c)
                if (c == '>') {
                    inTag = false
                    val name = tagName.toString().lowercase()
                    val selfClosing = i > 0 && html[i - 1] == '/'
                    if (name in SKIP_TAGS) {
                        if (isClosing) {
                            if (skipDepth > 0) skipDepth--
                        } else if (!selfClosing) {
                            skipDepth++
                        }
                    }
                } else if (c == '/' && i + 1 < html.length && html[i + 1] == '>') {
                    isClosing = true
                } else if (tagName.isEmpty() && !c.isWhitespace() && !isClosing) {
                    tagName.append(c)
                } else if (tagName.isNotEmpty() && (c.isLetterOrDigit() || c == '-' || c == ':' || c == '_')) {
                    tagName.append(c)
                }
            }
            i++
        }
        flushText()
        return out.toString()
    }

    private fun bionizePlain(text: String): String {
        if (text.isBlank()) return text
        val sb = StringBuilder(text.length + text.length / 4)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c.isLetterOrDigit()) {
                var j = i
                while (j < text.length && (text[j].isLetterOrDigit() || text[j] == '\'' || text[j] == '-')) {
                    j++
                }
                val word = text.substring(i, j)
                val boldLen = when {
                    word.length <= 1 -> word.length
                    word.length <= 3 -> 1
                    word.length <= 6 -> 2
                    word.length <= 10 -> 3
                    else -> (word.length * 0.4).toInt().coerceAtLeast(3)
                }
                sb.append("<b>").append(word.substring(0, boldLen)).append("</b>")
                sb.append(word.substring(boldLen))
                i = j
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
    }
}