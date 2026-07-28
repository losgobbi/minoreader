package org.dev.minoreader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import org.dev.minoreader.reader.ContentBlock
import org.dev.minoreader.reader.TextSpan

/** Renders the article (list of ContentBlock) as native Compose. */
@Composable
fun ArticleContentView(blocks: List<ContentBlock>, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        blocks.forEach { BlockView(it) }
    }
}

@Composable
private fun BlockView(block: ContentBlock) {
    when (block) {
        is ContentBlock.Heading -> Text(
            text = block.text,
            style = when (block.level) {
                1 -> MaterialTheme.typography.headlineSmall
                2 -> MaterialTheme.typography.titleLarge
                else -> MaterialTheme.typography.titleMedium
            },
            modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
        )

        is ContentBlock.Paragraph -> Text(
            text = spansToAnnotated(block.spans),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(vertical = 6.dp),
        )

        is ContentBlock.Bullet -> Row(modifier = Modifier.padding(vertical = 3.dp)) {
            Text("•  ", style = MaterialTheme.typography.bodyLarge)
            Text(
                text = spansToAnnotated(block.spans),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
        }

        is ContentBlock.Quote -> Row(
            modifier = Modifier.height(IntrinsicSize.Min).padding(vertical = 6.dp),
        ) {
            Box(modifier = Modifier.width(3.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline))
            Spacer(Modifier.width(10.dp))
            Text(
                text = block.text,
                style = MaterialTheme.typography.bodyLarge,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        is ContentBlock.Code -> Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        ) {
            Text(
                text = block.text,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(10.dp),
            )
        }

        is ContentBlock.Image -> ArticleImage(block)

        ContentBlock.Divider -> HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
    }
}

/**
 * Renders an inline article image full-width (aspect-correct) via Coil. Shows a spinner while
 * loading, the alt text as a caption, and falls back to a tappable link if the image fails.
 */
@Composable
private fun ArticleImage(block: ContentBlock.Image) {
    var state by remember(block.url) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
    }

    if (state is AsyncImagePainter.State.Error) {
        ImageLinkFallback(block)
        return
    }

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            AsyncImage(
                model = block.url,
                contentDescription = block.alt,
                contentScale = ContentScale.FillWidth,
                onState = { state = it },
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)),
            )
            if (state is AsyncImagePainter.State.Loading) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(24.dp).size(24.dp),
                    strokeWidth = 2.dp,
                )
            }
        }
        block.alt?.takeIf { it.isNotBlank() }?.let { caption ->
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Fallback for an image that couldn't be loaded: a tappable link to the original URL. */
@Composable
private fun ImageLinkFallback(block: ContentBlock.Image) {
    val label = block.alt?.let { "🖼  $it" } ?: "🖼  [image]"
    Text(
        text = buildAnnotatedString {
            withLink(LinkAnnotation.Url(block.url)) { append(label) }
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 6.dp),
    )
}

@Composable
private fun spansToAnnotated(spans: List<TextSpan>): AnnotatedString {
    val linkColor = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        spans.forEach { span ->
            val style = SpanStyle(
                fontWeight = if (span.bold) FontWeight.Bold else null,
                fontStyle = if (span.italic) FontStyle.Italic else null,
            )
            val link = span.link
            if (link != null) {
                withLink(
                    LinkAnnotation.Url(
                        url = link,
                        styles = TextLinkStyles(
                            SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                        ),
                    ),
                ) {
                    withStyle(style) { append(span.text) }
                }
            } else {
                withStyle(style) { append(span.text) }
            }
        }
    }
}
