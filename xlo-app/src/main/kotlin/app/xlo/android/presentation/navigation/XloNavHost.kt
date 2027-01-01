package app.xlo.android.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xlo.android.domain.TextLink
import app.xlo.android.domain.WritePostTarget
import app.xlo.android.domain.articles.ArticleId
import app.xlo.android.domain.articles.articleIdOfLink
import app.xlo.android.presentation.alerts.AlertsViewModel
import app.xlo.android.presentation.articles.ArticleCardsViewModel
import app.xlo.android.presentation.articles.ArticleViewModel
import app.xlo.android.presentation.articles.ArticlesViewModel
import app.xlo.android.presentation.articles.compose.ArticleCallbacks
import app.xlo.android.presentation.articles.compose.ArticleScreen
import app.xlo.android.presentation.articles.compose.ArticlesScreen
import app.xlo.android.presentation.articles.copyArticleLink
import app.xlo.android.presentation.articles.sendArticle
import app.xlo.android.presentation.bookmarks.BookmarksViewModel
import app.xlo.android.presentation.bookmarks.compose.BookmarksScreen
import app.xlo.android.presentation.common.PostUiModel
import app.xlo.android.presentation.common.compose.AskSayLoEffect
import app.xlo.android.presentation.common.compose.MediaViewer
import app.xlo.android.presentation.common.compose.PostCallbacks
import app.xlo.android.presentation.common.compose.SaveFailuresEffect
import app.xlo.android.presentation.common.compose.XloIcons
import app.xlo.android.presentation.common.compose.showToast
import app.xlo.android.presentation.content.ContentViewModel
import app.xlo.android.presentation.content.compose.ContentScreen
import app.xlo.android.presentation.content.compose.PostMenuSheet
import app.xlo.android.presentation.deletePost.DeletePostViewModel
import app.xlo.android.presentation.editProfile.EditProfileViewModel
import app.xlo.android.presentation.editProfile.compose.EditProfileScreen
import app.xlo.android.presentation.guest.compose.GuestBar
import app.xlo.android.presentation.guest.compose.GuestNotificationsScreen
import app.xlo.android.presentation.guest.compose.NameNeededDialog
import app.xlo.android.presentation.home.ForYouViewModel
import app.xlo.android.presentation.home.HomeViewModel
import app.xlo.android.presentation.home.compose.HomeDrawer
import app.xlo.android.presentation.home.compose.HomeScreen
import app.xlo.android.presentation.language.LanguageScreen
import app.xlo.android.presentation.linkedPcs.LinkedPcsViewModel
import app.xlo.android.presentation.linkedPcs.PcRequestsViewModel
import app.xlo.android.presentation.linkedPcs.compose.LinkedPcsScreen
import app.xlo.android.presentation.linkedPcs.compose.PcRequestsEffect
import app.xlo.android.presentation.links.PeopleLinksViewModel
import app.xlo.android.presentation.messages.compose.MessagesScreen
import app.xlo.android.presentation.notifications.NotificationsViewModel
import app.xlo.android.presentation.notifications.compose.NotificationsScreen
import app.xlo.android.presentation.photoExpiry.PhotoExpiryViewModel
import app.xlo.android.presentation.postDetail.PostDetailViewModel
import app.xlo.android.presentation.postDetail.compose.PostDetailScreen
import app.xlo.android.presentation.profile.ProfileViewModel
import app.xlo.android.presentation.profile.compose.ProfileScreen
import app.xlo.android.presentation.reactions.ReactionsViewModel
import app.xlo.android.presentation.reactions.ShareSheet
import app.xlo.android.presentation.savedPosts.compose.SavedPostsEffect
import app.xlo.android.presentation.savedPosts.SavedPostsViewModel
import app.xlo.android.presentation.saylo.SayLoContract
import app.xlo.android.presentation.saylo.SayLoNotice
import app.xlo.android.presentation.saylo.SayLoViewModel
import app.xlo.android.presentation.saylo.compose.SayLoScreen
import app.xlo.android.presentation.search.SearchViewModel
import app.xlo.android.presentation.search.compose.SearchScreen
import app.xlo.android.presentation.sendPost.SendPostViewModel
import app.xlo.android.presentation.sendPost.toChooserIntent
import app.xlo.android.presentation.writePost.WritePostViewModel
import app.xlo.android.presentation.writePost.compose.WritePostScreen
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.hexToDataByteArray
import io.paritytech.polkadotapp.common.utils.browseUrl
import io.paritytech.polkadotapp.design.components.dialog.NovaAlertDialog
import io.paritytech.polkadotapp.design.components.icon.NovaIcon
import io.paritytech.polkadotapp.design.theme.PolkadotTheme
import io.paritytech.polkadotapp.design.utils.collectAsEffect
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostMedia
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PostRef
import io.paritytech.polkadotapp.feature_posts_api.domain.model.PublicPostId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import io.paritytech.polkadotapp.common.R as RCommon

