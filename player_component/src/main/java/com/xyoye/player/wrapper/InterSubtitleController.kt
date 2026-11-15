package com.xyoye.player.wrapper

import com.xyoye.subtitle.MixedSubtitle

/**
 * Created by xyoye on 2021/4/15.
 */

interface InterSubtitleController : InterVideoTrack {
    fun sharesKernelSubtitleSelection(): Boolean = false

    /**
     * 更新字幕偏移时间
     */
    fun updateSubtitleOffsetTime()

    /**
     * 更新字幕文字大小
     */
    fun updateTextSize()

    /**
     * 更新字幕文字描边宽度
     */
    fun updateStrokeWidth()

    /**
     * 更新字幕文字颜色
     */
    fun updateTextColor()

    /**
     * 更新字幕文字描边颜色
     */
    fun updateStrokeColor()

    /**
     * 更新字幕透明度
     */
    fun updateAlpha()

    /**
     * 更新字幕垂直偏移
     */
    fun updateVerticalOffset()

    /**
     * 更新字幕阴影
     */
    fun updateShadow()

    /**
     * 改变字幕显示状态
     */
    fun toggleSubtitleVisible()

    /**
     * 显式设置字幕显示状态，供 UI 与状态恢复使用
     */
    fun setUserSubtitleVisible(visible: Boolean)

    /**
     * 当前用户层面的字幕显示状态
     */
    fun isUserSubtitleVisible(): Boolean

    /**
     * 字幕输出
     */
    fun onSubtitleTextOutput(subtitle: MixedSubtitle)
}
