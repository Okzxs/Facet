package com.facet.music.core.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object FacetNavIcons {

    val HomeFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "FacetHomeFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd,
            ) {
                moveTo(10.75f, 3.05f)
                curveTo(11.49f, 2.48f, 12.51f, 2.48f, 13.25f, 3.05f)
                lineTo(19.75f, 8.05f)
                curveTo(20.54f, 8.66f, 21f, 9.6f, 21f, 10.6f)
                verticalLineTo(18.2f)
                curveTo(21f, 19.75f, 19.75f, 21f, 18.2f, 21f)
                horizontalLineTo(15.2f)
                curveTo(14.54f, 21f, 14f, 20.46f, 14f, 19.8f)
                verticalLineTo(15.6f)
                curveTo(14f, 14.72f, 13.28f, 14f, 12.4f, 14f)
                horizontalLineTo(11.6f)
                curveTo(10.72f, 14f, 10f, 14.72f, 10f, 15.6f)
                verticalLineTo(19.8f)
                curveTo(10f, 20.46f, 9.46f, 21f, 8.8f, 21f)
                horizontalLineTo(5.8f)
                curveTo(4.25f, 21f, 3f, 19.75f, 3f, 18.2f)
                verticalLineTo(10.6f)
                curveTo(3f, 9.6f, 3.46f, 8.66f, 4.25f, 8.05f)
                close()
            }
        }.build()
    }

    val HomeOutlined: ImageVector by lazy {
        ImageVector.Builder(
            name = "FacetHomeOutlined",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.75f, 10.5f)
                lineTo(10.9f, 4.2f)
                curveTo(11.53f, 3.65f, 12.47f, 3.65f, 13.1f, 4.2f)
                lineTo(20.25f, 10.5f)
                verticalLineTo(17.9f)
                curveTo(20.25f, 19.2f, 19.2f, 20.25f, 17.9f, 20.25f)
                horizontalLineTo(14.75f)
                verticalLineTo(15.5f)
                curveTo(14.75f, 14.53f, 13.97f, 13.75f, 13f, 13.75f)
                horizontalLineTo(11f)
                curveTo(10.03f, 13.75f, 9.25f, 14.53f, 9.25f, 15.5f)
                verticalLineTo(20.25f)
                horizontalLineTo(6.1f)
                curveTo(4.8f, 20.25f, 3.75f, 19.2f, 3.75f, 17.9f)
                close()
            }
        }.build()
    }

    val SearchFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "FacetSearchFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10.75f, 4f)
                arcTo(6.75f, 6.75f, 0f, true, true, 10.74f, 4f)
                close()
                moveTo(15.75f, 15.75f)
                lineTo(20.25f, 20.25f)
            }
        }.build()
    }

    val SearchOutlined: ImageVector by lazy {
        ImageVector.Builder(
            name = "FacetSearchOutlined",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10.75f, 4.25f)
                arcTo(6.5f, 6.5f, 0f, true, true, 10.74f, 4.25f)
                close()
                moveTo(15.6f, 15.6f)
                lineTo(20f, 20f)
            }
        }.build()
    }

    val LibraryFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "FacetLibraryFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(4.5f, 4f)
                curveTo(3.67f, 4f, 3f, 4.67f, 3f, 5.5f)
                verticalLineTo(18.5f)
                curveTo(3f, 19.33f, 3.67f, 20f, 4.5f, 20f)
                horizontalLineTo(5.8f)
                curveTo(6.63f, 20f, 7.3f, 19.33f, 7.3f, 18.5f)
                verticalLineTo(5.5f)
                curveTo(7.3f, 4.67f, 6.63f, 4f, 5.8f, 4f)
                close()

                moveTo(9.6f, 4f)
                curveTo(8.77f, 4f, 8.1f, 4.67f, 8.1f, 5.5f)
                verticalLineTo(18.5f)
                curveTo(8.1f, 19.33f, 8.77f, 20f, 9.6f, 20f)
                horizontalLineTo(10.9f)
                curveTo(11.73f, 20f, 12.4f, 19.33f, 12.4f, 18.5f)
                verticalLineTo(5.5f)
                curveTo(12.4f, 4.67f, 11.73f, 4f, 10.9f, 4f)
                close()

                moveTo(15.3f, 4.35f)
                curveTo(14.52f, 4.56f, 14.06f, 5.36f, 14.27f, 6.14f)
                lineTo(17.16f, 18.85f)
                curveTo(17.37f, 19.63f, 18.17f, 20.09f, 18.95f, 19.88f)
                lineTo(20.15f, 19.56f)
                curveTo(20.93f, 19.35f, 21.39f, 18.55f, 21.18f, 17.77f)
                lineTo(18.29f, 5.06f)
                curveTo(18.08f, 4.28f, 17.28f, 3.82f, 16.5f, 4.03f)
                close()
            }
        }.build()
    }

    val LibraryOutlined: ImageVector by lazy {
        ImageVector.Builder(
            name = "FacetLibraryOutlined",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.5f, 4.5f)
                verticalLineTo(19.5f)
                moveTo(9.75f, 4.5f)
                verticalLineTo(19.5f)
                moveTo(15.1f, 5.2f)
                lineTo(19.3f, 19.1f)
            }
        }.build()
    }

    val WaveFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "FacetWaveFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.6f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(4.2f, 10.5f)
                verticalLineTo(13.5f)
                moveTo(8.1f, 6.8f)
                verticalLineTo(17.2f)
                moveTo(12f, 3.8f)
                verticalLineTo(20.2f)
                moveTo(15.9f, 7.6f)
                verticalLineTo(16.4f)
                moveTo(19.8f, 10.2f)
                verticalLineTo(13.8f)
            }
        }.build()
    }

    val WaveOutlined: ImageVector by lazy {
        ImageVector.Builder(
            name = "FacetWaveOutlined",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(4.2f, 10.5f)
                verticalLineTo(13.5f)
                moveTo(8.1f, 7.2f)
                verticalLineTo(16.8f)
                moveTo(12f, 4.2f)
                verticalLineTo(19.8f)
                moveTo(15.9f, 7.8f)
                verticalLineTo(16.2f)
                moveTo(19.8f, 10.4f)
                verticalLineTo(13.6f)
            }
        }.build()
    }
}
