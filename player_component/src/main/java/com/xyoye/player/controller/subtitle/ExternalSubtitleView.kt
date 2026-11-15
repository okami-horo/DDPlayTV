package com.xyoye.player.controller.subtitle

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi
import com.xyoye.common_component.weight.ToastCenter
import com.xyoye.data_component.bean.VideoTrackBean
import com.xyoye.data_component.enums.PlayState
import com.xyoye.player.controller.video.InterControllerView
import com.xyoye.player.info.PlayerInitializer
import com.xyoye.player.wrapper.ControlWrapper
import com.xyoye.player_component.R
import com.xyoye.subtitle.ExternalSubtitleManager
import com.xyoye.subtitle.MixedSubtitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * Created by xyoye on 2023/3/23
 */

@UnstableApi
class ExternalSubtitleView(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr),
    InterControllerView {
    private lateinit var mControlWrapper: ControlWrapper

    private val lifecycleScope = (context as AppCompatActivity).lifecycleScope

    // 外挂字幕管理器
    private val mSubtitleManager =
        ExternalSubtitleManager { extension, _ ->
            lifecycleScope.launch(Dispatchers.Main) {
                showUnsupportedFormatDialog(extension)
            }
        }

    // 寻找字幕的Job
    private var mFindSubtitleJob: Job? = null

    // 加载字幕的Job（用于取消旧任务，避免并发加载）
    private var mLoadSubtitleJob: Job? = null

    // Only successfully loaded tracks are exposed to selection and history.
    private var mAddedTrack: VideoTrackBean? = null
    private var loadRevision = 0L

    // 当前字幕轨道是否被选中
    private var mTrackSelected = false

    // 字幕是否加载完成
    @Volatile
    private var mSubtitleLoaded = false

    @Volatile
    private var mSubtitleLoading = false

    private var unsupportedFormatDialog: AlertDialog? = null

    // 是否可以执行寻找字幕
    private val canFindSubtitle: Boolean get() = mSubtitleLoaded && mTrackSelected

    override fun attach(controlWrapper: ControlWrapper) {
        mControlWrapper = controlWrapper
    }

    override fun getView(): View = this

    override fun onVisibilityChanged(isVisible: Boolean) {
    }

    override fun onPlayStateChanged(playState: PlayState) {
        when (playState) {
            PlayState.STATE_IDLE -> {
                clearTrack()
            }

            PlayState.STATE_COMPLETED, PlayState.STATE_ERROR -> {
                if (mTrackSelected) sendEmptySubtitle()
            }

            else -> {
            }
        }
    }

    override fun onProgressChanged(
        duration: Long,
        position: Long
    ) {
        findSubtitle(position)
    }

    private fun findSubtitle(position: Long) {
        if (canFindSubtitle.not()) {
            return
        }

        mFindSubtitleJob?.cancel()
        mFindSubtitleJob =
            lifecycleScope.launch(Dispatchers.IO) {
                val subtitleTime = position + PlayerInitializer.Subtitle.offsetPosition
                val subtitle =
                    mSubtitleManager.getSubtitle(subtitleTime)
                        ?: return@launch
                launch(Dispatchers.Main) {
                    mControlWrapper.onSubtitleTextOutput(subtitle)
                }
            }
    }

    private fun sendEmptySubtitle() {
        mControlWrapper.onSubtitleTextOutput(MixedSubtitle.fromText(""))
    }

    fun addTrack(
        track: VideoTrackBean,
        onAdded: (VideoTrackBean) -> Unit = {}
    ): Boolean {
        // 外挂字幕地址无效，视为添加失败
        val subtitlePath = track.type.getSubtitle(track.trackResource)
        if (subtitlePath.isNullOrEmpty()) {
            return false
        }

        // 当前已加载的字幕地址与新添加的字幕地址相同，视为添加失败
        val loadedTrack = mAddedTrack
        if (loadedTrack != null) {
            val loadedSubtitle = loadedTrack.type.getSubtitle(loadedTrack.trackResource)
            if (subtitlePath == loadedSubtitle) {
                return false
            }
        }

        loadSubtitleAsync(track, subtitlePath, onAdded)
        return true
    }

    fun getAddedTrack(): VideoTrackBean? = mAddedTrack?.copy(selected = mTrackSelected)

    fun sharesKernelSelection(): Boolean = mSubtitleManager.sharesKernelSelection()

    fun setTrackSelected(selected: Boolean) {
        loadRevision++
        mLoadSubtitleJob?.cancel()
        mLoadSubtitleJob = null
        mSubtitleLoading = false
        if (mTrackSelected == selected) {
            return
        }
        mTrackSelected = selected
        if (!selected) {
            mLoadSubtitleJob?.cancel()
            mSubtitleLoading = false
            mFindSubtitleJob?.cancel()
            lifecycleScope.launch(Dispatchers.Main) {
                sendEmptySubtitle()
            }
            if (mSubtitleManager.clearBackendSubtitle()) {
                mSubtitleLoaded = false
            }
            return
        }

        if (!mSubtitleLoaded && !mSubtitleLoading) {
            reloadCurrentTrack()
        }
    }

    fun updateOffsetTime() {
        // 当字幕偏移时间改变时，可以立即重新寻找字幕
        // 但由于当前是每500ms寻找一次字幕，所以忽略此操作
    }

    private fun loadSubtitleAsync(
        track: VideoTrackBean,
        subtitlePath: String,
        onAdded: (VideoTrackBean) -> Unit = {}
    ) {
        mLoadSubtitleJob?.cancel()
        val revision = ++loadRevision
        mSubtitleLoading = true
        mLoadSubtitleJob =
            lifecycleScope.launch(Dispatchers.Main) {
                try {
                    val loaded = mSubtitleManager.loadSubtitle(subtitlePath)
                    ensureActive()
                    if (revision != loadRevision) return@launch
                    if (loaded) {
                        mFindSubtitleJob?.cancel()
                        mAddedTrack = track
                        mSubtitleLoaded = true
                        mSubtitleLoading = false
                        mLoadSubtitleJob = null
                        sendEmptySubtitle()
                        onAdded(track)
                    } else {
                        ToastCenter.showOriginalToast("加载字幕失败，请检查文件格式和内容")
                    }
                } finally {
                    if (revision == loadRevision) {
                        mSubtitleLoading = false
                    }
                }
            }
    }

    fun reloadCurrentTrack() {
        val track = mAddedTrack ?: return
        val subtitlePath = track.type.getSubtitle(track.trackResource) ?: return
        loadSubtitleAsync(track, subtitlePath)
    }

    fun clearTrack() {
        loadRevision++
        mFindSubtitleJob?.cancel()
        mLoadSubtitleJob?.cancel()
        mSubtitleManager.release()
        mAddedTrack = null
        mTrackSelected = false
        mSubtitleLoaded = false
        mSubtitleLoading = false
        sendEmptySubtitle()
    }

    private fun showUnsupportedFormatDialog(extension: String) {
        if (unsupportedFormatDialog?.isShowing == true) {
            return
        }
        val label = if (extension.startsWith(".")) extension else ".$extension"
        unsupportedFormatDialog =
            AlertDialog
                .Builder(context)
                .setTitle(R.string.subtitle_backend_unsupported_title)
                .setMessage(
                    context.getString(R.string.subtitle_backend_unsupported_message, label),
                ).setPositiveButton(R.string.subtitle_backend_keep_action, null)
                .setOnDismissListener { unsupportedFormatDialog = null }
                .show()
    }
}
