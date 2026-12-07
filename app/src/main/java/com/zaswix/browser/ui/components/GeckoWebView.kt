package com.zaswix.browser.ui.components

import android.content.Context
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import kotlinx.coroutines.delay
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView

private class GeckoSwipeRefreshLayout(context: Context) : SwipeRefreshLayout(context) {
    var canPullToRefresh: () -> Boolean = { false }

    // Only allow SwipeRefresh to intercept downward drags when GeckoView is actually at scrollY == 0
    // and not in blank/fullscreen/reading-mode states so normal page scrolling never hangs.
    override fun canChildScrollUp(): Boolean = !canPullToRefresh()
}

@Composable
fun GeckoWebView(
    session: GeckoSession?,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    canPullToRefresh: () -> Boolean = { false },
    onRefresh: () -> Unit = {},
) {
    val context = LocalContext.current
    var pullRefreshActive by remember { mutableStateOf(false) }
    val latestCanPull by rememberUpdatedState(canPullToRefresh)
    val latestOnRefresh by rememberUpdatedState(onRefresh)

    val geckoView = remember(context) {
        GeckoView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            isFocusable = true
            isFocusableInTouchMode = true
            coverUntilFirstPaint(0xFF0E0E10.toInt())
        }
    }

    val refreshLayout = remember(context, geckoView) {
        GeckoSwipeRefreshLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setColorSchemeColors(0xFFE4E4E7.toInt())
            setProgressBackgroundColorSchemeColor(0xFF1F1F24.toInt())
            this.canPullToRefresh = { latestCanPull() }
            setOnRefreshListener {
                if (latestCanPull()) {
                    pullRefreshActive = true
                    latestOnRefresh()
                } else {
                    isRefreshing = false
                }
            }
            addView(geckoView)
        }
    }

    // Never leave SwipeRefresh spinner stuck indefinitely if a site stalls or aborts mid-load.
    LaunchedEffect(pullRefreshActive, isLoading) {
        if (pullRefreshActive) {
            if (!isLoading) {
                delay(400L)
                if (!isLoading) {
                    pullRefreshActive = false
                    refreshLayout.isRefreshing = false
                }
            } else {
                delay(6_000L)
                pullRefreshActive = false
                refreshLayout.isRefreshing = false
            }
        }
    }

    // If GeckoView receives a newly created onNewSession before Gecko finishes calling session.open(),
    // wait until session.isOpen becomes true and bind it cleanly without leaving GeckoView detached.
    LaunchedEffect(session) {
        if (session != null) {
            var attempts = 0
            while (!session.isOpen && attempts < 100) {
                delay(25L)
                attempts++
            }
            if (session.isOpen && geckoView.session !== session) {
                if (geckoView.session != null) {
                    runCatching { geckoView.releaseSession() }
                }
                runCatching { geckoView.setSession(session) }
            }
        }
    }

    DisposableEffect(geckoView) {
        onDispose {
            if (geckoView.session != null) {
                runCatching { geckoView.releaseSession() }
            }
        }
    }

    AndroidView(
        factory = { refreshLayout },
        update = { container ->
            container.canPullToRefresh = { latestCanPull() }
            container.isEnabled = !isLoading && latestCanPull()
            if (!isLoading && pullRefreshActive) {
                pullRefreshActive = false
            }
            container.isRefreshing = pullRefreshActive && isLoading

            if (geckoView.session !== session) {
                pullRefreshActive = false
                container.isRefreshing = false
                if (session == null) {
                    if (geckoView.session != null) {
                        runCatching { geckoView.releaseSession() }
                    }
                } else if (session.isOpen) {
                    if (geckoView.session != null) {
                        runCatching { geckoView.releaseSession() }
                    }
                    runCatching { geckoView.setSession(session) }
                }
            }
        },
        modifier = modifier.testTag("gecko_web_view"),
    )
}