private const val WRITE_ROUTE = "write"
private const val BOOKMARKS_ROUTE = "bookmarks"
private const val SAYLO_ROUTE = "saylo"
private const val EDIT_PROFILE_ROUTE = "editProfile"
private const val LANGUAGE_ROUTE = "language"
private const val CONTENT_ROUTE = "content"
private const val PCS_ROUTE = "pcs"
private const val ARTICLES_ROUTE = "articles"
private const val REPLY_PREFIX = "reply:"
private const val QUOTE_PREFIX = "quote:"
private const val POST_PREFIX = "post:"
private const val PROFILE_PREFIX = "profile:"
private const val ARTICLE_PREFIX = "article:"
private const val SHARED_TEXT_PREFIX = "sharedText:"

private val WRITING_PREFIXES = listOf(REPLY_PREFIX, QUOTE_PREFIX, SHARED_TEXT_PREFIX)
private val ROUTES_WITHOUT_WRITING = setOf(SAYLO_ROUTE, LANGUAGE_ROUTE, CONTENT_ROUTE, PCS_ROUTE, ARTICLES_ROUTE)

private class OpenedMedia(val media: ImmutableList<PostMedia>, val index: Int)

@Composable
fun XloNavHost(
    isNotificationsAsked: Boolean,
    onNotificationsOpened: () -> Unit,
    sharedText: String?,
    onSharedTextOpened: () -> Unit,
) {
    val sayLo = hiltViewModel<SayLoViewModel>()
    val state by sayLo.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { sayLo.onAppStarted() }

    val account = state.account?.accountId

    // Whoever signs in goes back to what they were reading. Another account starts from its own first screen.
    var readBySignIn by rememberSaveable { mutableStateOf(arrayListOf(XloTab.Home.name)) }

    key(account) {
        AccountNavHost(
            sayLo = sayLo,
            account = account,
            isDisconnected = state.notice == SayLoNotice.Disconnected,
            firstStack = readBySignIn,
            onStackChanged = { stack -> readBySignIn = if (account == null) ArrayList(stack - SAYLO_ROUTE) else arrayListOf(XloTab.Home.name) },
            isNotificationsAsked = isNotificationsAsked,
            onNotificationsOpened = onNotificationsOpened,
            sharedText = sharedText,
            onSharedTextOpened = onSharedTextOpened,
        )
    }
}

