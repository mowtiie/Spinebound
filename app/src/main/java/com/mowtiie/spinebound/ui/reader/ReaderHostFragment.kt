package com.mowtiie.spinebound.ui.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.ActionMode
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.ColorInt
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.mowtiie.spinebound.R
import com.mowtiie.spinebound.core.Traces
import com.mowtiie.spinebound.core.traced
import com.mowtiie.spinebound.data.readium.ReaderSession
import com.mowtiie.spinebound.data.readium.ReaderSessionStore
import com.mowtiie.spinebound.domain.model.ChapterAnchors
import com.mowtiie.spinebound.domain.model.HighlightStyle
import com.mowtiie.spinebound.domain.model.ReaderFont
import com.mowtiie.spinebound.domain.model.TextAlignment
import com.mowtiie.spinebound.domain.model.anchor
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.readium.r2.navigator.DecorableNavigator
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.HyperlinkNavigator
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.epub.css.ColCount
import org.readium.r2.navigator.epub.css.RsProperties
import org.readium.r2.navigator.html.HtmlDecorationTemplates
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.preferences.Color as PageColor
import org.readium.r2.navigator.preferences.ColumnCount
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.navigator.preferences.ReadingProgression
import org.readium.r2.navigator.preferences.Spread
import org.readium.r2.navigator.preferences.TextAlign
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Layout
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.Url

// Hosts Readium's navigator, which can only be created through a FragmentFactory set on its parent. A
// navigator restored after rotation could come back blank or at the wrong page, so it is discarded and a new
// one is opened at the saved position instead.
@OptIn(ExperimentalReadiumApi::class)
@AndroidEntryPoint
class ReaderHostFragment : Fragment() {
    interface Callbacks {
        // byUser is false for what the navigator reports on its own while laying out.
        fun onPositionChanged(locator: Locator, byUser: Boolean)

        fun onPageTapped(x: Float, y: Float, isRightToLeft: Boolean)

        fun onPageSwiped(up: Boolean)

        // The reader chose "Read from here", or asked for reading aloud from the top of the page.
        fun onReadAloudFrom(locator: Locator)

        fun onPageDragged()

        // The page was touched while it was scrolling by itself.
        fun onAutoScrollTouched()

        // The book's end, or a page that cannot be scrolled.
        fun onAutoScrollEnded()

        // atEnd is true while the last page of the book is showing.
        fun onEndChanged(atEnd: Boolean)

        fun onPageShown(page: ShownPage)

        // False from the moment a navigator is created until its first text is laid out.
        fun onPageDrawnChanged(isDrawn: Boolean)

        // The reader chose Highlight, or Note, on the selected text.
        fun onHighlightRequested(locator: Locator, text: String, withNote: Boolean)

        // The reader tapped a passage that is already marked.
        fun onHighlightTapped(id: Long)

        // A swipe up or down the left edge. change is a share of the page's height, up being more.
        fun onBrightnessDragged(change: Float)

        fun onBrightnessDragEnded()
    }

    @Inject
    lateinit var sessions: ReaderSessionStore

    // Told the current state when set, since the callbacks can arrive after the navigator has started.
    var callbacks: Callbacks? = null
        set(value) {
            field = value
            value?.onPageDrawnChanged(isPageDrawn)
        }
    var isBrightnessSwipeEnabled = false
    var isPageSwipeEnabled = false
    var canReadAloud = false

    val isRightToLeft: Boolean get() = navigator?.overflow?.value?.readingProgression == ReadingProgression.RTL
    private var autoScrollSpeed: Int? = null
    private var autoScrollJob: Job? = null
    private var isSelecting = false
    private var isPageDrawn = false
    private var drawnJob: Job? = null
    private var navigatorTrace: Int? = null
    private var sessionId: String? = null
    private var appearance = ReaderAppearance()

    // The navigator is not created until show() has said how to create it.
    private var isShown = false
    private var positionJob: Job? = null

    private val navigator: EpubNavigatorFragment?
        get() = if (isAdded) childFragmentManager.findFragmentByTag(NAVIGATOR_TAG) as? EpubNavigatorFragment else null

    // The navigator being followed by this view; cleared with the view, which can be recreated on its own.
    private var observed: EpubNavigatorFragment? = null

    // The navigator that has the tap listener, which stays for as long as the navigator does.
    private var listened: EpubNavigatorFragment? = null

    // Set once the reader drags the page, follows a link or asks to move, and cleared for each new view.
    private var hasUserMoved = false
    private var settleJob: Job? = null
    private var screenReaderJob: Job? = null

    // Kept for a navigator created after they were asked for, as after a rotation.
    private var marks = emptyList<Decoration>()
    private var spokenMarks = emptyList<Decoration>()

