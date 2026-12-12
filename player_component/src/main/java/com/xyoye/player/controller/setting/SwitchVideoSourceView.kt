package com.xyoye.player.controller.setting

import android.content.Context
import android.util.AttributeSet
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.rubensousa.dpadrecyclerview.DpadRecyclerView
import com.xyoye.common_component.adapter.addItem
import com.xyoye.common_component.adapter.buildAdapter
import com.xyoye.common_component.adapter.setupDiffUtil
import com.xyoye.common_component.extension.setData
import com.xyoye.common_component.extension.vertical
import com.xyoye.common_component.utils.dp2px
import com.xyoye.common_component.utils.view.ItemDecorationOrientation
import com.xyoye.data_component.bean.VideoSourceBean
import com.xyoye.data_component.enums.SettingViewType
import com.xyoye.player_component.R
import com.xyoye.player_component.databinding.ItemVideoSourceBinding
import com.xyoye.player_component.databinding.LayoutSwitchVideoSourceBinding

/**
 * Created by xyoye on 2021/11/28.
 */

class SwitchVideoSourceView
    @JvmOverloads
    constructor(
        context: Context,
        attrs: AttributeSet? = null,
        defStyleAttr: Int = 0
    ) : BaseSettingView<LayoutSwitchVideoSourceBinding>(context, attrs, defStyleAttr) {
        private var switchVideoSourceBlock: ((Int) -> Unit)? = null
        private val mVideoSources = mutableListOf<VideoSourceBean>()

        init {
            initRv()
        }

        override fun getLayoutId() = R.layout.layout_switch_video_source

        override fun getSettingViewType() = SettingViewType.SWITCH_VIDEO_SOURCE

        override fun onViewShow() {
            buildVideoSource()
        }

        override fun onViewHide() {
            viewBinding.sourceRv.focusedChild?.clearFocus()
            viewBinding.sourceRv.clearFocus()
        }

        fun setSwitchVideoSourceBlock(block: (Int) -> Unit) {
            switchVideoSourceBlock = block
        }

        private fun initRv() {
            viewBinding.sourceRv.apply {
                layoutManager = vertical()

                adapter =
                    buildAdapter {
                        setupDiffUtil {
                            areItemsTheSame { old, new -> (old as VideoSourceBean).index == (new as VideoSourceBean).index }
                        }
                        addItem<VideoSourceBean, ItemVideoSourceBinding>(R.layout.item_video_source) {
                            initView { data, _, _ ->
                                itemBinding.sourceItem.isSelected = data.isCurrent
                                itemBinding.sourceCurrent.isVisible = data.isCurrent
                                itemBinding.sourceCurrent.text =
                                    if (data.canSwitchVersion) "换版本  ✓" else "✓"
                                itemBinding.sourceCurrent.contentDescription =
                                    if (data.canSwitchVersion) "正在播放，按确认键换版本" else "正在播放"
                                itemBinding.tvSourceName.text = data.title
                                itemBinding.sourceItem.setOnFocusChangeListener { _, focused ->
                                    if (focused) viewBinding.sourceFullTitle.text = data.title
                                }
                                itemBinding.sourceItem.setOnClickListener {
                                    if (!data.isCurrent || data.canSwitchVersion) {
                                        switchVideoSourceBlock?.invoke(data.index)
                                    }
                                }
                            }
                        }
                    }

                addItemDecoration(
                    ItemDecorationOrientation(
                        dividerPx = dp2px(10),
                        headerFooterPx = 0,
                        orientation = RecyclerView.VERTICAL,
                    ),
                )
            }
        }

        private fun buildVideoSource() {
            mVideoSources.clear()

            val videoSource = mControlWrapper.getVideoSource()
            viewBinding.switchVideoSourceTv.text = if (videoSource.isDirectoryQueue()) "文件列表" else "选集"
            viewBinding.sourceSummary.text = "当前播放 · 第 ${videoSource.getGroupIndex() + 1} / ${videoSource.getGroupSize()} 项"
            viewBinding.sourceFullTitle.text = videoSource.indexTitle(videoSource.getGroupIndex())
            for (index in 0 until videoSource.getGroupSize()) {
                val current = index == videoSource.getGroupIndex()
                val title = videoSource.indexTitle(index)
                mVideoSources.add(
                    VideoSourceBean(
                        index,
                        title,
                        current,
                        canSwitchVersion = current && videoSource.canChooseCurrentVersion()
                    ),
                )
            }
            viewBinding.sourceRv.setData(mVideoSources)
            val list = viewBinding.sourceRv
            if (list is DpadRecyclerView) {
                list.setSelectedPosition(videoSource.getGroupIndex())
            } else {
                list.scrollToPosition(videoSource.getGroupIndex())
            }
        }

        override fun onViewShowed() {
            viewBinding.sourceSummary.isFocusable = mVideoSources.isEmpty()
            if (mVideoSources.isEmpty()) viewBinding.sourceSummary.requestFocus() else viewBinding.sourceRv.requestFocus()
        }
    }
