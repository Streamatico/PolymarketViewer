package com.streamatico.polymarketviewer.ui.widget

import android.content.Context
import android.graphics.Bitmap
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.request.transformations
import coil3.size.Scale
import coil3.transform.RoundedCornersTransformation
import com.streamatico.polymarketviewer.data.model.gamma_api.BaseEventDto
import com.streamatico.polymarketviewer.ui.shared.MarketDisplayRow
import com.streamatico.polymarketviewer.ui.shared.UiFormatter
import com.streamatico.polymarketviewer.ui.shared.toDisplayRows
import com.streamatico.polymarketviewer.ui.shared.totalDisplayRowsCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.OffsetDateTime
import java.util.UUID

internal object EventWidgetSnapshotBuilder {
    suspend fun build(
        context: Context,
        event: BaseEventDto
    ): EventWidgetSnapshot {
        val imageCachePath = event.imageUrl?.let { downloadAndCacheImage(context, it, event.id) }
        val rows = event.toDisplayRows().take(MAX_CACHED_ROWS).map { row ->
            val logoPath = row.team?.logo?.takeIf(String::isNotBlank)?.let { url ->
                val key = UUID.nameUUIDFromBytes(url.toByteArray())
                downloadAndCacheImage(context, url, "team-$key", isTeamLogo = true)
            }
            row.toWidgetRow(logoPath)
        }
        return buildSnapshot(event, rows, imageCachePath)
    }

    internal fun buildMock(event: BaseEventDto): EventWidgetSnapshot {
        val rows = event.toDisplayRows().take(MAX_CACHED_ROWS).map { it.toWidgetRow() }
        return buildSnapshot(event, rows, null)
    }

    private fun buildSnapshot(
        event: BaseEventDto,
        rows: List<EventWidgetRow>,
        imageCachePath: String?
    ): EventWidgetSnapshot {
        return EventWidgetSnapshot(
            eventId = event.id,
            eventSlug = event.slug,
            eventTitle = event.title,
            eventType = event.eventType,
            active = event.active,
            closed = event.closed,
            volume = event.volume,
            updatedAt = OffsetDateTime.now(),
            endDate = event.endDate,
            rows = rows,
            totalRowsCount = event.totalDisplayRowsCount(),
            leagueName = event.leagueName,
            imageCachePath = imageCachePath
        )
    }

    private suspend fun downloadAndCacheImage(
        context: Context,
        imageUrl: String,
        cacheKey: String,
        isTeamLogo: Boolean = false,
    ): String? = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "widget_images")
        val file = File(directory, "$cacheKey.png")
        try {
            val size = if (isTeamLogo) TEAM_LOGO_SIZE_PX else IMAGE_SIZE_PX
            val request = ImageRequest.Builder(context)
                .data(imageUrl)
                .size(size, size)
                .apply {
                    if (isTeamLogo) {
                        scale(Scale.FIT)
                    } else {
                        scale(Scale.FILL)
                        transformations(RoundedCornersTransformation(IMAGE_CORNER_RADIUS))
                    }
                }
                .allowHardware(false)
                .build()
            val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult
            val bitmap = (result?.image as? BitmapImage)?.bitmap
            if (bitmap != null) {
                directory.mkdirs()
                val temp = File.createTempFile("image-", ".png", directory)
                try {
                    if (temp.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }) {
                        temp.renameTo(file)
                    }
                } finally {
                    temp.delete()
                }
            }
        } catch (_: IOException) {
            // Keep the previous image if the cache cannot be updated.
        }
        file.takeIf { it.isFile }?.absolutePath
    }
}

private const val MAX_CACHED_ROWS = 50
private const val TEAM_LOGO_SIZE_PX = 72
private const val IMAGE_SIZE_PX = 150  // Reduced from 200 to match smaller 40dp icon size
private const val IMAGE_CORNER_RADIUS = 24f

private fun MarketDisplayRow.toWidgetRow(logoPath: String? = null) = EventWidgetRow(
    title = title,
    price = price,
    displayValue = resolvedOutcome ?: UiFormatter.formatPriceAsPercentage(price),
    resolutionStatus = resolutionStatus,
    teamLogoCachePath = logoPath
)