    // The sentence last gone to, and the place the reader has turned away to while listening.
    private var followed: Locator? = null
    private var followJob: Job? = null
    private var awayAt: Locator? = null
    private var highlightMarks = emptyList<Decoration>()
    private var noteMarks = emptyList<Decoration>()

    // The navigator that has the highlight tap listener.
    private var listenedHighlights: EpubNavigatorFragment? = null
    private var reportJob: Job? = null
    private var jumpJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        // Lets a navigator in the saved state be recreated just long enough to be removed, as it must be
        // before it resumes. attach() then opens a new one.
        childFragmentManager.fragmentFactory = EpubNavigatorFragment.createDummyFactory()
        super.onCreate(savedInstanceState)
        childFragmentManager.findFragmentByTag(NAVIGATOR_TAG)?.let { restored ->
            childFragmentManager.commitNow { remove(restored) }
        }
        // Gone if the process died, taking the open book with it; show() then supplies a new one.
        sessionId = savedInstanceState?.getString(KEY_SESSION)?.takeIf { sessions.get(it) != null }
        awayAt = savedInstanceState?.getString(KEY_AWAY)
            ?.let { runCatching { Locator.fromJSON(JSONObject(it)) }.getOrNull() }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        DragWatchingLayout(
            inflater.context,
            onDrag = {
                hasUserMoved = true
                // The reader has taken over; a repeated jump must not pull the page back.
                jumpJob?.cancel()
                followJob?.cancel()
                callbacks?.onPageDragged()
            },
            isEdgeSwipeEnabled = { isBrightnessSwipeEnabled },
            onEdgeSwipe = { callbacks?.onBrightnessDragged(it) },
            onEdgeSwipeEnded = { callbacks?.onBrightnessDragEnded() },
            isPageSwipeEnabled = { isPageSwipeEnabled && !isSelecting },
            onPageSwipe = { callbacks?.onPageSwiped(it) },
            isAutoScrolling = { autoScrollSpeed != null },
            isScrolled = { appearance.isScrolling },
            onAutoScrollTouch = { callbacks?.onAutoScrollTouched() }
        ).apply {
            addView(FragmentContainerView(inflater.context).apply { id = R.id.reader_navigator_container })
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        attach()
    }

    // Retries an attach that found the fragment state already saved.
    override fun onStart() {
        super.onStart()
        attach()
    }

