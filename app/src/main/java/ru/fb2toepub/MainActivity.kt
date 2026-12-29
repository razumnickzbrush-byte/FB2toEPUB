package ru.fb2toepub

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.util.Xml
import android.util.Base64
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MainActivity : Activity() {
    private var selected: Uri? = null
    private lateinit var status: TextView
    private lateinit var convertButton: Button
    private var epubBytes: ByteArray? = null
    private val pickCode = 100
    private val saveCode = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 28)
            gravity = Gravity.CENTER_HORIZONTAL
        }
        layout.addView(TextView(this).apply {
            text = "FB2 to EPUB"; textSize = 28f; gravity = Gravity.CENTER
        })
        status = TextView(this).apply {
            text = "Выберите книгу в формате FB2"; textSize = 16f
            gravity = Gravity.CENTER; setPadding(0, 28, 0, 28)
        }
        val choose = Button(this).apply {
            text = "Выбрать FB2"
            setOnClickListener {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                }, pickCode)
            }
        }
        convertButton = Button(this).apply {
            text = "Конвертировать и сохранить EPUB"; isEnabled = false
            setOnClickListener { convertAndSave() }
        }
        layout.addView(status); layout.addView(choose); layout.addView(convertButton)
        setContentView(layout)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        if (requestCode == pickCode) {
            selected = uri
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            status.text = "Файл выбран. Можно начинать конвертацию."
            convertButton.isEnabled = true
        } else if (requestCode == saveCode) {
            try {
                contentResolver.openOutputStream(uri)?.use { it.write(epubBytes ?: byteArrayOf()) }
                    ?: throw Exception("Не удалось открыть файл")
                status.text = "Готово! EPUB сохранён."
                Toast.makeText(this, "Книга сохранена", Toast.LENGTH_LONG).show()
            } catch (e: Exception) { status.text = "Ошибка сохранения: ${e.message}" }
        }
    }

    private fun convertAndSave() {
        try {
            status.text = "Обрабатываю книгу…"
            val uri = selected ?: return
            val xml = contentResolver.openInputStream(uri)!!.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val book = Fb2Parser.parse(xml)
            epubBytes = EpubWriter.create(book)
            val filename = book.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80).ifBlank { "book" } + ".epub"
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "application/epub+zip"
                putExtra(Intent.EXTRA_TITLE, filename)
            }, saveCode)
            status.text = "Книга подготовлена. Укажите место сохранения."
        } catch (e: Exception) { status.text = "Ошибка конвертации: ${e.message ?: "неизвестная ошибка"}" }
    }
}

data class Book(val title: String, val author: String, val html: String, val cover: ByteArray?)

object Fb2Parser {
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    fun parse(xml: String): Book {
        val p = Xml.newPullParser()
        p.setInput(xml.reader())
        var title = ""; var author = ""; var coverRef = ""
        val body = StringBuilder(); val binaries = HashMap<String, ByteArray>()
        var inTitle = false; var inAuthor = false; var inBody = false
        var inP = false; var paragraph = StringBuilder()
        var inHeading = false; var heading = StringBuilder()
        var binaryId = ""; val binaryText = StringBuilder(); var inBinary = false
        while (p.eventType != XmlPullParser.END_DOCUMENT) {
            when (p.eventType) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "book-title" -> inTitle = true
                    "author" -> inAuthor = true
                    "body" -> inBody = true
                    "section" -> if (inBody) body.append("<section>")
                    "title" -> if (inBody) { inHeading = true; heading.setLength(0) }
                    "p" -> if (inBody) { inP = true; paragraph.setLength(0) }
                    "empty-line" -> if (inBody) body.append("<p></p>")
                    "strong" -> if (inP) paragraph.append("<strong>")
                    "emphasis" -> if (inP) paragraph.append("<em>")
                    "strikethrough" -> if (inP) paragraph.append("<s>")
                    "sub" -> if (inP) paragraph.append("<sub>")
                    "sup" -> if (inP) paragraph.append("<sup>")
                    "image" -> {
                        val href = p.getAttributeValue("http://www.w3.org/1999/xlink", "href")
                        if (href != null && coverRef.isEmpty()) coverRef = href.removePrefix("#")
                    }
                    "binary" -> { inBinary = true; binaryId = p.getAttributeValue(0) ?: ""; binaryText.setLength(0) }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    val t = p.text ?: ""
                    when {
                        inBinary -> binaryText.append(t)
                        inTitle -> title += t
                        inAuthor -> author += t
                        inP -> paragraph.append(esc(t))
                        inHeading -> heading.append(esc(t))
                    }
                }
                XmlPullParser.END_TAG -> when (p.name) {
                    "book-title" -> inTitle = false
                    "author" -> inAuthor = false
                    "body" -> inBody = false
                    "section" -> if (inBody) body.append("</section>")
                    "title" -> if (inHeading) { body.append("<h2>").append(heading).append("</h2>"); inHeading = false }
                    "p" -> if (inP) { body.append("<p>").append(paragraph).append("</p>"); inP = false }
                    "strong" -> if (inP) paragraph.append("</strong>")
                    "emphasis" -> if (inP) paragraph.append("</em>")
                    "strikethrough" -> if (inP) paragraph.append("</s>")
                    "sub" -> if (inP) paragraph.append("</sub>")
                    "sup" -> if (inP) paragraph.append("</sup>")
                    "binary" -> {
                        try { binaries[binaryId] = Base64.decode(binaryText.toString(), Base64.DEFAULT) } catch (_: Exception) {}
                        inBinary = false
                    }
                }
            }
            p.next()
        }
        return Book(title.trim().ifBlank { "Без названия" }, author.trim(), body.toString(), binaries[coverRef])
    }
}

object EpubWriter {
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun add(zip: ZipOutputStream, name: String, value: String) {
        zip.putNextEntry(ZipEntry(name)); zip.write(value.toByteArray(StandardCharsets.UTF_8)); zip.closeEntry()
    }

    fun create(book: Book): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("mimetype"))
            zip.write("application/epub+zip".toByteArray(StandardCharsets.US_ASCII)); zip.closeEntry()
            add(zip, "META-INF/container.xml", """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>""")
            val coverMarkup = if (book.cover != null) """<div><img src="images/cover.jpg" alt="Обложка"/></div>""" else ""
            add(zip, "OEBPS/content.xhtml", """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml" lang="ru"><head><title>${esc(book.title)}</title><meta charset="UTF-8"/>
<style>body{font-family:serif;line-height:1.5;margin:5%;}h1,h2{text-align:center;}p{text-indent:1.2em;margin:.4em 0;}img{max-width:100%;}</style>
</head><body><h1>${esc(book.title)}</h1><p style="text-align:center">${esc(book.author)}</p>
$coverMarkup
${book.html}
</body></html>""")
            val coverItem = if (book.cover != null) """<item id="cover" href="images/cover.jpg" media-type="image/jpeg" properties="cover-image"/>""" else ""
            add(zip, "OEBPS/content.opf", """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="bookid" xml:lang="ru">
<metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="bookid">urn:uuid:${UUID.randomUUID()}</dc:identifier>
<dc:title>${esc(book.title)}</dc:title><dc:language>ru</dc:language><dc:creator>${esc(book.author)}</dc:creator></metadata>
<manifest><item id="content" href="content.xhtml" media-type="application/xhtml+xml"/>$coverItem</manifest>
<spine><itemref idref="content"/></spine></package>""")
            if (book.cover != null) {
                zip.putNextEntry(ZipEntry("OEBPS/images/cover.jpg")); zip.write(book.cover); zip.closeEntry()
            }
        }
        return output.toByteArray()
    }
}