/** @param account null for whoever reads without an account, who can do everything but what others would see */
@Composable
private fun AccountNavHost(
    sayLo: SayLoContract,
    account: AccountId?,
    isDisconnected: Boolean,
    firstStack: ArrayList<String>,
    onStackChanged: (List<String>) -> Unit,
    isNotificationsAsked: Boolean,
    onNotificationsOpened: () -> Unit,
    sharedText: String?,
    onSharedTextOpened: () -> Unit,
) {
    var stack by rememberSaveable { mutableStateOf(firstStack) }
    var openedMedia by remember { mutableStateOf<OpenedMedia?>(null) }
    val savedScreens = rememberSaveableStateHolder()

    val go = { next: List<String> ->
        // A text from another app waits only for the sign-in it asked for.
        if (account == null && stack.last() == SAYLO_ROUTE) {
            sayLo.onSignInLeft()
            onSharedTextOpened()
        }
        stack = ArrayList(next)
    }
    val open = { route: String -> if (stack.last() != route) go(stack + route) }
    val back = { if (stack.size > 1) go(stack.dropLast(1)) }
    val selectTab = { tab: XloTab -> go(if (tab == XloTab.Home) listOf(tab.name) else listOf(XloTab.Home.name, tab.name)) }
    var isNameNeeded by remember { mutableStateOf(false) }
    val withName = { action: () -> Unit -> if (account == null) isNameNeeded = true else action() }
    var menuOf by remember { mutableStateOf<PostUiModel?>(null) }
    var sharing by remember { mutableStateOf<PostUiModel?>(null) }
    val bookmarks = hiltViewModel<BookmarksViewModel>()
    val reactions = hiltViewModel<ReactionsViewModel>()
    val sendPost = hiltViewModel<SendPostViewModel>()
    val deletePost = hiltViewModel<DeletePostViewModel>()
    val people = hiltViewModel<PeopleLinksViewModel>()
    val articleCards = hiltViewModel<ArticleCardsViewModel>()
    val photoExpiry = hiltViewModel<PhotoExpiryViewModel>()
    val savedPosts = hiltViewModel<SavedPostsViewModel>()
    var deleting by remember { mutableStateOf<PostUiModel?>(null) }
    var tagToSearch by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val callbacks = remember(stack, bookmarks, reactions, sendPost, people, articleCards, photoExpiry, savedPosts, context) {
        PostCallbacks(
            onOpen = { open(POST_PREFIX + it.toRoute()) },
            onAuthorClick = { open(PROFILE_PREFIX + it) },
            onReply = { withName { open(REPLY_PREFIX + it.ref.toRoute()) } },
            onShare = { withName { sharing = it } },
            onLike = { withName { reactions.onLikeToggled(it) } },
            onBookmark = bookmarks::onBookmarkToggled,
            onSend = sendPost::onSendClicked,
            onMenu = { menuOf = it },
            onMediaClick = { media, index -> openedMedia = OpenedMedia(media, index) },
            onLinkClick = { link ->
                when (link) {
                    is TextLink.Web -> {
                        val article = articleIdOfLink(link.url)
                        if (article != null) open(ARTICLE_PREFIX + article.cid) else context.browseUrl(link.url)
                    }
                    is TextLink.Person -> {
                        val person = people.accountOf(link)
                        when {
                            person != null -> open(PROFILE_PREFIX + person)
                            people.areNamesLoaded() -> context.showToast(RCommon.string.xlo_person_not_found)
                            else -> context.showToast(RCommon.string.xlo_names_loading)
                        }
                    }
                    is TextLink.Tag -> {
                        tagToSearch = link.tag
                        open(XloTab.Search.name)
                    }
                }
            },
            articles = articleCards,
            photoExpiry = photoExpiry,
            savedPosts = savedPosts,
        )
    }

    BackHandler(enabled = stack.size > 1, onBack = back)
    LaunchedEffect(stack) { onStackChanged(stack) }
    LaunchedEffect(isDisconnected) {
        if (isDisconnected && account == null) open(SAYLO_ROUTE)
    }
    LaunchedEffect(isNotificationsAsked) {
        if (isNotificationsAsked) {
            selectTab(XloTab.Notifications)
            onNotificationsOpened()
        }
    }

    val route = stack.last()
    val tab = XloTab.entries.firstOrNull { it.name == route }

    val home = hiltViewModel<HomeViewModel>()
    val forYou = hiltViewModel<ForYouViewModel>()
    val content = hiltViewModel<ContentViewModel>()
    val notifications = hiltViewModel<NotificationsViewModel>()
    val alerts = hiltViewModel<AlertsViewModel>()
    val unseenNotifications by notifications.unseenCount.collectAsStateWithLifecycle()
    val articleCallbacks = remember(stack, content, context) {
        ArticleCallbacks(
            onAuthorClick = { open(PROFILE_PREFIX + it) },
            onArticleClick = { open(ARTICLE_PREFIX + it.cid) },
            onWebLinkConfirm = { context.browseUrl(it) },
            onHide = { id, author ->
                content.onArticleHidden(id, author)
                back()
            },
            onBlock = {
                content.onAuthorBlocked(it)
                back()
            },
            onShareInPost = { withName { open("$SHARED_TEXT_PREFIX\n\n${it.link}") } },
            onShareInApp = context::sendArticle,
            onCopyLink = context::copyArticleLink,
        )
    }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    LaunchedEffect(sharedText) {
        if (sharedText != null) {
            openedMedia = null
            if (account == null) {
                open(SAYLO_ROUTE)
            } else {
                open(SHARED_TEXT_PREFIX + sharedText)
                onSharedTextOpened()
            }
            drawer.snapTo(DrawerValue.Closed)
        }
    }

    HomeDrawer(
        contract = home,
        drawer = drawer,
        gesturesEnabled = tab == XloTab.Home,
        onOpenProfile = { if (account != null) open(PROFILE_PREFIX + account) },
        onOpenBookmarks = { open(BOOKMARKS_ROUTE) },
        onOpenArticles = { open(ARTICLES_ROUTE) },
        onOpenContent = { open(CONTENT_ROUTE) },
        onOpenLanguage = { open(LANGUAGE_ROUTE) },
        onOpenPcs = { open(PCS_ROUTE) },
        onOpenSayLo = { open(SAYLO_ROUTE) },
    ) {
        savedScreens.SaveableStateProvider(route) {
            if (account != null && route.isWriting()) {
                WritePostScreen(contract = writePostViewModel(route, account), articles = articleCards, onClose = back)
            } else if (route == EDIT_PROFILE_ROUTE) {
                EditProfileScreen(hiltViewModel<EditProfileViewModel>(key = "$route:$account"), onClose = back)
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f)) {
                        when (tab) {
                            XloTab.Home -> HomeScreen(home, forYou, callbacks, onOpenMenu = { scope.launch { drawer.open() } })
                            XloTab.Search -> hiltViewModel<SearchViewModel>().let { search ->
                                LaunchedEffect(tagToSearch) {
                                    tagToSearch?.let(search::onQueryChanged)
                                    tagToSearch = null
                                }
                                SearchScreen(search, callbacks)
                            }
                            XloTab.Notifications -> if (account == null) {
                                GuestNotificationsScreen(onSignIn = { open(SAYLO_ROUTE) })
                            } else {
                                NotificationsScreen(notifications, alerts, callbacks)
                            }
                            XloTab.Messages -> MessagesScreen(sayLo::onOpenSayLoClicked)
                            null -> when {
                                route == BOOKMARKS_ROUTE -> BookmarksScreen(bookmarks, callbacks, onBack = back)

                                route == SAYLO_ROUTE -> SayLoScreen(sayLo, onBack = back, hasSharedText = account == null && sharedText != null)

                                route == LANGUAGE_ROUTE -> LanguageScreen(onBack = back)

                                route == PCS_ROUTE -> LinkedPcsScreen(hiltViewModel<LinkedPcsViewModel>(), onBack = back)

                                route == CONTENT_ROUTE -> ContentScreen(content, alerts, onBack = back)

                                route == ARTICLES_ROUTE ->
                                    ArticlesScreen(hiltViewModel<ArticlesViewModel>(), onOpen = { open(ARTICLE_PREFIX + it.cid) }, onBack = back)

                                route.startsWith(ARTICLE_PREFIX) -> ArticleScreen(articleViewModel(route), articleCallbacks, onBack = back)

                                route.startsWith(POST_PREFIX) ->
                                    postDetailViewModel(route).let { PostDetailScreen(it, callbacks, onBack = back) }

                                else -> profileViewModel(route).let { ProfileScreen(it, callbacks, onEdit = { open(EDIT_PROFILE_ROUTE) }, onBack = back) }
                            }
                        }
                        if (!route.startsWith(POST_PREFIX) && !route.startsWith(ARTICLE_PREFIX) && route !in ROUTES_WITHOUT_WRITING) {
                            WriteButton(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(PolkadotTheme.spacings.mediumIncreased),
                                onClick = { withName { open(WRITE_ROUTE) } },
                            )
                        }
                    }
                    if (account == null && tab == XloTab.Home) GuestBar(onSignIn = { open(SAYLO_ROUTE) })
                    XloBottomBar(selected = tab, unseenNotifications = unseenNotifications, onSelect = {
                        if (it == XloTab.Home && tab == XloTab.Home) forYou.onRefresh()
                        selectTab(it)
                    })
                }
            }
        }
    }

    SaveFailuresEffect(bookmarks.saveFailures)
    SaveFailuresEffect(content.saveFailures)
    MessagesEffect(content.messages)
    MessagesEffect(sayLo.openFailures)
    ReactionEffects(reactions)
    SendPostEffect(sendPost)
    DeletePostEffect(deletePost)
    SavedPostsEffect(savedPosts)
    if (account != null) PcRequestsEffect(hiltViewModel<PcRequestsViewModel>())
    if (isNameNeeded) {
        NameNeededDialog(
            onSignIn = {
                isNameNeeded = false
                open(SAYLO_ROUTE)
            },
            onDismiss = { isNameNeeded = false },
        )
    }
    sharing?.let { post ->
        ShareSheet(
            post = post,
            onShareToggle = reactions::onShareToggled,
            onQuote = { open(QUOTE_PREFIX + it.ref.toRoute()) },
            onDismiss = { sharing = null },
        )
    }
    menuOf?.let { post ->
        // What was hidden from its own page must not stay open.
        val leave = { if (route == POST_PREFIX + post.ref.toRoute()) back() }
        PostMenuSheet(
            post = post,
            onDelete = { deleting = it },
            onHide = {
                content.onPostHidden(it.ref)
                leave()
            },
            onBlock = {
                content.onAuthorBlocked(it.author.account)
                leave()
            },
            onDismiss = { menuOf = null },
        )
    }
    deleting?.let { post ->
        val close = { deleting = null }
        NovaAlertDialog(
            title = stringResource(RCommon.string.xlo_delete_title),
            text = stringResource(RCommon.string.xlo_delete_text),
            positiveButtonTitle = stringResource(RCommon.string.xlo_delete_action),
            onPositiveButtonClick = {
                close()
                deletePost.onDeleteConfirmed(post)
                if (route == POST_PREFIX + post.ref.toRoute()) back()
            },
            negativeButtonTitle = stringResource(RCommon.string.common_cancel),
            onNegativeButtonClick = close,
            onDismissRequest = close,
        )
    }
    openedMedia?.let { opened -> MediaViewer(opened.media, opened.index, onClose = { openedMedia = null }) }
}

