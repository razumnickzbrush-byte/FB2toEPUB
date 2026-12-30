package ru.fb2toepub

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.graphics.*
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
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
import java.util.zip.ZipOutputStream
import kotlin.random.Random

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
    private val parchmentLight = Color.rgb(239, 218, 172)
    private val parchmentDark = Color.rgb(190, 152, 96)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
    }

    private fun buildInterface() {
        val root = FrameLayout(this)

        // Фон — пергамент с опалёнными краями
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

        // Декоративный орнамент сверху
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

        fileButton = makeVintageButton("✧  ВЫБРАТЬ КНИГИ FB2  ✧")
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

        folderButton = makeVintageButton("✧  ВЫБРАТЬ ПАПКУ СОХРАНЕНИЯ  ✧")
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

        content.addView(fileButton)
        content.addView(folderButton)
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

        // Основной градиент пергамента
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

        // Внутренние пятна «старости»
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

        // Тёмная опалённая кромка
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

        // Декоративные «дырки» по краям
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
        // Верх
        var x = margin
        while (x < w - margin) {
            pts.add(PointF(x, margin + rnd.nextFloat() * 10f - 5f))
            x += step
        }
        // Право
        var y = margin
        while (y < h - margin) {
            pts.add(PointF(w - margin + rnd.nextFloat() * 10f - 5f, y))
            y += step
        }
        // Низ
        x = w - margin
        while (x > margin) {
            pts.add(PointF(x, h - margin + rnd.nextFloat() * 10f - 5f))
            x -= step
        }
        // Лево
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

        // Блик
        glossPaint.shader = LinearGradient(
            0f, 0f, 0f, h * 0.45f,
            intArrayOf(Color.argb(90, 255, 235, 190), Color.argb(0, 255, 235, 190)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawPath(innerPath, glossPaint)
        glossPaint.shader = null

        // Золотая