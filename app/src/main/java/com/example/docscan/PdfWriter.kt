package com.example.docscan

import android.graphics.BitmapFactory
import java.io.File
import java.util.Locale

/** 把 JPEG 页面直接嵌入 PDF（不重新压缩，文件小、画质不损失）。 */
object PdfWriter {
    private const val A4_W = 595.28f
    private const val A4_H = 841.89f
    private const val MARGIN = 14f

    /**
     * a4 = false：每页的形状和图片一样（宽 595pt，高按比例）。
     * a4 = true：每页都是 A4（横的图用横向 A4），图片按比例整张缩放放进去并居中，只留一点白边，绝不裁剪。
     */
    fun write(pages: List<File>, out: File, a4: Boolean = false) {
        val n = pages.size
        val total = 2 + 3 * n
        val offs = LongArray(total + 1)
        out.outputStream().buffered().use { o ->
            var pos = 0L
            fun w(b: ByteArray) { o.write(b); pos += b.size }
            fun w(s: String) = w(s.toByteArray(Charsets.ISO_8859_1))
            fun f2(v: Float) = String.format(Locale.US, "%.2f", v)

            w("%PDF-1.4\n")
            offs[1] = pos
            w("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
            val kids = (0 until n).joinToString(" ") { "${3 + 3 * it} 0 R" }
            offs[2] = pos
            w("2 0 obj\n<< /Type /Pages /Kids [$kids] /Count $n >>\nendobj\n")

            pages.forEachIndexed { i, f ->
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.path, bounds)
                val iw = bounds.outWidth
                val ih = bounds.outHeight
                val jpg = f.readBytes()
                val pageId = 3 + 3 * i
                val contId = pageId + 1
                val imgId = pageId + 2

                val pageW: Float
                val pageH: Float
                val dw: Float
                val dh: Float
                val dx: Float
                val dy: Float
                if (a4) {
                    val landscape = iw > ih
                    pageW = if (landscape) A4_H else A4_W
                    pageH = if (landscape) A4_W else A4_H
                    val s = minOf((pageW - 2 * MARGIN) / iw, (pageH - 2 * MARGIN) / ih)
                    dw = iw * s
                    dh = ih * s
                    dx = (pageW - dw) / 2
                    dy = (pageH - dh) / 2
                } else {
                    pageW = 595f
                    pageH = 595f * ih / iw
                    dw = pageW
                    dh = pageH
                    dx = 0f
                    dy = 0f
                }

                offs[pageId] = pos
                w("$pageId 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${f2(pageW)} ${f2(pageH)}] " +
                    "/Resources << /XObject << /Im0 $imgId 0 R >> >> /Contents $contId 0 R >>\nendobj\n")

                val content = "q ${f2(dw)} 0 0 ${f2(dh)} ${f2(dx)} ${f2(dy)} cm /Im0 Do Q"
                offs[contId] = pos
                w("$contId 0 obj\n<< /Length ${content.length} >>\nstream\n$content\nendstream\nendobj\n")

                offs[imgId] = pos
                w("$imgId 0 obj\n<< /Type /XObject /Subtype /Image /Width $iw /Height $ih " +
                    "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${jpg.size} >>\nstream\n")
                w(jpg)
                w("\nendstream\nendobj\n")
            }

            val xref = pos
            w("xref\n0 ${total + 1}\n")
            w("0000000000 65535 f \n")
            for (id in 1..total) w(String.format(Locale.US, "%010d 00000 n \n", offs[id]))
            w("trailer\n<< /Size ${total + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        }
    }
}