@Composable
private fun MessagesEffect(messages: Flow<Int>) {
    val context = LocalContext.current
    messages.collectAsEffect { _, message -> context.showToast(message) }
}

@Composable
private fun ReactionEffects(reactions: ReactionsViewModel) {
    val context = LocalContext.current
    AskSayLoEffect(reactions.publishing)
    reactions.failures.collectAsEffect { _, _ -> context.showToast(RCommon.string.xlo_reaction_error) }
}

@Composable
private fun DeletePostEffect(deletePost: DeletePostViewModel) {
    AskSayLoEffect(deletePost.publishing)
    MessagesEffect(deletePost.messages)
}

@Composable
private fun SendPostEffect(sendPost: SendPostViewModel) {
    val context = LocalContext.current
    sendPost.posts.collectAsEffect { _, toSend ->
        if (toSend.hasMissingImages) context.showToast(RCommon.string.xlo_send_without_photos)
        context.startActivity(toSend.toChooserIntent(context))
    }
}

@Composable
private fun WriteButton(modifier: Modifier, onClick: () -> Unit) {
    FloatingActionButton(
        modifier = modifier,
        onClick = onClick,
        shape = PolkadotTheme.shapes.full,
        containerColor = PolkadotTheme.colors.bg.accent,
        contentColor = PolkadotTheme.colors.fg.staticWhite,
    ) {
        NovaIcon(
            modifier = Modifier.size(26.dp),
            imageVector = XloIcons.Plus,
            contentDescription = stringResource(RCommon.string.xlo_write_action),
        )
    }
}