    override fun onDestroyView() {
        positionJob?.cancel()
        settleJob?.cancel()
        screenReaderJob?.cancel()
        reportJob?.cancel()
        jumpJob?.cancel()
        followJob?.cancel()
        followed = null
        drawnJob?.cancel()
        observed = null
        super.onDestroyView()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SESSION, sessionId)
        outState.putString(KEY_AWAY, awayAt?.toJSON()?.toString())
    }

    fun show(id: String, wanted: ReaderAppearance) {
        val previous = appearance
        // The column defaults are fixed when a navigator is created, so a new window shape needs a new one.
        val isStale = id != sessionId || (isShown && wanted.isWideLandscape != previous.isWideLandscape)
        val hasChanged = isShown && wanted != previous
        appearance = wanted
        isShown = true
        sessionId = id
        if (isStale && !childFragmentManager.isStateSaved) {
            navigator?.let { stale -> childFragmentManager.commitNow { remove(stale) } }
        }
        attach()
        if (hasChanged && !isStale) restyle(id)
    }

    // Scrolls the page by itself at so many dp a second; null stops it.
    fun setAutoScroll(dpPerSecond: Int?) {
        if (dpPerSecond == autoScrollSpeed) return
        val wasScrolling = autoScrollSpeed != null
        autoScrollSpeed = dpPerSecond
        // A new speed is picked up by the loop that is running.
        if (wasScrolling && dpPerSecond != null) return
        if (dpPerSecond != null) {
            runAutoScroll()
            return
        }
        autoScrollJob?.cancel()
        val current = navigator ?: return
        viewLifecycleOwner.lifecycleScope.launch { evaluate(current, AutoScroll.STOP_SCRIPT) }
    }

    // Also for a new view, as after a rotation, which can come after the speed was asked for.
    private fun runAutoScroll() {
        autoScrollJob?.cancel()
        if (autoScrollSpeed == null || navigator == null) return
        autoScrollJob = viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) { autoScroll() }
        }
    }

    private suspend fun autoScroll() {
        // A reflow still being put right goes first, or the place it is after would be lost.
        settleJob?.join()
        while (true) {
            val current = navigator ?: return
            val speed = autoScrollSpeed ?: return
            val session = sessionId?.let { sessions.get(it) } ?: return
            if (isVerticalText(current)) break
            hasUserMoved = true
            val state = AutoScroll.parse(evaluate(current, AutoScroll.script(speed)))
            if (state?.isAtEnd == true) {
                if (isInLastFile(session, current.currentLocator.value)) break
                // Time to read what the end left on screen, and then the top of the next file.
                delay(readingMillis(state.viewportHeight, END_SHARE))
                current.goForward(false)
                delay(readingMillis(state.viewportHeight, START_SHARE))
            } else {
                delay(AUTO_SCROLL_POLL_MILLIS)
            }
        }
        callbacks?.onAutoScrollEnded()
    }

    // How long that share of the screen takes to pass at this speed.
    private fun readingMillis(viewportHeight: Int, share: Float): Long =
        (viewportHeight * share * 1000 / (autoScrollSpeed ?: 1)).toLong().coerceAtMost(MAX_HOLD_MILLIS)

    // New preferences reflow the book. The movement that follows is not the reader's, so it is not saved, and
    // the page is checked against the place they were at.
    private fun restyle(id: String) {
        val current = navigator ?: return
        hasUserMoved = false
        current.submitPreferences(preferences())
        (awayAt ?: sessions.get(id)?.position)?.let { settle(current, it) }
        followScreenReader()
    }

    // A screen reader scrolls the page with no drag to notice, so once the page has come to rest every move
    // is taken to be the reader's. Until then a move is only the book laying itself out.
    private fun followScreenReader() {
        screenReaderJob?.cancel()
        if (!appearance.isScreenReaderOn) return
        screenReaderJob = viewLifecycleOwner.lifecycleScope.launch {
            settleJob?.join()
            delay(SCREEN_READER_REST_MILLIS)
            hasUserMoved = true
        }
    }

    // Readium keeps the neighbouring files loaded, and moves one again as it comes on screen, so a jump into one
    // lands in the wrong place. Asking again once it is showing puts it right. The position is then reported,
    // since a jump to something already on screen moves nothing and would leave an estimate saved.
    private fun repeatJump(current: EpubNavigatorFragment, target: Locator) {
        jumpJob?.cancel()
        jumpJob = viewLifecycleOwner.lifecycleScope.launch {
            repeat(JUMP_REPEATS) {
                delay(JUMP_INTERVAL_MILLIS)
                current.go(target, false)
            }
            delay(JUMP_INTERVAL_MILLIS)
            callbacks?.onPositionChanged(current.currentLocator.value, true)
        }
    }

    // Marks a found match on the page, or clears the mark when there is none.
    fun highlight(locator: Locator?, tint: Int) {
        marks = listOfNotNull(locator?.let { Decoration(SEARCH_GROUP, it, Decoration.Style.Highlight(tint)) })
        navigator?.let { applyMarks(it) }
    }

    private fun applyMarks(current: EpubNavigatorFragment) {
        val wanted = marks
        lifecycleScope.launch { current.applyDecorations(wanted, SEARCH_GROUP) }
    }

    // Draws the book's highlights, replacing those drawn before.
    fun setHighlights(highlights: List<HighlightMark>) {
        highlightMarks = highlights.map {
            val style = when (it.style) {
                HighlightStyle.HIGHLIGHT -> Decoration.Style.Highlight(it.tint)
                HighlightStyle.UNDERLINE -> Decoration.Style.Underline(it.tint)
                HighlightStyle.STRIKETHROUGH -> StrikethroughStyle(it.tint)
                HighlightStyle.SQUIGGLY -> SquigglyStyle(it.tint)
            }
            Decoration(it.id.toString(), it.locator, style)
        }
        noteMarks = highlights.mapNotNull { mark ->
            mark.noteTint?.let { Decoration(mark.id.toString(), mark.locator, NoteMarkStyle(it)) }
        }
        navigator?.let { applyHighlights(it) }
    }

    private fun applyHighlights(current: EpubNavigatorFragment) {
        val wanted = highlightMarks
        val noted = noteMarks
        lifecycleScope.launch {
            current.applyDecorations(wanted, HIGHLIGHT_GROUP)
            current.applyDecorations(noted, NOTE_GROUP)
        }
    }

    // Readium finds a note mark's page by dividing by the page width rounded to a whole number. Drawn before the
    // page has scrolled into place, as when a book opens, the error adds up over the pages before it and the mark
    // lands on the words. Drawn again on a page at rest, only the distance within that page is divided.
    private fun redrawNoteMarks(current: EpubNavigatorFragment) {
        val noted = noteMarks
        if (noted.isEmpty()) return
        lifecycleScope.launch {
            // Readium redraws only what has changed, so they are taken off first.
            current.applyDecorations(emptyList(), NOTE_GROUP)
            current.applyDecorations(noted, NOTE_GROUP)
        }
    }

    fun execute(command: ReaderCommand): Boolean {
        val current = navigator ?: return false
        if (command is ReaderCommand.ReadAloud) {
            readFromTop(current)
            return true
        }
        hasUserMoved = true
        jumpJob?.cancel()
        followJob?.cancel()
        if (awayAt != null && command is ReaderCommand.GoTo) awayAt = command.locator
        when (command) {
            is ReaderCommand.GoTo -> if (command.toContainingPage) {
                // Checked like a restored position. Its saved place is already set, so nothing is lost by not
                // counting this as the reader moving.
                hasUserMoved = false
                current.go(command.locator, false)
                settle(current, command.locator)
                followScreenReader()
            } else {
                current.go(command.locator, false)
                repeatJump(current, command.locator)
            }

            is ReaderCommand.NextPage -> current.goForward(true)

            is ReaderCommand.PreviousPage -> current.goBackward(true)

            is ReaderCommand.ReadAloud -> Unit
        }
        return true
    }

    // The first element on screen may have begun a page earlier, so the words at the top go with it.
    private fun readFromTop(current: EpubNavigatorFragment) {
        viewLifecycleOwner.lifecycleScope.launch {
            val request = viewLifecycleOwner.lifecycleScope.async { current.firstVisibleElementLocator() }
            val element = withTimeoutOrNull(SETTLE_INTERVAL_MILLIS) { request.await() }
            val words = parseSnippet(evaluate(current, SNIPPET_SCRIPT))
                ?: parseSnippet(evaluate(current, TEXT_AHEAD_SCRIPT))
            val here = current.currentLocator.value
            // With how far down the file the page is, to choose between places holding the same words.
            val from = element?.let {
                it.copy(locations = it.locations.copy(progression = here.locations.progression))
                    .copy(text = Locator.Text(highlight = words))
            } ?: here
            callbacks?.onReadAloudFrom(from)
        }
    }

    // Marks the sentence being spoken, and brings its page into view while following it. That movement is not
    // the reader's, so it does not count as their place or stop the following. A new look of the page moves
    // nothing: the saved place, which is the sentence, is settled to by itself.
    fun speak(sentence: Locator?, tint: Int, isFollowing: Boolean) {
        spokenMarks = listOfNotNull(
            sentence?.let { Decoration(SPOKEN_GROUP, it, Decoration.Style.Highlight(tint)) }
        )
        val current = navigator ?: return
        applySpokenMarks(current)
        if (sentence == null || isFollowing) {
            awayAt = null
        } else if (awayAt == null) {
            awayAt = current.currentLocator.value
        }
        if (sentence == null || !isFollowing) {
            followed = null
            followJob?.cancel()
            return
        }
        // Not from under a selection being made.
        if (sentence == followed || isSelecting) return
        followed = sentence
        follow(current, sentence)
    }

    private fun follow(current: EpubNavigatorFragment, sentence: Locator) {
        followJob?.cancel()
        jumpJob?.cancel()
        followJob = viewLifecycleOwner.lifecycleScope.launch {
            // A new or reflowed page is put right first.
            settleJob?.join()
            hasUserMoved = false
            val isAnotherFile = current.currentLocator.value.href != sentence.href
            current.go(sentence, false)
            // As in repeatJump, a jump into a neighbouring file can miss the first time.
            if (isAnotherFile) {
                repeat(JUMP_REPEATS) {
                    delay(JUMP_INTERVAL_MILLIS)
                    current.go(sentence, false)
                }
            }
        }
    }

    private fun applySpokenMarks(current: EpubNavigatorFragment) {
        val wanted = spokenMarks
        lifecycleScope.launch { current.applyDecorations(wanted, SPOKEN_GROUP) }
    }

    // Safe to call repeatedly: creates the navigator once the view exists, then listens to it once.
    private fun attach() {
        val id = sessionId ?: return
        if (!isShown || view == null || childFragmentManager.isStateSaved) return
        val session = sessions.get(id) ?: return
        if (navigator == null) {
            // Until the navigator reports where it is.
            navigatorTrace = Traces.begin(Traces.NAVIGATOR)
            childFragmentManager.fragmentFactory = factory(session)
            childFragmentManager.commitNow {
                add(R.id.reader_navigator_container, EpubNavigatorFragment::class.java, Bundle(), NAVIGATOR_TAG)
            }
        }
        val current = navigator ?: return
        if (current === observed) return
        observed = current
        watchFirstPage(current)
        applyMarks(current)
        applySpokenMarks(current)
        applyHighlights(current)
        if (current !== listenedHighlights) {
            listenedHighlights = current
            // The passage and its note's icon open the same sheet.
            val openSheet = object : DecorableNavigator.Listener {
                override fun onDecorationActivated(event: DecorableNavigator.OnActivatedEvent): Boolean {
                    val id = event.decoration.id.toLongOrNull() ?: return false
                    callbacks?.onHighlightTapped(id)
                    return true
                }
            }
            current.addDecorationListener(HIGHLIGHT_GROUP, openSheet)
            current.addDecorationListener(NOTE_GROUP, openSheet)
        }
        hasUserMoved = false
        if (current !== listened) {
            listened = current
            current.addInputListener(object : InputListener {
                override fun onTap(event: TapEvent): Boolean {
                    val width = current.publicationView.width
                    val height = current.publicationView.height
                    if (width <= 0 || height <= 0) return false
                    val isRightToLeft = current.overflow.value.readingProgression == ReadingProgression.RTL
                    callbacks?.onPageTapped(event.point.x / width, event.point.y / height, isRightToLeft)
                    return true
                }
            })
        }
        // For every new view, not only a new navigator: rotating recreates the view a second time.
        (awayAt ?: session.position)?.let { settle(current, it) }
        followScreenReader()
        runAutoScroll()
        positionJob?.cancel()
        positionJob = viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                current.currentLocator.collect { locator ->
                    navigatorTrace?.let { Traces.end(Traces.NAVIGATOR, it) }
                    navigatorTrace = null
                    if (awayAt != null && hasUserMoved) awayAt = locator
                    callbacks?.onPositionChanged(locator, hasUserMoved)
                    report(current)
                    // Fixed-layout books report no pagination; each of their files is one page.
                    val session = sessions.get(id) ?: return@collect
                    if (!hasUserMoved) return@collect
                    if (session.publication.metadata.layout == Layout.FIXED) {
                        val index = session.publication.readingOrder.indexOfFirst { it.url() == locator.href }
                        val count = session.publication.readingOrder.size
                        callbacks?.onEndChanged(isLastFixedPage(index, count, appearance.hasTwoPages))
                    } else if (appearance.isScrolling && !isVerticalText(current)) {
                        val atEnd = isInLastFile(session, locator) &&
                            (measure(current) as? ScrollMetrics)?.isAtEnd == true
                        callbacks?.onEndChanged(atEnd)
                    }
                }
            }
        }
    }

    // One request at a time: a page busy laying out answers only when it is done, and asking again meanwhile
    // would only queue more.
    private fun watchFirstPage(current: EpubNavigatorFragment) {
        drawnJob?.cancel()
        // Fixed-layout pages are pictures; there is no layout to wait for.
        if (sessionId?.let { sessions.get(it) }?.publication?.metadata?.layout == Layout.FIXED) {
            setPageDrawn(true)
            return
        }
        setPageDrawn(false)
        val drawing = Traces.begin(Traces.FIRST_PAGE)
        drawnJob = viewLifecycleOwner.lifecycleScope.launch {
            // Gives up so a page that can never answer does not keep the indicator on for ever.
            withTimeoutOrNull(DRAWN_GIVE_UP_MILLIS) {
                while (true) {
                    val request = viewLifecycleOwner.lifecycleScope.async { askIfDrawn(current) }
                    if (PageDrawn.isDrawn(request.await())) break
                    delay(DRAWN_POLL_MILLIS)
                }
            }
            Traces.end(Traces.FIRST_PAGE, drawing)
            setPageDrawn(true)
        }
    }

    // Just after the navigator is created, which is when this first asks, it can still be setting itself up and
    // throw. That only means it is not drawn yet.
    private suspend fun askIfDrawn(current: EpubNavigatorFragment): String? = try {
        current.evaluateJavascript(PageDrawn.SCRIPT)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun setPageDrawn(isDrawn: Boolean) {
        isPageDrawn = isDrawn
        callbacks?.onPageDrawnChanged(isDrawn)
    }

    // Readium works out the starting page once, and if the columns are not laid out yet, as often just after a
    // rotation, it lands pages away. This checks what is really shown and asks again until it matches.
    private fun settle(created: EpubNavigatorFragment, target: Locator) {
        val progression = target.locations.progression ?: return
        // Right-to-left layouts measure differently; they keep Readium's own result.
        if (created.overflow.value.readingProgression == ReadingProgression.RTL || isVerticalText(created)) return
        settleJob?.cancel()
        settleJob = viewLifecycleOwner.lifecycleScope.launch {
            traced(Traces.SETTLE) {
                var matches = 0
                repeat(SETTLE_CHECKS) {
                    delay(SETTLE_INTERVAL_MILLIS)
                    if (hasUserMoved) return@launch
                    if (matches >= SETTLE_MATCHES) {
                        // A reflow can leave the position as it was, so nothing else would report the new page.
                        report(created)
                        return@launch
                    }
                    // Until a jump to another file arrives, the measurements are of the file being left.
                    if (created.currentLocator.value.href != target.href) return@repeat
                    val metrics = measure(created) ?: return@repeat
                    if (metrics.shows(progression)) {
                        matches++
                    } else {
                        // The reader may have turned the page while the answer was on its way.
                        if (hasUserMoved) return@launch
                        matches = 0
                        val wanted = target.locations.copy(progression = metrics.request(progression))
                        created.go(target.copy(locations = wanted), false)
                    }
                }
            }
        }
    }

    // Says what is on screen, for the bookmark button. It waits for a page turn to finish moving.
    private fun report(current: EpubNavigatorFragment) {
        reportJob?.cancel()
        reportJob = viewLifecycleOwner.lifecycleScope.launch {
            delay(REPORT_DELAY_MILLIS)
            redrawNoteMarks(current)
            val id = sessionId ?: return@launch
            val session = sessions.get(id) ?: return@launch
            val href = current.currentLocator.value.href
            val isFixed = session.publication.metadata.layout == Layout.FIXED
            val isMeasurable = !isFixed && !isVerticalText(current) &&
                current.overflow.value.readingProgression != ReadingProgression.RTL
            val metrics = if (isMeasurable) measure(current) else null
            val snippet = if (isFixed) null else parseSnippet(evaluate(current, SNIPPET_SCRIPT)) ?: firstText(current)
            val facing = if (isFixed && appearance.hasTwoPages) facingPage(current, session, href) else null
            val anchors = if (isFixed) null else chapterAnchors(current, session, href)
            callbacks?.onPageShown(ShownPage(href, metrics, snippet, facing, anchors))
        }
    }

    private suspend fun chapterAnchors(
        current: EpubNavigatorFragment,
        session: ReaderSession,
        href: Url
    ): ChapterAnchors? {
        val ids = session.facts?.contents.orEmpty()
            .filter { it.locator.href.removeFragment() == href.removeFragment() }
            .mapNotNull { it.anchor }
        if (ids.isEmpty()) return null
        val backwards = current.overflow.value.readingProgression == ReadingProgression.RTL || isVerticalText(current)
        return parseChapterAnchors(evaluate(current, chapterAnchorScript(ids, backwards)))
    }

    private fun facingPage(current: EpubNavigatorFragment, session: ReaderSession, href: Url): Url? {
        val files = session.publication.readingOrder.map { it.url() }
        val isRightToLeft = current.overflow.value.readingProgression == ReadingProgression.RTL
        return facingFixedPage(files.indexOf(href), files.size, isRightToLeft)?.let { files[it] }
    }

    // Readium's own answer starts at the beginning of the paragraph, which may be pages back.
    private suspend fun firstText(current: EpubNavigatorFragment): String? {
        val request = viewLifecycleOwner.lifecycleScope.async { current.firstVisibleElementLocator() }
        return withTimeoutOrNull(SETTLE_INTERVAL_MILLIS) { request.await() }?.text?.highlight?.let(::tidySnippet)
    }

    // Vertical text scrolls sideways, which the vertical measurements here would read as already at the end.
    private fun isVerticalText(current: EpubNavigatorFragment): Boolean = current.settings.value.verticalText

    private suspend fun measure(current: EpubNavigatorFragment): ViewMetrics? {
        val isScrolling = appearance.isScrolling
        val script = if (isScrolling) ScrollMetrics.SCRIPT else PageMetrics.SCRIPT
        val answer = evaluate(current, script)
        return if (isScrolling) ScrollMetrics.parse(answer) else PageMetrics.parse(answer)
    }

    // The call waits for the current page, cannot be cancelled and may never return, so it runs apart and
    // only its result is waited for.
    private suspend fun evaluate(current: EpubNavigatorFragment, script: String): String? {
        val request = viewLifecycleOwner.lifecycleScope.async { current.evaluateJavascript(script) }
        return withTimeoutOrNull(SETTLE_INTERVAL_MILLIS) { request.await() }
    }

    private fun isInLastFile(session: ReaderSession, locator: Locator): Boolean =
        locator.href == session.publication.readingOrder.lastOrNull()?.url()

    private fun preferences() = EpubPreferences(
        theme = when (appearance.theme) {
            PageTheme.DAY -> Theme.LIGHT
            PageTheme.SEPIA -> Theme.SEPIA
            PageTheme.NIGHT -> Theme.DARK
        },
        textColor = appearance.textColor.takeIf { appearance.isCustomColors }?.let(::PageColor),
        backgroundColor = appearance.pageColor.takeIf { appearance.isCustomColors }?.let(::PageColor),
        fontSize = appearance.fontSize.toDouble(),
        fontFamily = when (appearance.font) {
            ReaderFont.PUBLISHER_DEFAULT -> null
            ReaderFont.SERIF -> FontFamily.SERIF
            ReaderFont.SANS_SERIF -> FontFamily.SANS_SERIF
        },
        fontWeight = appearance.fontWeight?.toDouble(),
        lineHeight = appearance.lineHeight?.toDouble(),
        letterSpacing = appearance.letterSpacing?.toDouble(),
        paragraphSpacing = appearance.paragraphSpacing?.toDouble(),
        paragraphIndent = appearance.paragraphIndent?.toDouble(),
        hyphens = appearance.hyphens,
        textAlign = when (appearance.alignment) {
            TextAlignment.START -> TextAlign.START
            TextAlignment.JUSTIFIED -> TextAlign.JUSTIFY
            null -> null
        },
        pageMargins = appearance.pageMargins.toDouble(),
        scroll = appearance.isScrolling,
        publisherStyles = appearance.publisherStyles,
        // Reflowable books use columns for two pages; fixed-layout ones use a spread.
        columnCount = if (appearance.hasTwoPages) ColumnCount.TWO else ColumnCount.ONE,
        spread = if (appearance.hasTwoPages) Spread.ALWAYS else Spread.NEVER
    )

    private fun factory(session: ReaderSession) = EpubNavigatorFactory(session.publication).createFragmentFactory(
        // Not the sentence being spoken, if the reader is looking elsewhere.
        initialLocator = awayAt ?: session.position,
        initialPreferences = preferences(),
        listener = object : EpubNavigatorFragment.Listener {
            override fun shouldFollowInternalLink(link: Link, context: HyperlinkNavigator.LinkContext?): Boolean {
                hasUserMoved = true
                return true
            }

            override fun onExternalLinkActivated(url: AbsoluteUrl) {
                // No app able to open the link is not worth a crash.
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url.toString()))) }
            }
        },
        paginationListener = object : EpubNavigatorFragment.PaginationListener {
            override fun onPageChanged(pageIndex: Int, totalPages: Int, locator: Locator) {
                // While a chapter is laying out it can look one page long, so only a reader who moved counts.
                // A scrolled chapter always reports a single page; its end is measured instead.
                if (!hasUserMoved || appearance.isScrolling) return
                callbacks?.onEndChanged(isInLastFile(session, locator) && pageIndex >= totalPages - 1)
            }
        },
        // The reader does its own padding, so the text does not move when the system bars come and go.
        configuration = EpubNavigatorFragment.Configuration {
            shouldApplyInsetsPadding = false
            decorationTemplates = HtmlDecorationTemplates.defaultTemplates().apply {
                set(Decoration.Style.Underline::class, underlineTemplate())
                set(StrikethroughStyle::class, strikethroughTemplate())
                set(SquigglyStyle::class, squigglyTemplate())
                set(NoteMarkStyle::class, noteMarkTemplate())
            }
            selectionActionModeCallback = SelectionMenu()
            if (appearance.isWideLandscape) readiumCssRsProperties = TWO_COLUMNS
        }
    )

    // What the menu over selected text offers: marking the words, marking them with a note, and copying them.
    private inner class SelectionMenu : ActionMode.Callback {
        override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
            isSelecting = true
            menu.add(Menu.NONE, ITEM_HIGHLIGHT, 0, R.string.reader_highlight)
            menu.add(Menu.NONE, ITEM_NOTE, 1, R.string.reader_highlight_note)
            menu.add(Menu.NONE, ITEM_COPY, 2, R.string.reader_highlight_copy)
            if (canReadAloud) menu.add(Menu.NONE, ITEM_READ, 3, R.string.read_from_here)
            return true
        }

        override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean = false

        override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
            val current = navigator ?: return false
            lifecycleScope.launch {
                val selection = current.currentSelection() ?: return@launch.also { mode.finish() }
                val text = selection.locator.text.highlight.orEmpty()
                if (item.itemId == ITEM_COPY) {
                    copyToClipboard(text)
                } else {
                    // Asked while the text is still selected.
                    val place = selection.locator.within(parseSelector(evaluate(current, SELECTION_SELECTOR_SCRIPT)))
                    if (item.itemId == ITEM_READ) {
                        callbacks?.onReadAloudFrom(place)
                    } else {
                        callbacks?.onHighlightRequested(place, text, withNote = item.itemId == ITEM_NOTE)
                    }
                }
                current.clearSelection()
                // Closed once the selection has been read, which closing it first can clear.
                mode.finish()
            }
            return true
        }

        override fun onDestroyActionMode(mode: ActionMode) {
            isSelecting = false
        }
    }

    private fun copyToClipboard(text: String) {
        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(null, text))
    }

    private companion object {
        const val ITEM_HIGHLIGHT = 1
        const val ITEM_NOTE = 2
        const val ITEM_COPY = 3
        const val ITEM_READ = 4
        const val SPOKEN_GROUP = "spoken"
        const val HIGHLIGHT_GROUP = "highlights"
        const val NOTE_GROUP = "highlight-notes"
        const val SETTLE_INTERVAL_MILLIS = 250L
        const val SETTLE_CHECKS = 24
        const val DRAWN_GIVE_UP_MILLIS = 120_000L
        const val DRAWN_POLL_MILLIS = 50L
        const val REPORT_DELAY_MILLIS = 200L
        const val JUMP_INTERVAL_MILLIS = 500L
        const val JUMP_REPEATS = 2
        const val SETTLE_MATCHES = 4
        const val SCREEN_READER_REST_MILLIS = 1_500L
        const val KEY_SESSION = "reader_session"
        const val KEY_AWAY = "reader_away_at"
        const val NAVIGATOR_TAG = "epub_navigator"
        const val AUTO_SCROLL_POLL_MILLIS = 500L
        const val END_SHARE = 0.6f
        const val START_SHARE = 0.3f
        const val MAX_HOLD_MILLIS = 30_000L
        const val SEARCH_GROUP = "search"

        // Readium's stylesheet honors a requested column count only from 960dp, or at 576 to 752dp in
        // landscape, which leaves out many phones. These defaults apply at any width.
        val TWO_COLUMNS = RsProperties(colCount = ColCount.TWO, overrides = mapOf("--RS__colWidth" to "auto"))
    }
}

