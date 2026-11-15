package com.xyoye.player.controller.subtitle

import android.content.Context
import androidx.media3.common.util.UnstableApi
import com.xyoye.data_component.bean.VideoTrackBean
import com.xyoye.data_component.enums.TrackType
import com.xyoye.player.controller.video.InterControllerView
import com.xyoye.player.subtitle.backend.SubtitleRendererRegistry
import com.xyoye.player.wrapper.InterSubtitleController
import com.xyoye.subtitle.MixedSubtitle
import com.xyoye.subtitle.SubtitleType

/**
 * Created by xyoye on 2021/4/15.
 */

@UnstableApi
class SubtitleController(
    context: Context
) : InterSubtitleController {
    private val subtitleTextView = SubtitleTextView(context)
    private val subtitleImageView = SubtitleImageView(context)
    private val externalSubtitleView = ExternalSubtitleView(context)

    private var userSubtitleVisible = true
    private var lastSubtitle: MixedSubtitle? = null

    private val subtitleViews: Array<InterControllerView> =
        arrayOf(
            subtitleTextView,
            subtitleImageView,
            externalSubtitleView,
        )

    override fun updateSubtitleOffsetTime() {
        externalSubtitleView.updateOffsetTime()
    }

    override fun updateTextSize() {
        subtitleTextView.updateTextSize()
        subtitleImageView.updateStyle()
    }

    override fun updateStrokeWidth() {
        subtitleTextView.updateStrokeWidth()
        subtitleImageView.updateStyle()
    }

    override fun updateTextColor() {
        subtitleTextView.updateTextColor()
        subtitleImageView.updateStyle()
    }

    override fun updateStrokeColor() {
        subtitleTextView.updateStrokeColor()
        subtitleImageView.updateStyle()
    }

    override fun updateAlpha() {
        subtitleTextView.updateAlpha()
        subtitleImageView.updateStyle()
    }

    override fun updateVerticalOffset() {
        subtitleTextView.updateVerticalOffset()
        subtitleImageView.updateStyle()
    }

    override fun updateShadow() {
        subtitleTextView.updateShadow()
        subtitleImageView.updateStyle()
    }

    override fun toggleSubtitleVisible() {
        setUserSubtitleVisible(userSubtitleVisible.not())
    }

    override fun setUserSubtitleVisible(visible: Boolean) {
        SubtitleRendererRegistry.current()?.setVisible(visible)
        if (userSubtitleVisible == visible) {
            return
        }
        userSubtitleVisible = visible
        if (visible) {
            restoreLastSubtitle()
        } else {
            clearSubtitleViews()
        }
    }

    override fun isUserSubtitleVisible(): Boolean = userSubtitleVisible

    override fun onSubtitleTextOutput(subtitle: MixedSubtitle) {
        lastSubtitle = subtitle
        if (userSubtitleVisible.not()) {
            clearSubtitleViews()
            return
        }
        applySubtitle(subtitle)
    }

    private fun restoreLastSubtitle() {
        lastSubtitle?.let { applySubtitle(it) }
    }

    private fun clearSubtitleViews() {
        if (!subtitleTextView.isEmptySubtitle()) {
            subtitleTextView.setSubtitle(null)
        }
        if (!subtitleImageView.isEmptySubtitle()) {
            subtitleImageView.setSubtitle(null)
        }
    }

    private fun applySubtitle(subtitle: MixedSubtitle) {
        subtitle.cues?.let {
            subtitleTextView.setSubtitle(null)
            subtitleImageView.setSubtitle(it)
            return
        }
        when (subtitle.type) {
            SubtitleType.TEXT -> {
                // 显示文字字幕前，清空图片字幕
                if (!subtitleImageView.isEmptySubtitle()) {
                    subtitleImageView.setSubtitle(null)
                }
                subtitleTextView.setSubtitle(subtitle.text)
            }

            SubtitleType.BITMAP -> {
                // 显示图片字幕前，清空文字字幕
                if (!subtitleTextView.isEmptySubtitle()) {
                    subtitleTextView.setSubtitle(null)
                }
                subtitleImageView.setSubtitle(subtitle.bitmaps)
            }

            else -> {
            }
        }
    }

    override fun supportAddTrack(type: TrackType): Boolean = type == TrackType.SUBTITLE

    override fun addTrack(track: VideoTrackBean): Boolean = externalSubtitleView.addTrack(track)

    override fun addTrack(
        track: VideoTrackBean,
        onAdded: (VideoTrackBean) -> Unit
    ): Boolean = externalSubtitleView.addTrack(track, onAdded)

    override fun sharesKernelSubtitleSelection(): Boolean = externalSubtitleView.sharesKernelSelection()

    override fun getTracks(type: TrackType): List<VideoTrackBean> =
        externalSubtitleView
            .getAddedTrack()
            ?.let { listOf(it) }
            ?: emptyList()

    override fun selectTrack(track: VideoTrackBean) {
        externalSubtitleView.setTrackSelected(true)
    }

    override fun deselectTrack(type: TrackType) {
        if (supportAddTrack(type).not()) {
            return
        }
        externalSubtitleView.setTrackSelected(false)
    }

    fun getViews(): Array<InterControllerView> = subtitleViews

    fun reloadExternalTrack() {
        externalSubtitleView.reloadCurrentTrack()
    }

    fun clearExternalTrack() {
        externalSubtitleView.clearTrack()
    }
}