@Composable
private fun writePostViewModel(route: String, account: AccountId): WritePostViewModel {
    return hiltViewModel<WritePostViewModel, WritePostViewModel.Factory>(key = "$route:$account") { factory ->
        factory.create(
            account,
            WritePostTarget(
                replyTo = route.takeIf { it.startsWith(REPLY_PREFIX) }?.removePrefix(REPLY_PREFIX)?.toPostRef(),
                quote = route.takeIf { it.startsWith(QUOTE_PREFIX) }?.removePrefix(QUOTE_PREFIX)?.toPostRef(),
                sharedText = route.takeIf { it.startsWith(SHARED_TEXT_PREFIX) }?.removePrefix(SHARED_TEXT_PREFIX),
            )
        )
    }
}

@Composable
private fun postDetailViewModel(route: String): PostDetailViewModel {
    return hiltViewModel<PostDetailViewModel, PostDetailViewModel.Factory>(key = route) { factory ->
        factory.create(route.removePrefix(POST_PREFIX).toPostRef())
    }
}

@Composable
private fun articleViewModel(route: String): ArticleViewModel {
    return hiltViewModel<ArticleViewModel, ArticleViewModel.Factory>(key = route) { factory ->
        factory.create(ArticleId(route.removePrefix(ARTICLE_PREFIX)))
    }
}

@Composable
private fun profileViewModel(route: String): ProfileViewModel {
    return hiltViewModel<ProfileViewModel, ProfileViewModel.Factory>(key = route) { factory ->
        factory.create(route.removePrefix(PROFILE_PREFIX).hexToDataByteArray())
    }
}

private fun String.isWriting() = this == WRITE_ROUTE || WRITING_PREFIXES.any(::startsWith)

private fun PostRef.toRoute() = "$author:${id.value}"

private fun String.toPostRef() = PostRef(substringBefore(':').hexToDataByteArray(), PublicPostId(substringAfter(':')))