// A passage to draw in a color.
class HighlightMark(
    val id: Long,
    val locator: Locator,
    @ColorInt val tint: Int,
    val style: HighlightStyle,
    @ColorInt val noteTint: Int?
)

// Notices a drag on the page without taking it away from the navigator. A tap alone moves nothing; the taps
// that turn pages arrive as commands. The one drag it does take is up or down the left edge, when asked to.
private class DragWatchingLayout(
    context: Context,
    private val onDrag: () -> Unit,
    private val isEdgeSwipeEnabled: () -> Boolean,
    private val onEdgeSwipe: (Float) -> Unit,
    private val onEdgeSwipeEnded: () -> Unit,
    private val isPageSwipeEnabled: () -> Boolean,
    private val onPageSwipe: (up: Boolean) -> Unit,
    private val isAutoScrolling: () -> Boolean,
    private val onAutoScrollTouch: () -> Unit,
    private val isScrolled: () -> Boolean
) : FrameLayout(context) {
    private var isStoppingTouch = false

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val edge = EDGE_DP * resources.displayMetrics.density
    private var downX = 0f
    private var downY = 0f
    private var lastY = 0f
    private var mayBeEdgeSwipe = false
    private var isEdgeSwipe = false
    private var mayBePageSwipe = false
    private val swipeDistance = SWIPE_DP * resources.displayMetrics.density

    // Scrolled pages also move under a mouse wheel and by the keyboard, with no drag to notice.
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_SCROLL && isScrolled()) onDrag()
        return super.dispatchGenericMotionEvent(event)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode in SCROLL_KEYS && isScrolled()) onDrag()
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        // A touch on a page that is scrolling itself only stops it, and is not also a tap or a drag.
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            isStoppingTouch = isAutoScrolling()
            if (isStoppingTouch) onAutoScrollTouch()
        }
        if (isStoppingTouch) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                mayBeEdgeSwipe = isEdgeSwipeEnabled() && event.x < edge
                // Not from the very top or bottom, where the system's own swipes start.
                mayBePageSwipe = isPageSwipeEnabled() && event.y > edge && event.y < height - edge
            }

            MotionEvent.ACTION_POINTER_DOWN -> mayBePageSwipe = false

            MotionEvent.ACTION_MOVE -> {
                if (isEdgeSwipe) {
                    onEdgeSwipe((lastY - event.y) / height)
                    lastY = event.y
                    return true
                }
                val across = abs(event.x - downX)
                val along = abs(event.y - downY)
                if (mayBeEdgeSwipe && along > slop && along > across) {
                    isEdgeSwipe = true
                    lastY = event.y
                    cancelChildren(event)
                    return true
                }
                if (across > slop || along > slop) {
                    mayBeEdgeSwipe = false
                    onDrag()
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (isEdgeSwipe) {
                    isEdgeSwipe = false
                    onEdgeSwipeEnded()
                    return true
                }
                if (event.actionMasked == MotionEvent.ACTION_UP) detectPageSwipe(event)
            }
        }
        return if (isEdgeSwipe) true else super.dispatchTouchEvent(event)
    }

    // A quick, mostly vertical stroke. A slower one may be a long press that went on to drag a selection.
    private fun detectPageSwipe(event: MotionEvent) {
        if (!mayBePageSwipe || !isPageSwipeEnabled()) return
        if (event.eventTime - event.downTime >= ViewConfiguration.getLongPressTimeout()) return
        val along = event.y - downY
        if (abs(along) > swipeDistance && abs(along) > 2 * abs(event.x - downX)) onPageSwipe(along < 0)
    }

    // The navigator saw the finger go down, and must not take it for a tap or a long press.
    private fun cancelChildren(event: MotionEvent) {
        val cancel = MotionEvent.obtain(event)
        cancel.action = MotionEvent.ACTION_CANCEL
        super.dispatchTouchEvent(cancel)
        cancel.recycle()
    }

    private companion object {
        val SCROLL_KEYS = setOf(
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_PAGE_UP,
            KeyEvent.KEYCODE_PAGE_DOWN,
            KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_MOVE_HOME,
            KeyEvent.KEYCODE_MOVE_END
        )
        const val EDGE_DP = 32
        const val SWIPE_DP = 64
    }
}
