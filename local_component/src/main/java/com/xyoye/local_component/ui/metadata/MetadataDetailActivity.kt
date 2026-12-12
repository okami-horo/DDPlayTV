package com.xyoye.local_component.ui.metadata

import android.graphics.drawable.Animatable
import android.os.Bundle
import android.os.Parcelable
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import coil.dispose
import coil.load
import com.alibaba.android.arouter.facade.annotation.Route
import com.alibaba.android.arouter.launcher.ARouter
import com.rubensousa.dpadrecyclerview.ParentAlignment
import com.xyoye.common_component.base.BaseActivity
import com.xyoye.common_component.config.RouteTable
import com.xyoye.common_component.extension.collectAtStarted
import com.xyoye.common_component.extension.horizontal
import com.xyoye.common_component.focus.applyDpadFocusable
import com.xyoye.common_component.metadata.MetadataCoordinator
import com.xyoye.common_component.metadata.SeriesScanState
import com.xyoye.common_component.playback.handoff.PlaybackNavigation
import com.xyoye.common_component.playback.handoff.PlaybackSubmissionResult
import com.xyoye.common_component.playback.userMessage
import com.xyoye.common_component.storage.catalog.CatalogSourceReader
import com.xyoye.common_component.weight.BottomActionDialog
import com.xyoye.common_component.weight.ToastCenter
import com.xyoye.data_component.bean.SheetActionBean
import com.xyoye.data_component.entity.MediaAsset
import com.xyoye.local_component.BR
import com.xyoye.local_component.R
import com.xyoye.local_component.databinding.ActivityMetadataDetailBinding
import com.xyoye.local_component.databinding.ItemMetadataEpisodeBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Route(path = RouteTable.Local.MetadataDetail)
class MetadataDetailActivity : BaseActivity<MetadataLibraryViewModel, ActivityMetadataDetailBinding>() {
    private val kind get() = intent.getStringExtra("kind") ?: "movie"
    private val tmdbId get() = intent.getLongExtra("tmdbId", 0)
    private var current = MetadataLibraryState()
    private var selectedSeason: Int? = null
    private var groups = emptyMap<String, List<MediaAsset>>()
    private var episodeVersions = emptyMap<Pair<Int, Int>, EpisodeVersions>()
    private var episodePicker: EpisodePicker? = null
    private var allAssets = emptyList<MediaAsset>()
    private var projected = emptyList<MetadataHistory>()
    private var recent: MetadataHistory? = null
    private var startEpisode: Pair<Int, Int>? = null
    private var startCopies = emptyList<MediaAsset>()
    private var playableIds = emptySet<Long>()
    private var sources = emptyMap<Int, String>()
    private var rowsJob: Job? = null
    private var initialized = false
    private var savedFocusId = View.NO_ID
    private var savedEpisodeKey: String? = null
    private var savedListState: Parcelable? = null
    private var renderedSeason: Int? = null
    private var playbackFailure: String? = null
    private var scanState: SeriesScanState? = null
    private var scanIconRunning = false
    private var mergedEpisodeHint = false
    private var overviewTitle = "作品简介"
    private var overviewText = ""
    private var artworkKey: Pair<String?, String?>? = null
    private val files =
        MetadataEpisodeAdapter { key ->
            val parts = key.split(':')
            val season = parts.getOrNull(1)?.toIntOrNull()
            val episode = parts.getOrNull(2)?.toIntOrNull()
            if (season != null && episode != null) {
                chooseEpisode(season to episode)
            } else {
                chooseFiles(groups[key].orEmpty(), false)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        selectedSeason = savedInstanceState?.getInt("season", -1)?.takeIf { it >= 0 }
        savedFocusId = savedInstanceState?.getInt("focusId", View.NO_ID) ?: View.NO_ID
        savedEpisodeKey = savedInstanceState?.getString("episodeKey")
        savedListState = savedInstanceState?.getParcelable("listState")
        playbackFailure = savedInstanceState?.getString("playbackFailure")
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        selectedSeason?.let { outState.putInt("season", it) }
        val list = dataBinding.files
        outState.putInt(
            "focusId",
            if (list.hasFocus()) {
                list.id
            } else if (dataBinding.seasons.hasFocus()) {
                R.id.seasons
            } else {
                currentFocus?.id
                    ?: View.NO_ID
            }
        )
        files.currentList.getOrNull(list.getSelectedPosition())?.let { outState.putString("episodeKey", it.card.key) }
        outState.putParcelable("listState", list.layoutManager?.onSaveInstanceState())
        outState.putString("playbackFailure", playbackFailure)
        super.onSaveInstanceState(outState)
    }

    override fun initViewModel() = ViewModelInit(BR.viewModel, MetadataLibraryViewModel::class.java)

    override fun getLayoutId() = R.layout.activity_metadata_detail

    override fun initView() {
        dataBinding.detailScroll.isSmoothScrollingEnabled = false
        dataBinding.detailScroll.isFocusable = false
        dataBinding.detailScroll.isFocusableInTouchMode = false
        (dataBinding.root as android.view.ViewGroup).descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
        dataBinding.files.apply {
            layoutManager = horizontal()
            addItemDecoration(
                com.xyoye.common_component.utils.view
                    .ItemDecorationSpace(0, 0, (4 * resources.displayMetrics.density).toInt(), 0)
            )
            setParentAlignment(ParentAlignment(fraction = 0.8f))
            adapter = files
            setFocusOutAllowed(false, false)
            setFocusOutSideAllowed(true, true)
        }
        dataBinding.resume.setOnClickListener {
            playbackFailure = null
            val latest = recent
            if (latest?.asset?.available == false) {
                latest.episodes.firstOrNull()?.let { showEpisodePicker(it.seasonNumber to it.episodeNumber) }
            } else {
                latest?.let { viewModel.play(it.history) } ?: startEpisode?.let(::chooseEpisode) ?: chooseFiles(startCopies, false)
            }
        }
        if (kind == "tv") {
            dataBinding.scanEpisodes.setOnClickListener {
                if (scanState?.running == true) return@setOnClickListener
                playbackFailure = null
                MetadataCoordinator.startSeriesScan(tmdbId, recent?.asset?.libraryId ?: startCopies.firstOrNull()?.libraryId)
            }
            MetadataCoordinator.seriesScans.collectAtStarted(this) { scans ->
                scanState = scans[tmdbId]
                if (!dataBinding.loadingShelf.isVisible) renderFeedback()
            }
        }
        dataBinding.correct.setOnClickListener { chooseFiles(allAssets, true) }
        dataBinding.browse.setOnClickListener { ARouter.getInstance().build(RouteTable.Local.MetadataLibrary).navigation() }
        dataBinding.synopsis.setOnClickListener {
            AlertDialog
                .Builder(this)
                .setTitle(overviewTitle)
                .setMessage(overviewText)
                .show()
        }
        viewModel.state.collectAtStarted(this) {
            current = it
            if (it.loaded) render()
        }
        viewModel.playEvents.collectAtStarted(this) { result ->
            when (result) {
                is PlaybackSubmissionResult.Accepted ->
                    ARouter
                        .getInstance()
                        .build(RouteTable.Player.Player)
                        .withString(PlaybackNavigation.REQUEST_ID, result.requestId)
                        .navigation(this@MetadataDetailActivity, PLAYBACK_REQUEST)
                is PlaybackSubmissionResult.Rejected -> {
                    showPlaybackFailure(result.failure.userMessage())
                    ToastCenter.showError(result.failure.userMessage())
                }
            }
        }
    }

    @Deprecated("Activity result bridge required by the existing ARouter entry")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: android.content.Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PLAYBACK_REQUEST) {
            val failure = data?.getStringExtra(PlaybackNavigation.FAILURE_MESSAGE)
            if (failure != null) showPlaybackFailure(failure) else intent.removeExtra(MISSING_HISTORY_ID)
        }
    }

    private fun showPlaybackFailure(message: String) {
        playbackFailure = if (dataBinding.scanEpisodes.isVisible) "$message · 可扫描剧集核对" else message
        renderFeedback()
    }

    private fun renderFeedback() {
        val scan = scanState
        val running = scan?.running == true
        val button = dataBinding.scanEpisodes
        if (scanIconRunning != running) {
            scanIconRunning = running
            (button.compoundDrawablesRelative.first() as? Animatable)?.stop()
            button.setText(if (running) R.string.metadata_scanning_episodes else R.string.metadata_scan_episodes)
            button.setCompoundDrawablesRelativeWithIntrinsicBounds(
                if (running) R.drawable.series_ic_scan_running else R.drawable.series_ic_scan,
                0,
                0,
                0
            )
        }
        if (running && button.isShown) (button.compoundDrawablesRelative.first() as? Animatable)?.start()
        val text =
            listOfNotNull(playbackFailure, scan?.summary).joinToString(" · ").ifEmpty {
                if (mergedEpisodeHint) "合并集共享同一文件进度" else ""
            }
        dataBinding.hint.text = text
        dataBinding.hint.isVisible = text.isNotEmpty()
        dataBinding.hint.setTextColor(if (playbackFailure != null || scan?.warning == true) 0xFFE2BC94.toInt() else 0xFFB4BFD0.toInt())
        if (kind == "tv") {
            val heading = dataBinding.episodeHeading
            val params = heading.layoutParams as ViewGroup.MarginLayoutParams
            val margin = if (text.isNotEmpty()) 2.667f else 9.333f
            val pixels = (margin * resources.displayMetrics.density + 0.5f).toInt()
            if (params.bottomMargin != pixels) {
                params.bottomMargin = pixels
                heading.layoutParams = params
            }
        }
    }

    override fun onStop() {
        (dataBinding.scanEpisodes.compoundDrawablesRelative.first() as? Animatable)?.stop()
        super.onStop()
    }

    override fun onDestroy() {
        episodePicker?.dialog?.dismiss()
        super.onDestroy()
    }

    private fun render() {
        rowsJob?.cancel()
        val state = current
        val knownWork = state.works.find { it.mediaKind == kind && it.tmdbId == tmdbId }
        val bound = state.bindings.filter { it.mediaKind == kind && it.tmdbId == tmdbId }.associateBy { it.assetId }
        val assets = state.assets.filter { it.assetId in bound }
        val assetIds = assets.mapTo(hashSetOf()) { it.assetId }
        val mapped = state.episodes.mapTo(hashSetOf()) { it.assetId }
        val playableAssets =
            assets.filter { asset ->
                val binding = bound.getValue(asset.assetId)
                asset.available &&
                    binding.failure != "FILE_CHANGED" &&
                    (kind != "tv" || asset.assetId !in mapped || binding.state == "MATCHED")
            }
        val playable = playableAssets.mapTo(hashSetOf()) { it.assetId }
        val links =
            state.episodes.filter { link ->
                link.assetId in assetIds &&
                    bound[link.assetId]?.let { it.state == "MATCHED" && it.failure != "FILE_CHANGED" } == true
            }
        val linksByAsset = links.groupBy { it.assetId }
        val versionsByEpisode =
            assets
                .flatMap { asset ->
                    linksByAsset[asset.assetId].orEmpty().map { (it.seasonNumber to it.episodeNumber) to asset }
                }.groupBy({ it.first }, { it.second })
                .mapValues { (_, known) -> EpisodeVersions(known, known.filter { it.assetId in playable }) }
        val history = projectMetadataHistory(state)
        val latest =
            history
                .filter { it.kind == kind && it.tmdbId == tmdbId }
                .detailResumeHistory(intent.getIntExtra("historyId", 0), intent.getIntExtra(MISSING_HISTORY_ID, 0))
        val seasonNumbers = links.map { it.seasonNumber }.distinct().sortedBy { if (it == 0) Int.MAX_VALUE else it }
        val playableSeasons =
            links
                .filter { link ->
                    link.assetId in playable
                }.map { it.seasonNumber }
                .distinct()
        selectedSeason = initialDetailSeason(seasonNumbers, selectedSeason, latest)
        if (!initialized && latest == null && selectedSeason !in playableSeasons && playableSeasons.isNotEmpty()) {
            selectedSeason = initialDetailSeason(playableSeasons, null, null)
        }
        val season = selectedSeason
        val seasonEpisodes = versionsByEpisode.filterKeys { it.first == season }
        val grouped = linkedMapOf<String, List<MediaAsset>>()
        if (kind == "movie") {
            if (assets.isNotEmpty()) grouped["movie"] = assets
        } else {
            seasonEpisodes.entries.sortedBy { it.key.second }.forEach { (episode, versions) ->
                grouped["episode:$season:${episode.second}"] = versions.known
            }
            assets.filter { it.assetId !in linksByAsset }.forEach { grouped["asset:${it.assetId}"] = listOf(it) }
        }
        val firstLink =
            links
                .filter { it.assetId in playable }
                .sortedWith(
                    compareBy<com.xyoye.data_component.entity.MediaBindingEpisode> {
                        if (it.seasonNumber ==
                            0
                        ) {
                            Int.MAX_VALUE
                        } else {
                            it.seasonNumber
                        }
                    }.thenBy { it.episodeNumber }
                ).firstOrNull()
        val firstEpisode = firstLink?.takeIf { kind == "tv" }?.let { it.seasonNumber to it.episodeNumber }
        val firstCopies = firstEpisode?.let { versionsByEpisode.getValue(it).playable } ?: playableAssets.take(1)
        val resumeLink = latest?.episodes?.firstOrNull()
        val hasAlternate =
            latest?.asset?.available == false &&
                resumeLink != null &&
                versionsByEpisode[resumeLink.seasonNumber to resumeLink.episodeNumber]?.playable?.isNotEmpty() == true
        rowsJob =
            lifecycleScope.launch {
                val (work, episodeData, libraries) =
                    withContext(Dispatchers.IO) {
                        val episodes = season?.let { viewModel.repository.dao.episodes(tmdbId, it) }.orEmpty()
                        val sources =
                            assets.map { it.libraryId }.distinct().associateWith {
                                viewModel.repository.database
                                    .getMediaLibraryDao()
                                    .getById(it)
                            }
                        Triple(knownWork ?: viewModel.repository.dao.work(kind, tmdbId), episodes, sources)
                    }
                groups = grouped
                episodeVersions = versionsByEpisode
                allAssets = assets
                projected = history
                recent = latest
                startEpisode = firstEpisode?.takeIf { it.second > 0 }
                startCopies = firstCopies
                playableIds = playable
                sources = libraries.mapValues { (id, library) -> library?.displayName.orEmpty().ifBlank { "来源 $id" } }
                overviewTitle = work?.title ?: "作品简介"
                overviewText = work?.overview.orEmpty()
                dataBinding.title.text = work?.title ?: "作品资料暂不可用"
                dataBinding.eyebrow.text = if (latest != null) "回到故事之中" else "即将开始的故事"
                dataBinding.workMeta.isVisible = work != null
                dataBinding.workMeta.text =
                    listOf(work?.releaseDate?.take(4).orEmpty(), work?.genres.orEmpty(), if (kind == "tv") "剧集" else "电影")
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                dataBinding.overview.text = work?.overview?.ifBlank { "暂无作品简介" } ?: "可以从媒体库检查来源与作品资料。"
                renderArtwork(work?.backdrop, work?.poster)
                dataBinding.synopsis.isVisible = !work?.overview.isNullOrBlank()
                dataBinding.synopsis.applyDpadFocusable(dataBinding.synopsis.isVisible)
                dataBinding.correct.applyDpadFocusable(assets.isNotEmpty())
                dataBinding.correct.isVisible = assets.isNotEmpty()
                dataBinding.correct.isEnabled = assets.isNotEmpty()
                val canResume = latest?.asset?.available?.let { it || hasAlternate } ?: firstCopies.isNotEmpty()
                dataBinding.resume.isEnabled = canResume
                dataBinding.resume.applyDpadFocusable(canResume)
                dataBinding.resume.alpha = if (canResume) 1f else 0.45f
                val progress = latest?.let { historyPercent(it.history) }
                dataBinding.resumeProgress.isVisible = progress != null
                dataBinding.resumeProgress.progress = progress ?: 0
                dataBinding.resume.text =
                    when {
                        hasAlternate -> "选择可用版本"
                        latest != null && kind == "tv" && latest.episodes.size == 1 -> "继续播放 · 第 ${latest.episodes.first().episodeNumber} 集"
                        latest != null -> "继续播放"
                        else -> "开始观看"
                    }
                dataBinding.resumeNote.text =
                    when {
                        latest?.asset?.available == false && resumeLink != null -> {
                            val reason = if (hasAlternate) "上次版本缺失" else "上次观看的第 ${resumeLink.episodeNumber} 集文件缺失"
                            "$reason · ${historyProgress(latest.history, "本文件")}"
                        }
                        latest?.asset?.available == false -> "上次文件暂不可用，请检查来源；可以选择其他版本。"
                        latest != null -> "${latest.subtitle} · ${sources[latest.asset?.libraryId].orEmpty()}"
                        firstLink != null -> "${seasonLabel(
                            firstLink.seasonNumber
                        )} · 第 ${firstLink.episodeNumber} 集 · ${sources[firstCopies.firstOrNull()?.libraryId].orEmpty()}"
                        firstCopies.isNotEmpty() -> sources[firstCopies.first().libraryId].orEmpty()
                        else -> "暂无可播放文件"
                    }
                dataBinding.sourceLabel.text =
                    listOfNotNull(
                        sources[(latest?.asset ?: firstCopies.firstOrNull())?.libraryId],
                        season?.let(::seasonLabel)
                    ).joinToString(" · ")
                dataBinding.seasonScroll.isVisible = seasonNumbers.size > 1
                dataBinding.seasonLabel.isVisible = seasonNumbers.size == 1
                dataBinding.seasonLabel.text = season?.let(::seasonLabel).orEmpty()
                if (dataBinding.seasons.children
                        .map { it.tag }
                        .toList() != seasonNumbers
                ) {
                    dataBinding.seasons.removeAllViews()
                    seasonNumbers.forEachIndexed { index, number ->
                        val button = layoutInflater.inflate(R.layout.item_metadata_season, dataBinding.seasons, false) as Button
                        button.id = View.generateViewId()
                        button.tag = number
                        button.text = seasonLabel(number)
                        button.setOnClickListener {
                            selectedSeason = number
                            render()
                        }
                        dataBinding.seasons.addView(button)
                        if (index == seasonNumbers.lastIndex) {
                            val params = button.layoutParams as ViewGroup.MarginLayoutParams
                            params.marginEnd = 0
                            button.layoutParams = params
                        }
                    }
                }
                dataBinding.seasons.children.forEach { it.isSelected = it.tag == season }
                val scanButton = dataBinding.scanEpisodes
                val canScan =
                    kind == "tv" &&
                        assets.any { asset ->
                            libraries[asset.libraryId]?.let { CatalogSourceReader.canScanDirectory(it, asset.parentPath) } == true
                        }
                scanButton.isVisible = canScan
                scanButton.applyDpadFocusable(canScan)
                if (seasonNumbers.size > 1) {
                    val measure = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                    dataBinding.seasons.measure(measure, measure)
                    val width = dataBinding.seasons.measuredWidth.coerceAtMost((280 * resources.displayMetrics.density).toInt())
                    val params = dataBinding.seasonScroll.layoutParams
                    if (params.width != width) {
                        params.width = width
                        dataBinding.seasonScroll.layoutParams = params
                    }
                }
                dataBinding.episodesTitle.text = if (kind == "movie") "影片文件" else "剧集"
                dataBinding.episodeCount.text =
                    if (kind == "movie") {
                        "${assets.size} 个版本"
                    } else {
                        val missing = seasonEpisodes.values.count { it.missing }
                        "${seasonEpisodes.values.count { it.playable.isNotEmpty() }} 集可播" +
                            if (missing > 0) " · $missing 集缺失" else ""
                    }
                mergedEpisodeHint = linksByAsset.any { it.value.size > 1 }
                renderFeedback()
                val primary =
                    if (canResume) {
                        dataBinding.resume
                    } else if (assets.isNotEmpty()) {
                        dataBinding.correct
                    } else if (dataBinding.synopsis.isVisible) {
                        dataBinding.synopsis
                    } else {
                        dataBinding.browse
                    }
                val seasonButtons = if (seasonNumbers.size > 1) dataBinding.seasons.children.toList() else emptyList()
                val selectedSeasonButton = seasonButtons.firstOrNull { it.tag == season }
                val up = selectedSeasonButton ?: scanButton.takeIf { canScan } ?: primary
                val upId = if (canScan && dataBinding.files.hasFocus() && files.upTarget == scanButton.id) scanButton.id else up.id
                setShelfUpTarget(upId)
                val cards =
                    grouped.map { (key, copies) ->
                        val number = key.takeIf { it.startsWith("episode:") }?.substringAfterLast(':')?.toIntOrNull()
                        val episode = episodeData.find { it.episodeNumber == number }
                        val versions = if (season != null && number != null) seasonEpisodes[season to number] else null
                        val displayCopies = versions?.playable?.ifEmpty { copies } ?: copies
                        val entry = history.firstOrNull { item -> displayCopies.any { it.assetId == item.asset?.assetId } }
                        val merged = displayCopies.any { linksByAsset[it.assetId].orEmpty().size > 1 }
                        val label =
                            when {
                                key == "movie" -> work?.title ?: "播放电影"
                                number != null -> "%02d · %s".format(number, episode?.title?.ifBlank { "第 $number 集" } ?: "第 $number 集")
                                else -> "季集待确认 · ${copies.first().fileName}"
                            }
                        val missing = versions?.missing ?: copies.none { it.available }
                        val versionCount = versions?.playable?.size ?: copies.size
                        val description =
                            listOfNotNull(
                                if (missing) {
                                    if (kind == "tv") {
                                        "文件缺失"
                                    } else {
                                        "文件暂不可用"
                                    }
                                } else {
                                    null
                                },
                                entry?.let { historyProgress(it.history, if (merged || kind == "movie") "文件" else "本集") },
                                "$versionCount 个版本".takeIf { versionCount > 1 },
                                if (merged) "合并集" else null
                            ).joinToString(" · ").ifBlank { sources[displayCopies.first().libraryId].orEmpty() }
                        MetadataEpisodeCard(
                            MetadataCard(
                                key,
                                label,
                                description,
                                episode?.still ?: work?.poster?.takeIf {
                                    kind == "movie"
                                },
                                entry?.let { historyPercent(it.history) }
                            ),
                            number?.let { "%02d".format(it) } ?: "▶",
                            copies.any { it.assetId == latest?.asset?.assetId },
                            kind == "tv" && missing
                        )
                    }
                val hadListFocus = dataBinding.files.hasFocus()
                val focusedKey =
                    files.currentList
                        .getOrNull(dataBinding.files.getSelectedPosition())
                        ?.card
                        ?.key
                val previousPosition = dataBinding.files.getSelectedPosition()
                val seasonChanged = renderedSeason != season
                renderedSeason = season
                dataBinding.files.isVisible = cards.isNotEmpty()
                dataBinding.loadingShelf.isVisible = false
                val showBrowse = cards.isEmpty() || kind == "tv" && !canScan
                dataBinding.emptyPanel.isVisible = showBrowse
                dataBinding.emptyPanel.minimumHeight = if (cards.isEmpty()) (136.667f * resources.displayMetrics.density).toInt() else 0
                dataBinding.detailStatus.text =
                    when {
                        work == null -> "作品资料暂不可用，可从媒体库检查来源。"
                        kind == "tv" && !canScan -> "还没有可扫描的目录，请从媒体库找到剧集文件。"
                        else -> "还没有发现这部作品的文件。"
                    }
                dataBinding.browse.isVisible = showBrowse
                sizeEpisodeShelf(cards)
                val shelfTarget = if (cards.isNotEmpty()) dataBinding.files else dataBinding.browse
                val headerControls = seasonButtons + listOfNotNull(scanButton.takeIf { canScan })
                headerControls.forEachIndexed { index, button ->
                    button.nextFocusUpId = primary.id
                    button.nextFocusLeftId = headerControls.getOrNull(index - 1)?.id ?: button.id
                    button.nextFocusRightId = headerControls.getOrNull(index + 1)?.id ?: button.id
                    button.nextFocusDownId = shelfTarget.id
                    button.setOnKeyListener { _, code, event ->
                        if (code == KeyEvent.KEYCODE_DPAD_DOWN && event.action == KeyEvent.ACTION_DOWN) {
                            setShelfUpTarget(button.id)
                            shelfTarget.requestFocus()
                        } else {
                            false
                        }
                    }
                }
                dataBinding.browse.nextFocusUpId = if (cards.isNotEmpty()) R.id.files else up.id
                dataBinding.files.nextFocusDownId = if (showBrowse) R.id.browse else View.NO_ID
                listOf(dataBinding.resume, dataBinding.synopsis, dataBinding.correct).forEach { action ->
                    val down =
                        when {
                            selectedSeasonButton != null -> selectedSeasonButton
                            cards.isNotEmpty() -> dataBinding.files
                            canScan -> scanButton
                            else -> dataBinding.browse
                        }
                    action.nextFocusDownId = down.id
                    action.setOnKeyListener { _, code, event ->
                        if (code == KeyEvent.KEYCODE_DPAD_DOWN && event.action == KeyEvent.ACTION_DOWN) {
                            if (down == dataBinding.files) setShelfUpTarget(up.id)
                            down.requestFocus()
                            true
                        } else {
                            false
                        }
                    }
                }
                dataBinding.resume.nextFocusRightId = if (dataBinding.synopsis.isVisible) R.id.synopsis else R.id.correct
                dataBinding.correct.nextFocusLeftId = if (dataBinding.synopsis.isVisible) R.id.synopsis else primary.id
                dataBinding.synopsis.nextFocusLeftId = primary.id
                files.submitList(cards) {
                    if (isDestroyed || isFinishing) return@submitList
                    val key =
                        if (!initialized) {
                            savedEpisodeKey
                        } else if (!seasonChanged) {
                            focusedKey
                        } else {
                            null
                        }
                    val selected =
                        cards.indexOfFirst { it.card.key == key }.takeIf { it >= 0 }
                            ?: cards.indexOfFirst { it.lastWatched }.takeIf { it >= 0 && (!initialized || seasonChanged) }
                            ?: if (hadListFocus && !seasonChanged) previousPosition.coerceIn(0, (cards.size - 1).coerceAtLeast(0)) else 0
                    if (cards.isNotEmpty() && dataBinding.files.getSelectedPosition() != selected) {
                        dataBinding.files.setSelectedPosition(selected)
                    }
                    if (!initialized) {
                        savedListState?.let { dataBinding.files.layoutManager?.onRestoreInstanceState(it) }
                        savedListState = null
                        val target =
                            (if (savedFocusId == R.id.seasons) up else findViewById<View>(savedFocusId))
                                ?.takeIf { it.isShown && it.isEnabled && it.isFocusable }
                        initialized = true
                        dataBinding.root.post {
                            (dataBinding.root as android.view.ViewGroup).descendantFocusability =
                                android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS
                            if (!isDestroyed && !dataBinding.root.isInTouchMode) {
                                when {
                                    target != null -> target.requestFocus()
                                    canResume -> dataBinding.resume.requestFocus()
                                    cards.any { card -> grouped[card.card.key].orEmpty().any { it.assetId in playable } } -> {
                                        dataBinding.files.setSelectedPosition(
                                            cards.indexOfFirst { card ->
                                                grouped[card.card.key].orEmpty().any { it.assetId in playable }
                                            }
                                        )
                                        dataBinding.files.requestFocus()
                                    }
                                    canScan -> scanButton.requestFocus()
                                    assets.isNotEmpty() -> dataBinding.correct.requestFocus()
                                    else -> dataBinding.browse.requestFocus()
                                }
                            }
                        }
                    } else if (hadListFocus && cards.isEmpty() || currentFocus?.isShown != true || currentFocus?.isFocusable != true) {
                        if (canScan) scanButton.requestFocus() else primary.requestFocus()
                    }
                }
                updateEpisodePicker()
            }
    }

    private fun setShelfUpTarget(id: Int) {
        files.upTarget = id
        dataBinding.files.children.forEach { it.nextFocusUpId = id }
    }

    private fun sizeEpisodeShelf(cards: List<MetadataEpisodeCard>) {
        if (cards.isEmpty()) return
        // DpadRecyclerView needs an explicit cross-axis size inside the scrolling page.
        val sample = ItemMetadataEpisodeBinding.inflate(layoutInflater, dataBinding.files, false)
        val width = View.MeasureSpec.makeMeasureSpec(sample.root.layoutParams.width, View.MeasureSpec.EXACTLY)
        val height = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        val contentHeight =
            cards.maxOf { item ->
                sample.cardTitle.text = item.card.title
                sample.cardSubtitle.text = item.card.subtitle
                sample.root.measure(width, height)
                sample.root.measuredHeight
            }
        dataBinding.files.apply {
            val shelfHeight = contentHeight + paddingTop + paddingBottom
            if (layoutParams.height != shelfHeight) layoutParams = layoutParams.apply { this.height = shelfHeight }
        }
    }

    private fun renderArtwork(
        backdrop: String?,
        poster: String?
    ) {
        val key = backdrop?.takeIf { it.isNotBlank() } to poster?.takeIf { it.isNotBlank() }
        if (artworkKey == key) return
        artworkKey = key
        dataBinding.poster.dispose()
        dataBinding.posterFrame.isVisible = false
        dataBinding.backdropScrim.isVisible = true
        dataBinding.backdrop.alpha = 1f
        if (android.os.Build.VERSION.SDK_INT >= 31) dataBinding.backdrop.setRenderEffect(null)
        if (key.first == null) {
            showPoster(key.second)
        } else {
            dataBinding.backdrop.load(key.first) {
                listener(onError = { _, _ -> if (artworkKey == key) showPoster(key.second) })
            }
        }
    }

    private fun showPoster(poster: String?) {
        dataBinding.backdrop.load(poster)
        dataBinding.backdrop.alpha = 0.15f
        if (poster == null) {
            dataBinding.backdropScrim.isVisible = false
            return
        }
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            val radius = 23 * resources.displayMetrics.density
            dataBinding.backdrop.setRenderEffect(
                android.graphics.RenderEffect.createBlurEffect(radius, radius, android.graphics.Shader.TileMode.CLAMP)
            )
        }
        dataBinding.poster.load(poster) {
            // The frame stays hidden until success, so Coil cannot wait for its layout size.
            size(dataBinding.posterFrame.layoutParams.width, dataBinding.posterFrame.layoutParams.height)
            listener(
                onSuccess = { _, _ -> dataBinding.posterFrame.isVisible = true },
                onError = { _, _ -> dataBinding.backdropScrim.isVisible = false }
            )
        }
    }

    private fun chooseEpisode(episode: Pair<Int, Int>) {
        val copies = episodeVersions[episode]?.playable.orEmpty()
        when (copies.size) {
            0 -> showEpisodeUnavailable(episode)
            1 -> open(copies.single(), false, episode.first, episode.second)
            else -> showEpisodePicker(episode)
        }
    }

    private fun showEpisodePicker(episode: Pair<Int, Int>) {
        val copies = episodeVersions[episode]?.playable.orEmpty()
        if (copies.isEmpty()) {
            showEpisodeUnavailable(episode)
            return
        }
        val dialog =
            BottomActionDialog(this, fileActions(copies, false), "选择实际文件版本") { selected ->
                val asset = episodeVersions[episode]?.playable?.firstOrNull { it.assetId == selected.actionId }
                if (asset == null) {
                    false
                } else {
                    open(asset, false, episode.first, episode.second)
                    true
                }
            }
        episodePicker = EpisodePicker(episode, dialog)
        dialog.setOnDismissListener {
            if (episodePicker?.dialog === dialog) episodePicker = null
        }
        dialog.show()
    }

    private fun updateEpisodePicker() {
        val (episode, dialog) = episodePicker ?: return
        val copies = episodeVersions[episode]?.playable.orEmpty()
        if (copies.isEmpty()) {
            episodePicker = null
            dialog.dismiss()
            showEpisodeUnavailable(episode)
        } else {
            dialog.updateActions(fileActions(copies, false))
        }
    }

    private fun showEpisodeUnavailable(episode: Pair<Int, Int>) {
        val message =
            if (episodeVersions[episode]?.missing == true) {
                "第 ${episode.second} 集文件缺失"
            } else {
                "本集文件暂不可用，请检查来源或重新识别。"
            }
        showPlaybackFailure(message)
        if (dataBinding.scanEpisodes.isVisible) dataBinding.scanEpisodes.requestFocus()
    }

    private fun chooseFiles(
        copies: List<MediaAsset>,
        correct: Boolean
    ) {
        if (copies.isEmpty()) return
        if (kind == "tv" && !correct && copies.none { it.available }) {
            showPlaybackFailure("文件缺失")
            if (dataBinding.scanEpisodes.isVisible) dataBinding.scanEpisodes.requestFocus()
            return
        }
        if (copies.size == 1) {
            open(copies.single(), correct)
            return
        }
        BottomActionDialog(
            this,
            fileActions(copies, correct),
            if (correct) "选择要管理的文件" else "选择实际文件版本"
        ) { selected ->
            copies.find { it.assetId == selected.actionId }?.let { open(it, correct) }
            true
        }.show()
    }

    private fun fileActions(
        copies: List<MediaAsset>,
        correct: Boolean
    ): List<SheetActionBean> =
        copies.map { asset ->
            val history = projected.find { it.asset?.assetId == asset.assetId }?.history
            val source = sources[asset.libraryId] ?: "来源 ${asset.libraryId}"
            val status = if (kind == "tv") "文件缺失" else "暂不可用"
            SheetActionBean(
                asset.assetId,
                if (asset.available) source else "$source（$status）",
                R.drawable.ic_local_file,
                "${asset.fileName}\n${history?.let { historyProgress(it) } ?: "尚未观看"}",
                enabled = correct || asset.assetId in playableIds
            )
        }

    private fun open(
        asset: MediaAsset,
        correct: Boolean,
        season: Int? = null,
        episode: Int? = null
    ) {
        if (correct) {
            ARouter
                .getInstance()
                .build(RouteTable.Local.MetadataMatch)
                .withLong("assetId", asset.assetId)
                .navigation()
        } else if (asset.assetId !in playableIds) {
            val message = if (asset.available) "文件已变化，请重新识别" else "文件暂不可用，请检查来源或选择其他版本。"
            showPlaybackFailure(message)
            ToastCenter.showWarning(message)
        } else {
            playbackFailure = null
            viewModel.play(asset, season, episode)
        }
    }

    private data class EpisodeVersions(
        val known: List<MediaAsset>,
        val playable: List<MediaAsset>
    ) {
        val missing get() = known.none { it.available }
    }

    private data class EpisodePicker(
        val episode: Pair<Int, Int>,
        val dialog: BottomActionDialog
    )

    private companion object {
        const val PLAYBACK_REQUEST = 17291
    }
}
