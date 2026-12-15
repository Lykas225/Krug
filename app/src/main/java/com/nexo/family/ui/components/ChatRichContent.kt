package com.nexo.family.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.widget.ImageView
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nexo.family.data.LinkPreviewLoader
import com.nexo.family.ui.theme.ChatPrefs
import com.nexo.family.ui.theme.NexoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ───────────────────────── Открытие ссылок ─────────────────────────

object LinkOpener {
    fun normalize(url: String): String {
        val u = url.trim()
        return if (u.startsWith("http://", true) || u.startsWith("https://", true)) u else "https://$u"
    }

    /** Режим берётся из настроек: 0 — браузер по умолчанию, 1 — выбор браузера, 2 — окно внутри приложения. */
    fun open(context: Context, rawUrl: String) {
        val uri = Uri.parse(normalize(rawUrl))
        try {
            when (ChatPrefs.linkMode) {
                1 -> {
                    val view = Intent(Intent.ACTION_VIEW, uri)
                    val chooser = Intent.createChooser(view, "Открыть ссылку в…").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(chooser)
                }
                2 -> {
                    val params = CustomTabColorSchemeParams.Builder()
                        .setToolbarColor(NexoColors.SurfaceBar.toArgb())
                        .build()
                    val tabs = CustomTabsIntent.Builder()
                        .setShowTitle(true)
                        .setDefaultColorSchemeParams(params)
                        .build()
                    tabs.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    tabs.launchUrl(context, uri)
                }
                else -> context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        } catch (_: Exception) {
            Toast.makeText(context, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show()
        }
    }
}

// ───────────────────────── Ссылки в тексте ─────────────────────────

private val URL_REGEX = Regex(
    "(?i)((?:https?://|www\\.)[^\\s<>\"']+|(?<![\\w@.-])[a-z0-9][a-z0-9-]*(?:\\.[a-z0-9-]+)*\\.(?:com|ru|org|net|io|me|su|ua|by|kz|de|info|tv|app|dev|gg|ly|co|xyz)(?:/[^\\s<>\"']*)?)"
)

private val TRAILING = charArrayOf('.', ',', ')', '!', '?', ';', ':', '»', '"', '\'')

private data class FoundLink(val start: Int, val end: Int, val url: String)

private fun findLinks(text: String): List<FoundLink> {
    val result = mutableListOf<FoundLink>()
    for (m in URL_REGEX.findAll(text)) {
        val start = m.range.first
        val trimmed = m.value.trimEnd(*TRAILING)
        if (trimmed.length < 4) continue
        result.add(FoundLink(start, start + trimmed.length, LinkOpener.normalize(trimmed)))
    }
    return result
}

/** Все ссылки в тексте (для вкладки «Ссылки»). */
fun linksIn(text: String): List<String> = findLinks(text).map { it.url }

/** Первая ссылка в тексте (для карточки предпросмотра). */
fun firstLinkIn(text: String): String? = findLinks(text).firstOrNull()?.url

private fun buildLinkified(text: String, linkColor: Color, onClick: (String) -> Unit): AnnotatedString {
    val links = findLinks(text)
    if (links.isEmpty()) return AnnotatedString(text)
    val builder = AnnotatedString.Builder()
    var last = 0
    for (link in links) {
        builder.append(text.substring(last, link.start))
        builder.pushLink(
            LinkAnnotation.Url(
                url = link.url,
                styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)),
                linkInteractionListener = LinkInteractionListener { onClick(link.url) }
            )
        )
        builder.append(text.substring(link.start, link.end))
        builder.pop()
        last = link.end
    }
    builder.append(text.substring(last))
    return builder.toAnnotatedString()
}

@Composable
fun LinkifiedText(
    text: String,
    color: Color,
    linkColor: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 14.sp,
    lineHeight: TextUnit = 20.sp,
    onTextLayout: (androidx.compose.ui.text.TextLayoutResult) -> Unit = {}
) {
    val context = LocalContext.current
    val annotated = remember(text, linkColor) {
        buildLinkified(text, linkColor) { LinkOpener.open(context, it) }
    }
    Text(
        text = annotated,
        color = color,
        fontSize = fontSize,
        lineHeight = lineHeight,
        modifier = modifier,
        onTextLayout = onTextLayout
    )
}

// ───────────────────────── Карточка предпросмотра ─────────────────────────

@Composable
fun LinkPreviewCard(url: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val preview by produceState<LinkPreviewLoader.Preview?>(initialValue = null, key1 = url) {
        value = LinkPreviewLoader.load(url)
    }
    val p = preview
    AnimatedVisibility(visible = p != null, enter = fadeIn() + expandVertically()) {
        if (p != null) {
            val siteLabel = p.site.ifBlank { Uri.parse(url).host.orEmpty() }
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .semantics {
                        role = Role.Button
                        contentDescription = buildString {
                            append("Предпросмотр ссылки: ")
                            append(p.title?.takeIf { it.isNotBlank() } ?: siteLabel)
                            append(". Открыть ссылку")
                        }
                    }
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Открыть ссылку"
                    ) { LinkOpener.open(context, url) },
                shape = RoundedCornerShape(18.dp),
                color = NexoColors.GraphiteElevated.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, NexoColors.CardBorder.copy(alpha = 0.8f)),
                tonalElevation = 1.dp
            ) {
                Column {
                    val bmp = p.image
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Изображение предпросмотра ссылки",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                        )
                    }
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = NexoColors.Turquoise,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = siteLabel,
                                color = NexoColors.Turquoise,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = NexoColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (!p.title.isNullOrBlank()) {
                            Text(
                                text = p.title,
                                color = NexoColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 19.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 7.dp)
                            )
                        }
                        if (!p.description.isNullOrBlank()) {
                            Text(
                                text = p.description,
                                color = NexoColors.TextSecondary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── GIF ─────────────────────────

fun isGifBytes(b: ByteArray?): Boolean =
    b != null && b.size > 6 && b[0] == 'G'.code.toByte() && b[1] == 'I'.code.toByte() && b[2] == 'F'.code.toByte()

/** Соотношение сторон (ширина / высота) изображения или null. */
fun imageAspect(bytes: ByteArray): Float? {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
    return if (o.outWidth > 0 && o.outHeight > 0) o.outWidth.toFloat() / o.outHeight else null
}

/** Анимированная GIF-картинка. Декодирование выполняется в IO-пуле, не блокируя UI. */
@Composable
fun AnimatedGifView(bytes: ByteArray, modifier: Modifier = Modifier, crop: Boolean = true) {
    val context = LocalContext.current
    val decoded by produceState<Drawable?>(initialValue = null, key1 = bytes) {
        value = withContext(Dispatchers.IO) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(java.nio.ByteBuffer.wrap(bytes))
                    ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
                        val maxSide = maxOf(info.size.width, info.size.height)
                        decoder.setTargetSampleSize(maxOf(1, maxSide / 720))
                    }
                } else {
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    bitmap?.let { BitmapDrawable(context.resources, it) }
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = if (crop) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER
            }
        },
        update = { view ->
            if (view.tag !== decoded) {
                (view.drawable as? AnimatedImageDrawable)?.stop()
                view.tag = decoded
                view.setImageDrawable(decoded)
                (decoded as? AnimatedImageDrawable)?.apply {
                    repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                    start()
                }
            }
        },
        onRelease = { view ->
            (view.drawable as? AnimatedImageDrawable)?.stop()
        }
    )
}
