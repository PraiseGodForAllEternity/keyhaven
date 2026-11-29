// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.gifs

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.LruCache
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer

/**
 * Keyhaven GIF picker. Opened from the GIF toolbar key, shown over the bottom of the screen.
 * Tapping a GIF sends it into the app you were typing in (via [GifSender]); long-press saves it.
 * All network access happens in the separate GIF add-on app.
 */
class GifPickerActivity : ComponentActivity() {

    private sealed interface Tab {
        data object Recent : Tab
        data object Favorites : Tab
        data object Trending : Tab
        data class Category(val name: String, val query: String) : Tab
        data class Search(val query: String) : Tab
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Theme { Picker() } }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun Picker() {
        val ctx = LocalContext.current
        val scope = rememberCoroutineScope()
        var status by remember { mutableStateOf<GifAddonClient.Status?>(null) }
        var tab by remember { mutableStateOf<Tab?>(null) }
        var categories by remember { mutableStateOf<List<GifAddonClient.Category>>(emptyList()) }
        var gifs by remember { mutableStateOf<List<GifAddonClient.Gif>>(emptyList()) }
        var page by remember { mutableIntStateOf(1) }
        var hasNext by remember { mutableStateOf(false) }
        var loading by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        var searchText by remember { mutableStateOf("") }
        var sending by remember { mutableStateOf(false) }
        var favorites by remember { mutableStateOf(GifStore.favorites(ctx).toSet()) }

        fun load(newTab: Tab, nextPage: Boolean) {
            if (loading) return
            loading = true
            val p = if (nextPage) page + 1 else 1
            if (!nextPage) { gifs = emptyList(); error = null }
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    when (newTab) {
                        Tab.Recent -> GifAddonClient.items(ctx, GifStore.recent(ctx))
                        Tab.Favorites -> GifAddonClient.items(ctx, GifStore.favorites(ctx))
                        Tab.Trending -> GifAddonClient.trending(ctx, p)
                        is Tab.Category -> GifAddonClient.search(ctx, newTab.query, p)
                        is Tab.Search -> GifAddonClient.search(ctx, newTab.query, p)
                    }
                }
                if (tab == newTab) {
                    gifs = if (nextPage) gifs + result.gifs.filter { g -> gifs.none { it.slug == g.slug } } else result.gifs
                    page = p
                    hasNext = result.hasNext
                    error = result.error
                }
                loading = false
            }
        }

        fun select(newTab: Tab) {
            tab = newTab
            loading = false
            load(newTab, false)
        }

        fun send(gif: GifAddonClient.Gif) {
            if (sending) return
            sending = true
            val query = (tab as? Tab.Search)?.query ?: (tab as? Tab.Category)?.query
            scope.launch {
                val file = withContext(Dispatchers.IO) {
                    runCatching { GifAddonClient.fetchForSending(ctx, gif) }.getOrNull()
                }
                if (file == null) {
                    sending = false
                    Toast.makeText(ctx, ctx.getString(R.string.gif_error, "download failed"), Toast.LENGTH_SHORT).show()
                    return@launch
                }
                GifStore.addRecent(ctx, gif.slug)
                // report the share in the background; the add-on sends only the GIF id and search words
                val appContext = ctx.applicationContext
                Thread { GifAddonClient.registerShare(appContext, gif, query) }.start()
                sendBroadcast(GifSender.resultIntent(ctx, file, gif.url))
                finish()
            }
        }

        LaunchedEffect(Unit) {
            val s = withContext(Dispatchers.IO) { GifAddonClient.status(ctx) }
            status = s
            if (s == GifAddonClient.Status.READY) {
                select(if (GifStore.recent(ctx).isNotEmpty()) Tab.Recent else Tab.Trending)
                categories = withContext(Dispatchers.IO) { GifAddonClient.categories(ctx) }
            }
        }

        // search a moment after typing stops, so every key press doesn't cost an API request
        LaunchedEffect(searchText) {
            val q = searchText.trim()
            if (q.isEmpty()) return@LaunchedEffect
            delay(700)
            if ((tab as? Tab.Search)?.query != q) select(Tab.Search(q))
        }

        val panelHeight = (LocalConfiguration.current.screenHeightDp * 0.55f).dp
        Box(Modifier.fillMaxSize().background(Color(0x66000000)).clickable { finish() }) {
            Surface(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(panelHeight)
                    .imePadding().navigationBarsPadding()
                    .clickable(enabled = false) {},
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            ) {
                Column(Modifier.fillMaxSize()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                        IconButton(onClick = { finish() }) {
                            Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.spoken_description_action_previous))
                        }
                        OutlinedTextField(
                            value = searchText,
                            onValueChange = { searchText = it },
                            placeholder = { Text(stringResource(R.string.gif_search_placeholder)) }, // required by KLIPY
                            singleLine = true,
                            enabled = status == GifAddonClient.Status.READY,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                val q = searchText.trim()
                                if (q.isNotEmpty()) select(Tab.Search(q))
                            }),
                            modifier = Modifier.weight(1f).padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
                        )
                    }
                    when (status) {
                        null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        GifAddonClient.Status.READY -> {
                            ChipRow(tab, categories, ::select)
                            GifGrid(
                                gifs = gifs, favorites = favorites, loading = loading, hasNext = hasNext,
                                emptyText = when {
                                    error != null -> stringResource(R.string.gif_error, error!!)
                                    tab == Tab.Recent -> stringResource(R.string.gif_none_recent)
                                    tab == Tab.Favorites -> stringResource(R.string.gif_none_favorites)
                                    else -> stringResource(R.string.gif_no_results)
                                },
                                onLoadMore = { tab?.let { if (hasNext) load(it, true) } },
                                onClick = ::send,
                                onLongClick = { gif ->
                                    val added = GifStore.toggleFavorite(ctx, gif.slug)
                                    favorites = GifStore.favorites(ctx).toSet()
                                    Toast.makeText(ctx, if (added) R.string.gif_favorite_added else R.string.gif_favorite_removed,
                                        Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Text(stringResource(R.string.gif_powered_by), style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp))
                        }
                        else -> AddonMessage(status!!)
                    }
                }
            }
            if (sending) Box(Modifier.fillMaxSize().background(Color(0x55000000)), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
    }

    @Composable
    private fun ChipRow(tab: Tab?, categories: List<GifAddonClient.Category>, onSelect: (Tab) -> Unit) {
        val fixed = listOf(
            Tab.Recent to stringResource(R.string.gif_recent),
            Tab.Favorites to stringResource(R.string.gif_favorites),
            Tab.Trending to stringResource(R.string.gif_trending),
        )
        val all = fixed + categories.map { Tab.Category(it.name, it.query) to it.name }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(horizontal = 8.dp)) {
            items(all) { (t, label) ->
                FilterChip(selected = tab == t, onClick = { onSelect(t) }, label = { Text(label) })
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun GifGrid(
        gifs: List<GifAddonClient.Gif>, favorites: Set<String>, loading: Boolean, hasNext: Boolean, emptyText: String,
        onLoadMore: () -> Unit, onClick: (GifAddonClient.Gif) -> Unit, onLongClick: (GifAddonClient.Gif) -> Unit,
        modifier: Modifier,
    ) {
        if (gifs.isEmpty()) {
            Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (loading) CircularProgressIndicator()
                else Text(emptyText, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
            }
            return
        }
        val columns = if (LocalConfiguration.current.screenWidthDp > 600) 4 else 2
        val state = rememberLazyStaggeredGridState()
        val nearEnd by remember {
            derivedStateOf { (state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= state.layoutInfo.totalItemsCount - 6 }
        }
        LaunchedEffect(nearEnd, gifs.size) { if (nearEnd && hasNext && !loading) onLoadMore() }
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(columns),
            state = state,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalItemSpacing = 4.dp,
            modifier = modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            items(gifs, key = { it.slug }) { gif ->
                val ratio = if (gif.width > 0 && gif.height > 0) gif.width.toFloat() / gif.height else 1f
                Box(
                    Modifier.fillMaxWidth().aspectRatio(ratio.coerceIn(0.5f, 2.5f)).clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .combinedClickable(onClick = { onClick(gif) }, onLongClick = { onLongClick(gif) })
                ) {
                    GifImage(gif.previewUri)
                    if (gif.slug in favorites) Text("★", color = Color.White,
                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
                }
            }
        }
    }

    @Composable
    private fun GifImage(uri: Uri) {
        val ctx = LocalContext.current
        var drawable by remember(uri) { mutableStateOf(drawableCache.get(uri.toString())) }
        LaunchedEffect(uri) {
            if (drawable == null) drawable = withContext(Dispatchers.IO) { decode(ctx, uri) }?.also { drawableCache.put(uri.toString(), it) }
        }
        val d = drawable ?: return
        AndroidView(
            factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
            update = { view ->
                if (view.drawable !== d) view.setImageDrawable(d)
                (d as? Animatable)?.start()
            },
            modifier = Modifier.fillMaxSize(),
        )
    }

    @Composable
    private fun AddonMessage(status: GifAddonClient.Status) {
        val ctx = LocalContext.current
        val (text, button, action) = when (status) {
            GifAddonClient.Status.NOT_INSTALLED -> Triple(R.string.gif_addon_missing, R.string.gif_addon_get) {
                // opens the browser; the keyboard itself has no internet access
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GifAddonClient.DOWNLOAD_PAGE)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                finish()
            }
            GifAddonClient.Status.NOT_CONFIGURED -> Triple(R.string.gif_addon_setup_needed, R.string.gif_addon_setup) {
                runCatching { startActivity(Intent(GifAddonClient.SETUP_ACTION).setPackage(GifAddonClient.ADDON_PACKAGE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                finish()
            }
            else -> Triple(R.string.gif_addon_wrong_signature, null, {})
        }
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(text), textAlign = TextAlign.Center)
            if (button != null) Button(onClick = action, modifier = Modifier.padding(top = 16.dp)) { Text(stringResource(button)) }
        }
    }

    companion object {
        /** decoded previews, so scrolling back doesn't reload them */
        private val drawableCache = object : LruCache<String, Drawable>(48) {}

        private fun decode(context: Context, uri: Uri): Drawable? {
            val bytes = GifAddonClient.readPreview(context, uri) ?: return null
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
                    ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
                        // previews are small; refuse absurd dimensions instead of running out of memory
                        val maxSide = 1024
                        val w = info.size.width; val h = info.size.height
                        if (w > maxSide || h > maxSide) {
                            val scale = maxSide.toFloat() / maxOf(w, h)
                            decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                        }
                    } // animates GIF and WebP
                else
                    // application resources: the cache outlives this activity and must not keep it alive
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { BitmapDrawable(context.applicationContext.resources, it) }
            } catch (_: Exception) {
                null
            }
        }
    }
}
